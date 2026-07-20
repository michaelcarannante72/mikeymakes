package com.example.viewmodel

import android.app.Application
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.api.Content
import com.example.api.GeminiClient
import com.example.api.InlineData
import com.example.api.Part
import com.example.data.*
import com.squareup.moshi.Moshi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*
import android.content.Context
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat

class ApartmentHuntViewModel(application: Application) : AndroidViewModel(application) {
    private val database = AppDatabase.getDatabase(application)
    private val repository = AppRepository(database.appDao())

    // Goal Unit State
    val goalUnitState: StateFlow<GoalUnit> = repository.goalUnit
        .map { it ?: GoalUnit() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), GoalUnit())

    // All Listings
    val listingsState: StateFlow<List<Listing>> = repository.allListings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Chat History
    val chatHistoryState: StateFlow<List<ChatHistory>> = repository.chatHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Reminders state: computed dynamically from listings
    val remindersState: StateFlow<List<Listing>> = listingsState
        .map { listings ->
            val currentTime = System.currentTimeMillis()
            listings.filter { listing ->
                // Needs follow up if the follow up date is past or close AND status is active (Inquired, Scheduled, Applied)
                val isActive = listing.status in listOf("Inquired", "Scheduled", "Applied")
                isActive && (listing.nextFollowUpDate <= currentTime || (listing.nextFollowUpDate - currentTime) < 24 * 60 * 60 * 1000L)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Follow-up Reminders: Listings in "Inquired" status with no reply from Landlord after 3 business days
    val followUpRemindersState: StateFlow<List<Listing>> = combine(
        listingsState,
        repository.getAllMessagesFlow()
    ) { listings, messages ->
        val currentTime = System.currentTimeMillis()
        listings.filter { listing ->
            // Active inquiry wait state
            val isWaitingReply = listing.status.equals("Inquired", ignoreCase = true)
            if (!isWaitingReply) return@filter false
            
            val listingMessages = messages.filter { it.listingId == listing.id }
            
            // Check if there is any message from the Landlord
            val hasLandlordReplied = listingMessages.any { it.sender.equals("Landlord", ignoreCase = true) }
            if (hasLandlordReplied) return@filter false
            
            // Get timestamp of the earliest Tenant inquiry message, or fallback to listing's last contact date
            val tenantMessages = listingMessages.filter { it.sender.equals("Tenant", ignoreCase = true) }
            val startInquiryTime = if (tenantMessages.isNotEmpty()) {
                tenantMessages.first().timestamp
            } else {
                listing.lastContactDate
            }
            
            // Needs follow-up if at least 3 business days have passed without reply
            hasPassedBusinessDays(startInquiryTime, currentTime, 3)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Daily Summary text state
    private val _dailySummary = MutableStateFlow<String>("Loading summary...")
    val dailySummary: StateFlow<String> = _dailySummary.asStateFlow()

    private val _isGeneratingSummary = MutableStateFlow(false)
    val isGeneratingSummary: StateFlow<Boolean> = _isGeneratingSummary.asStateFlow()

    // Chatbot state
    private val _isChatLoading = MutableStateFlow(false)
    val isChatLoading: StateFlow<Boolean> = _isChatLoading.asStateFlow()

    // Image Analysis state
    private val _imageAnalysisResult = MutableStateFlow<String?>(null)
    val imageAnalysisResult: StateFlow<String?> = _imageAnalysisResult.asStateFlow()

    private val _isAnalyzingImage = MutableStateFlow(false)
    val isAnalyzingImage: StateFlow<Boolean> = _isAnalyzingImage.asStateFlow()

    private val _extractedListingDraft = MutableStateFlow<Listing?>(null)
    val extractedListingDraft: StateFlow<Listing?> = _extractedListingDraft.asStateFlow()

    init {
        // Initialize Default GoalUnit if empty and load chat and summaries
        viewModelScope.launch {
            val existing = repository.getGoalUnitDirect()
            if (existing == null) {
                repository.insertGoalUnit(GoalUnit(
                    goalRent = 1800.0,
                    bedrooms = 1,
                    bathrooms = 1,
                    neighborhood = "Downtown",
                    voucherType = "Section 8 HCV",
                    voucherValue = 1800.0,
                    bioBackground = "Single tenant, quiet, excellent references. Non-smoker."
                ))
            }
            loadDailySummary()
            
            // Add initial welcome chat message if history is empty
            repository.chatHistory.first().let { currentList ->
                if (currentList.isEmpty()) {
                    repository.insertChatMessage(
                        ChatHistory(
                            sender = "model",
                            message = "Hi! I'm your Apartment Hunt Companion. I can help you draft inquiries, negotiate with landlords, search voucher requirements, understand local fair housing protection laws, and prepare your rental profiles. How can I help you with your search today?"
                        )
                    )
                }
            }
        }

        // Observe follow-up reminders and trigger system notifications
        viewModelScope.launch {
            followUpRemindersState.collect { reminders ->
                if (reminders.isNotEmpty()) {
                    triggerSystemNotification(reminders)
                }
            }
        }
    }

    // Goal Unit Updates
    fun updateGoalUnit(
        goalRent: Double,
        bedrooms: Int,
        bathrooms: Int,
        neighborhood: String,
        voucherType: String,
        voucherValue: Double,
        bioBackground: String
    ) {
        viewModelScope.launch {
            val existing = repository.getGoalUnitDirect()
            repository.insertGoalUnit(
                existing?.copy(
                    goalRent = goalRent,
                    bedrooms = bedrooms,
                    bathrooms = bathrooms,
                    neighborhood = neighborhood,
                    voucherType = voucherType,
                    voucherValue = voucherValue,
                    bioBackground = bioBackground
                ) ?: GoalUnit(
                    id = 1,
                    goalRent = goalRent,
                    bedrooms = bedrooms,
                    bathrooms = bathrooms,
                    neighborhood = neighborhood,
                    voucherType = voucherType,
                    voucherValue = voucherValue,
                    bioBackground = bioBackground
                )
            )
            // Trigger summary update as criteria changed
            generateDailySummary()
        }
    }

    // Secure Documents Flow and CRUD
    val secureDocumentsState: StateFlow<List<SecureDocument>> = repository.allSecureDocuments
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun insertSecureDocument(title: String, category: String, localUri: String, fileExtension: String, fileSizeFormatted: String, notes: String = "") {
        viewModelScope.launch {
            repository.insertSecureDocument(
                SecureDocument(
                    title = title,
                    category = category,
                    localUri = localUri,
                    fileExtension = fileExtension,
                    fileSizeFormatted = fileSizeFormatted,
                    notes = notes
                )
            )
        }
    }

    fun deleteSecureDocument(id: Int) {
        viewModelScope.launch {
            repository.deleteSecureDocumentById(id)
        }
    }

    fun updateSecurePin(pin: String, enabled: Boolean) {
        viewModelScope.launch {
            val existing = repository.getGoalUnitDirect()
            repository.insertGoalUnit(
                existing?.copy(
                    securePin = pin,
                    pinEnabled = enabled
                ) ?: GoalUnit(
                    id = 1,
                    securePin = pin,
                    pinEnabled = enabled
                )
            )
        }
    }

    // Listings CRUD
    fun addListing(listing: Listing, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            repository.insertListing(listing)
            onComplete()
            generateDailySummary()
        }
    }

    fun updateListing(listing: Listing) {
        viewModelScope.launch {
            repository.updateListing(listing)
            generateDailySummary()
        }
    }

    fun deleteListing(listingId: Int) {
        viewModelScope.launch {
            repository.deleteListingById(listingId)
            repository.deleteMessagesForListing(listingId)
            generateDailySummary()
        }
    }

    // Conversation logs
    fun getMessages(listingId: Int): Flow<List<ConversationMessage>> {
        return repository.getMessagesForListing(listingId)
    }

    fun addMessage(listingId: Int, sender: String, text: String) {
        viewModelScope.launch {
            val message = ConversationMessage(listingId = listingId, sender = sender, messageText = text)
            repository.insertMessage(message)
            
            // Update last contact date and shift reminder to +3 days
            val listing = repository.getListingByIdDirect(listingId)
            if (listing != null) {
                val updatedListing = listing.copy(
                    lastContactDate = System.currentTimeMillis(),
                    nextFollowUpDate = System.currentTimeMillis() + (3 * 24 * 60 * 60 * 1000L)
                )
                repository.updateListing(updatedListing)
            }
        }
    }

    // Helper: format dates
    private fun getTodayDateString(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        return sdf.format(Date())
    }

    // Daily Summary logic
    fun loadDailySummary() {
        viewModelScope.launch {
            val todayStr = getTodayDateString()
            val existing = repository.getDailySummaryDirect(todayStr)
            if (existing != null) {
                _dailySummary.value = existing.summaryText
            } else {
                generateDailySummary()
            }
        }
    }

    fun generateDailySummary() {
        if (_isGeneratingSummary.value) return
        _isGeneratingSummary.value = true
        _dailySummary.value = "Generating your daily search summary using Gemini..."

        viewModelScope.launch {
            val goal = goalUnitState.value
            val listings = listingsState.value
            val todayStr = getTodayDateString()

            val listingsDesc = if (listings.isEmpty()) {
                "No listings tracked yet."
            } else {
                listings.joinToString("\n") { l ->
                    "- ${l.address}: \$${l.rent}, ${l.bedrooms}BR, status: ${l.status}, voucher: ${if (l.voucherAccepted == 1) "Yes" else if (l.voucherAccepted == -1) "No" else "Unknown"}"
                }
            }

            val prompt = """
                Generate an encouraging and professional daily summary of my apartment search.
                My Goal Unit:
                - Target Rent limit: ${goal.goalRent}
                - Bedrooms: ${goal.bedrooms}, Bathrooms: ${goal.bathrooms}
                - Preferred Neighborhood: ${goal.neighborhood}
                - Voucher: ${goal.voucherType} (Covers up to ${goal.voucherValue})
                - Personal Background Intro: ${goal.bioBackground}

                Current Tracked Listings:
                $listingsDesc

                Please provide exactly:
                1. Progress Overview: A 2-sentence summary of how the search is going, and the breakdown of tracked listing statuses.
                2. Immediate Action Steps: Identify specifically which landlord/listings need immediate follow-up (especially if they are in 'Inquired' or 'Applied' status and we haven't contacted them recently).
                3. Voucher Hunting Tip: One expert tip about talking to landlords about vouchers or using Source of Income protection laws.
                
                Keep it beautifully formatted with clear headings, clean bullet points, and highly encouraging.
            """.trimIndent()

            val systemInstruction = "You are Apartment Hunt Companion daily summary generator, a helpful AI that organizes search progress and guides housing voucher seekers."

            val result = GeminiClient.callGemini(
                model = "gemini-3.1-flash-lite",
                prompt = prompt,
                systemInstruction = systemInstruction
            )

            _dailySummary.value = result
            repository.insertDailySummary(DailySummary(date = todayStr, summaryText = result))
            _isGeneratingSummary.value = false
        }
    }

    // Prefill Inquiry draft
    fun generateInquiry(listing: Listing, onResult: (String) -> Unit) {
        viewModelScope.launch {
            val goal = goalUnitState.value
            val prompt = """
                Draft a highly polite, professional and confident inquiry message/email regarding the apartment listing at ${listing.address} with rent $${listing.rent}.
                Landlord/Agent Name: ${listing.landlordName}
                
                My Profile Details:
                - Voucher Type: ${goal.voucherType}
                - Voucher Value: $${goal.voucherValue}
                - Bedrooms Needed: ${goal.bedrooms}
                - Intro Bio: ${goal.bioBackground}
                
                Ensure the message:
                - Addresses the agent professionally.
                - Introduces me warmly using my intro bio.
                - Confidently states that I have a guaranteed ${goal.voucherType} covering rent up to $${goal.voucherValue} paid directly by the housing authority, ensuring reliable rent payments on time every single month.
                - Politely asks for a viewing or application instructions.
                - Leaves professional placeholders for contact details.
            """.trimIndent()

            val systemInstruction = "You are Apartment Hunt Companion. You write perfect, highly responsive inquiries for housing voucher tenants."

            val result = GeminiClient.callGemini(
                model = "gemini-3.1-flash-lite",
                prompt = prompt,
                systemInstruction = systemInstruction
            )
            onResult(result)
        }
    }

    // Reply Suggestion draft
    fun generateReplySuggestion(listing: Listing, lastMessage: String, onResult: (String) -> Unit) {
        viewModelScope.launch {
            val goal = goalUnitState.value
            val prompt = """
                Draft a polite and professional reply response to the landlord/agent (${listing.landlordName}) for the unit at ${listing.address} (Rent: $${listing.rent}).
                
                Their last message:
                "$lastMessage"
                
                My Profile:
                - Voucher: ${goal.voucherType} (Covers up to $${goal.voucherValue})
                - Info: ${goal.bioBackground}
                
                Generate a professional response addressing their message while maintaining tenant confidence.
            """.trimIndent()

            val systemInstruction = "You are Apartment Hunt Companion. You draft excellent landlord replies for housing voucher tenants."

            val result = GeminiClient.callGemini(
                model = "gemini-3.1-flash-lite",
                prompt = prompt,
                systemInstruction = systemInstruction
            )
            onResult(result)
        }
    }

    enum class ChatMode {
        FAST,      // Low-latency gemini-3.1-flash-lite
        THINKING,  // High thinking gemini-3.1-pro-preview with thinkingLevel = "HIGH"
        SEARCH     // Search grounded gemini-3.5-flash
    }

    private val _selectedChatMode = MutableStateFlow(ChatMode.FAST)
    val selectedChatMode: StateFlow<ChatMode> = _selectedChatMode.asStateFlow()

    fun setSelectedChatMode(mode: ChatMode) {
        _selectedChatMode.value = mode
    }

    // Chatbot multi-turn send message
    fun sendChatMessage(userText: String) {
        if (userText.trim().isEmpty() || _isChatLoading.value) return
        _isChatLoading.value = true

        viewModelScope.launch {
            val currentMode = _selectedChatMode.value
            val userMsg = ChatHistory(sender = "user", message = userText, mode = currentMode.name)
            repository.insertChatMessage(userMsg)

            val currentHistory = chatHistoryState.value
            val goal = goalUnitState.value

            val contentsHistory = currentHistory.map { chat ->
                Content(parts = listOf(Part(text = chat.message)))
            }

            val systemInstruction = """
                You are "Apartment Hunt Companion", a compassionate, smart AI expert specializing in helping tenants with housing vouchers (Section 8 HCV, CityFHEPS, public assistance) find homes.
                User Search Criteria:
                - Budget: $${goal.goalRent}
                - Area: ${goal.neighborhood}
                - Voucher: ${goal.voucherType} (Covers up to $${goal.voucherValue})
                - Bio background: ${goal.bioBackground}
                
                Your job:
                1. Give accurate advice on finding voucher-accepting units.
                2. Explain source of income protection laws (discriminating against vouchers is illegal in many jurisdictions like NY, CA, WA, etc.).
                3. Help draft customized emails, follow-up texts, or phone call scripts.
                4. Offer support on filling out applications, inspections, and credit checks.
                5. Keep your tone encouraging, resourceful, empathetic, and clear.
            """.trimIndent()

            val response = GeminiClient.callGemini(
                model = "gemini-3.1-flash-lite",
                prompt = userText,
                systemInstruction = systemInstruction,
                history = contentsHistory,
                enableThinking = currentMode == ChatMode.THINKING,
                enableSearch = currentMode == ChatMode.SEARCH
            )

            val modelMsg = ChatHistory(sender = "model", message = response, mode = currentMode.name)
            repository.insertChatMessage(modelMsg)

            _isChatLoading.value = false
        }
    }

    fun clearChat() {
        viewModelScope.launch {
            repository.clearChatHistory()
            repository.insertChatMessage(
                ChatHistory(
                    sender = "model",
                    message = "Hi! I'm your Apartment Hunt Companion. I can help you draft inquiries, negotiate with landlords, search voucher requirements, understand local fair housing protection laws, and prepare your rental profiles. How can I help you with your search today?"
                )
            )
        }
    }

    // Image analysis to extract listing
    fun analyzeImage(bitmap: Bitmap) {
        _isAnalyzingImage.value = true
        _imageAnalysisResult.value = "Analyzing your image using Gemini 3.1 Pro..."
        _extractedListingDraft.value = null

        viewModelScope.launch {
            val base64Image = try {
                val outputStream = java.io.ByteArrayOutputStream()
                bitmap.compress(Bitmap.CompressFormat.JPEG, 80, outputStream)
                android.util.Base64.encodeToString(outputStream.toByteArray(), android.util.Base64.NO_WRAP)
            } catch (e: Exception) {
                _imageAnalysisResult.value = "Failed to encode image: ${e.message}"
                _isAnalyzingImage.value = false
                return@launch
            }

            val prompt = """
                Read this apartment flyer, listing screenshot, or landlord correspondence. Extract key listing details.
                If details are missing, write "Unknown" or make a logical estimate.
                
                You must provide:
                1. A brief user-friendly overview of what the document is.
                2. A JSON block containing the fields EXACTLY as specified below so I can prefill a form for the user:
                
                ```json
                {
                  "address": "listing address",
                  "rent": 1500.0,
                  "bedrooms": 2,
                  "bathrooms": 1,
                  "neighborhood": "neighborhood name",
                  "landlordName": "landlord or agent name",
                  "landlordPhone": "phone",
                  "landlordEmail": "email",
                  "voucherAccepted": 1, // 1 for yes, -1 for no, 0 for unknown
                  "notes": "summary of unit highlights and voucher information"
                }
                ```
            """.trimIndent()

            val systemInstruction = "You are Apartment Hunt Companion image analyzer. You extract listing information from screenshots, flyers, or emails and format it as structured JSON."

            val inlineImage = InlineData(mimeType = "image/jpeg", data = base64Image)

            val responseText = GeminiClient.callGemini(
                model = "gemini-3.1-pro-preview",
                prompt = prompt,
                systemInstruction = systemInstruction,
                inlineImage = inlineImage
            )

            _imageAnalysisResult.value = responseText

            // Parse JSON block
            try {
                val jsonStart = responseText.indexOf("{")
                val jsonEnd = responseText.lastIndexOf("}")
                if (jsonStart != -1 && jsonEnd != -1 && jsonEnd > jsonStart) {
                    val jsonStr = responseText.substring(jsonStart, jsonEnd + 1)
                    val moshi = Moshi.Builder().build()
                    val adapter = moshi.adapter(Map::class.java)
                    val map = adapter.fromJson(jsonStr)
                    if (map != null) {
                        val address = map["address"]?.toString() ?: "Unknown Address"
                        val rent = when (val r = map["rent"]) {
                            is Double -> r
                            is String -> r.toDoubleOrNull() ?: 0.0
                            else -> 0.0
                        }
                        val bedrooms = when (val b = map["bedrooms"]) {
                            is Double -> b.toInt()
                            is String -> b.toIntOrNull() ?: 1
                            else -> 1
                        }
                        val bathrooms = when (val b = map["bathrooms"]) {
                            is Double -> b.toInt()
                            is String -> b.toIntOrNull() ?: 1
                            else -> 1
                        }
                        val neighborhood = map["neighborhood"]?.toString() ?: "Unknown"
                        val landlordName = map["landlordName"]?.toString() ?: "Unknown Landlord"
                        val landlordPhone = map["landlordPhone"]?.toString() ?: ""
                        val landlordEmail = map["landlordEmail"]?.toString() ?: ""
                        val voucherAccepted = when (val v = map["voucherAccepted"]) {
                            is Double -> v.toInt()
                            is String -> v.toIntOrNull() ?: 0
                            else -> 0
                        }
                        val notes = map["notes"]?.toString() ?: "Extracted via flyer analysis."

                        _extractedListingDraft.value = Listing(
                            address = address,
                            rent = rent,
                            bedrooms = bedrooms,
                            bathrooms = bathrooms,
                            neighborhood = neighborhood,
                            landlordName = landlordName,
                            landlordPhone = landlordPhone,
                            landlordEmail = landlordEmail,
                            voucherAccepted = voucherAccepted,
                            notes = notes
                        )
                    }
                }
            } catch (e: Exception) {
                // Ignore parsing errors, raw text is available
            }

            _isAnalyzingImage.value = false
        }
    }

    fun clearImageAnalysis() {
        _imageAnalysisResult.value = null
        _extractedListingDraft.value = null
    }

    // Follow-up Inquiry draft
    fun generateFollowUp(listing: Listing, onResult: (String) -> Unit) {
        viewModelScope.launch {
            val goal = goalUnitState.value
            val prompt = """
                Draft a polite, professional, and warm follow-up message to the landlord/agent (${listing.landlordName}) for the unit at ${listing.address} (Rent: $${listing.rent}).
                I sent an initial inquiry 3 business days ago but haven't received a reply yet.
                
                My Profile Details:
                - Voucher Type: ${goal.voucherType}
                - Voucher Value: $${goal.voucherValue}
                - Bedrooms Needed: ${goal.bedrooms}
                - Intro Bio: ${goal.bioBackground}
                
                Please draft a gentle follow-up email/text that:
                - Expresses continued strong interest in the unit.
                - Politely asks if the unit is still available.
                - Reminds them of the guaranteed rental payment from the voucher.
                - Asks if we can schedule a brief viewing or if there are any next steps in their application process.
                - Keeps the tone respectful, friendly, and brief.
            """.trimIndent()

            val systemInstruction = "You are Apartment Hunt Companion. You draft perfect, professional follow-up inquiries for housing voucher tenants."

            val result = GeminiClient.callGemini(
                model = "gemini-3.1-flash-lite",
                prompt = prompt,
                systemInstruction = systemInstruction
            )
            onResult(result)
        }
    }

    // Craigslist feed simulated live list
    private val _craigslistFeed = MutableStateFlow(listOf(
        CraigslistListing(
            id = 101,
            title = "Beautiful 2BR Apartment in Brooklyn Flatbush - Section 8 & CityFHEPS Welcome!",
            address = "214 E 22nd St, Brooklyn, NY 11226",
            rent = 2200.0,
            bedrooms = 2,
            bathrooms = 1,
            neighborhood = "Flatbush, Brooklyn",
            landlordName = "Marcus Sterling",
            landlordPhone = "347-555-0143",
            landlordEmail = "m.sterling.realty@gmail.com",
            description = "Renovated 2-bedroom unit in a friendly pre-war building. High ceilings, hardwood floors, and stainless steel kitchen appliances. Central location near the 2/5 trains. Vouchers accepted and welcomed! Please reach out to schedule an in-person or virtual viewing.",
            postedAgo = "3 hours ago",
            voucherFriendly = true,
            url = "https://newyork.craigslist.org/brk/apa/d/brooklyn-beautiful-2br-apartment-in-flatbush/771234567.html"
        ),
        CraigslistListing(
            id = 102,
            title = "Sunny 1 Bedroom in Astoria with Private Balcony - All Vouchers Approved",
            address = "30-15 31st St, Queens, NY 11106",
            rent = 1950.0,
            bedrooms = 1,
            bathrooms = 1,
            neighborhood = "Astoria, Queens",
            landlordName = "Evelyn K.",
            landlordPhone = "917-555-0211",
            landlordEmail = "evelyn.k.astoria@outlook.com",
            description = "Amazing 1-bedroom apartment in the heart of Astoria. Features a private balcony with city views, updated kitchen, and queen-size bedroom with spacious closet. Rent includes heat and hot water. We accept all major housing vouchers including Section 8, CityFHEPS, and HASA. Application fee is waived.",
            postedAgo = "6 hours ago",
            voucherFriendly = true,
            url = "https://newyork.craigslist.org/que/apa/d/queens-sunny-1br-astoria-balcony/771234568.html"
        ),
        CraigslistListing(
            id = 103,
            title = "Large 3BR/2BA Single Family Home in Pelham Parkway - Section 8 Ready",
            address = "2155 Muliner Ave, Bronx, NY 10462",
            rent = 2850.0,
            bedrooms = 3,
            bathrooms = 2,
            neighborhood = "Pelham Parkway, Bronx",
            landlordName = "Richard Davis",
            landlordPhone = "718-555-0304",
            landlordEmail = "rdavis.property@yahoo.com",
            description = "Spacious 3-bedroom, 2-bathroom apartment perfect for families. Private house, ground floor unit with backyard access. Large living room, separate dining area, and updated kitchen. Located near local schools and parks. Landlord accepts housing programs and Section 8 vouchers. Ready for immediate move-in.",
            postedAgo = "1 day ago",
            voucherFriendly = true,
            url = "https://newyork.craigslist.org/brx/apa/d/bronx-large-3br-2ba-single-family/771234569.html"
        ),
        CraigslistListing(
            id = 104,
            title = "Modern Renovated Studio Apartment in East Village",
            address = "324 E 9th St, New York, NY 10003",
            rent = 2100.0,
            bedrooms = 0,
            bathrooms = 1,
            neighborhood = "East Village, Manhattan",
            landlordName = "Eastside Management",
            landlordPhone = "212-555-0105",
            landlordEmail = "info@eastside-rentals.com",
            description = "Cozy and modern studio apartment in East Village. Renovated bathroom, exposed brick wall, and updated efficiency kitchen. Quiet rear-facing unit. Cats allowed. Close to NYU and Astor Place. Income requirement is 40x rent, but we accept qualified housing vouchers and guarantee programs.",
            postedAgo = "1 day ago",
            voucherFriendly = true,
            url = "https://newyork.craigslist.org/mnh/apa/d/new-york-modern-renovated-studio-east/771234570.html"
        ),
        CraigslistListing(
            id = 105,
            title = "Charming 2 Bedroom in Flushing Queens - Near Train",
            address = "142-20 Franklin Ave, Queens, NY 11355",
            rent = 2300.0,
            bedrooms = 2,
            bathrooms = 1,
            neighborhood = "Flushing, Queens",
            landlordName = "Mrs. Lin",
            landlordPhone = "917-555-0498",
            landlordEmail = "lin.properties.flushing@gmail.com",
            description = "Lovely pre-war 2BR apartment. Big master bedroom, smaller second bedroom perfect for office or child. Hardwood floors, elevator building with laundry room. Convenient location near Main St 7 train. We comply with all fair housing laws and welcome housing choice vouchers.",
            postedAgo = "2 days ago",
            voucherFriendly = true,
            url = "https://newyork.craigslist.org/que/apa/d/queens-charming-2br-flushing/771234571.html"
        ),
        CraigslistListing(
            id = 106,
            title = "Newly Renovated 1BR in Staten Island St. George - No Fee",
            address = "120 Stuyvesant Pl, Staten Island, NY 10301",
            rent = 1700.0,
            bedrooms = 1,
            bathrooms = 1,
            neighborhood = "St. George, Staten Island",
            landlordName = "Gary Miller",
            landlordPhone = "516-555-0812",
            landlordEmail = "gary.miller.pm@gmail.com",
            description = "Freshly painted 1-bedroom unit near the Staten Island Ferry. Beautiful water views, new luxury vinyl plank flooring, and updated kitchen cabinets. Quiet building with on-site super. Housing choice vouchers are fully accepted. Tenant only pays cooking gas and electric.",
            postedAgo = "3 days ago",
            voucherFriendly = true,
            url = "https://newyork.craigslist.org/stn/apa/d/staten-island-newly-renovated-1br-st/771234572.html"
        )
    ))
    val craigslistFeedState: StateFlow<List<CraigslistListing>> = _craigslistFeed.asStateFlow()

    // Generate custom inquiry email for a Craigslist listing optimized for voucher acceptance
    fun generateCraigslistInquiry(craigslistListing: CraigslistListing, onResult: (String) -> Unit) {
        viewModelScope.launch {
            val goal = goalUnitState.value
            val prompt = """
                Draft a highly polite, professional, and confident inquiry email/message regarding the Craigslist apartment listing: "${craigslistListing.title}" at ${craigslistListing.address} with rent $${craigslistListing.rent}.
                Landlord/Agent Name: ${craigslistListing.landlordName}
                
                My Profile Details:
                - Voucher Type: ${goal.voucherType}
                - Voucher Value: $${goal.voucherValue}
                - Bedrooms Needed: ${goal.bedrooms}
                - Intro Bio: ${goal.bioBackground}
                
                Listing Description from Craigslist:
                "${craigslistListing.description}"
                
                Please draft a beautiful, professional, and convincing introduction email/message that:
                - Addresses the agent (${craigslistListing.landlordName}) warmly and professionally.
                - Expresses eager interest in the specific unit.
                - Clearly and confidently introduces my background using my intro bio.
                - States that I have a guaranteed ${goal.voucherType} covering the rent up to $${goal.voucherValue} paid directly by the housing authority, ensuring reliable rent payments on time every single month.
                - Explains that the rental payment is guaranteed by the program, which is a major benefit for landlords.
                - Requests a physical or virtual viewing or application instructions.
                - Keeps the tone respectful, friendly, and highly polished to maximize voucher acceptance chances.
                - Leaves professional placeholders for contact details (such as phone and email).
            """.trimIndent()

            val systemInstruction = "You are Apartment Hunt Companion. You draft professional housing voucher inquiries tailored for landlords, optimized to maximize approval rates."

            val result = GeminiClient.callGemini(
                model = "gemini-3.1-flash-lite",
                prompt = prompt,
                systemInstruction = systemInstruction
            )
            onResult(result)
        }
    }

    // Save a Craigslist listing to local database to start tracking it
    fun trackCraigslistListing(craigslistListing: CraigslistListing, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            val dbListing = Listing(
                address = craigslistListing.address,
                rent = craigslistListing.rent,
                bedrooms = craigslistListing.bedrooms,
                bathrooms = craigslistListing.bathrooms,
                neighborhood = craigslistListing.neighborhood,
                landlordName = craigslistListing.landlordName,
                landlordPhone = craigslistListing.landlordPhone,
                landlordEmail = craigslistListing.landlordEmail,
                voucherAccepted = if (craigslistListing.voucherFriendly) 1 else 0,
                status = "Interested",
                notes = "Saved from Craigslist: ${craigslistListing.title}\n\nOriginal Description:\n${craigslistListing.description}"
            )
            repository.insertListing(dbListing)
            onComplete()
            generateDailySummary()
        }
    }

    fun hasPassedBusinessDays(startTimestamp: Long, currentTimestamp: Long, businessDaysNeeded: Int): Boolean {
        if (startTimestamp >= currentTimestamp) return false
        
        val sDate = Calendar.getInstance().apply {
            timeInMillis = startTimestamp
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        
        val eDate = Calendar.getInstance().apply {
            timeInMillis = currentTimestamp
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        
        var businessDaysCount = 0
        val pointer = sDate.clone() as Calendar
        
        while (pointer.before(eDate)) {
            pointer.add(Calendar.DAY_OF_YEAR, 1)
            val dayOfWeek = pointer.get(Calendar.DAY_OF_WEEK)
            if (dayOfWeek != Calendar.SATURDAY && dayOfWeek != Calendar.SUNDAY) {
                businessDaysCount++
            }
        }
        
        return businessDaysCount >= businessDaysNeeded
    }

    private val notifiedListingIds = mutableSetOf<Int>()

    private fun triggerSystemNotification(reminders: List<Listing>) {
        val context = getApplication<Application>()
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                "follow_up_reminders",
                "Follow-up Reminders",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Reminds you to follow up with landlords if they don't reply within 3 business days."
            }
            notificationManager.createNotificationChannel(channel)
        }
        
        reminders.forEach { listing ->
            if (listing.id !in notifiedListingIds) {
                notifiedListingIds.add(listing.id)
                
                val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)?.apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                }
                val pendingIntent = PendingIntent.getActivity(
                    context,
                    listing.id,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                
                val notification = NotificationCompat.Builder(context, "follow_up_reminders")
                    .setSmallIcon(android.R.drawable.ic_dialog_info)
                    .setContentTitle("Follow-up Reminder")
                    .setContentText("No reply from ${listing.landlordName} for ${listing.address} after 3 business days.")
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .setContentIntent(pendingIntent)
                    .setAutoCancel(true)
                    .build()
                
                notificationManager.notify(listing.id, notification)
            }
        }
    }
}

data class CraigslistListing(
    val id: Int,
    val title: String,
    val address: String,
    val rent: Double,
    val bedrooms: Int,
    val bathrooms: Int,
    val neighborhood: String,
    val landlordName: String,
    val landlordPhone: String,
    val landlordEmail: String,
    val description: String,
    val postedAgo: String,
    val voucherFriendly: Boolean,
    val url: String
)

