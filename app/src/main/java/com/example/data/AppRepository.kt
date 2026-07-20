package com.example.data

import kotlinx.coroutines.flow.Flow

class AppRepository(private val appDao: AppDao) {
    val goalUnit: Flow<GoalUnit?> = appDao.getGoalUnitFlow()
    val allListings: Flow<List<Listing>> = appDao.getAllListings()
    val chatHistory: Flow<List<ChatHistory>> = appDao.getChatHistory()

    suspend fun getGoalUnitDirect(): GoalUnit? = appDao.getGoalUnitDirect()
    suspend fun insertGoalUnit(goalUnit: GoalUnit) = appDao.insertGoalUnit(goalUnit)

    fun getListingByIdFlow(id: Int): Flow<Listing?> = appDao.getListingByIdFlow(id)
    suspend fun getListingByIdDirect(id: Int): Listing? = appDao.getListingByIdDirect(id)
    suspend fun insertListing(listing: Listing): Long = appDao.insertListing(listing)
    suspend fun updateListing(listing: Listing) = appDao.updateListing(listing)
    suspend fun deleteListingById(id: Int) = appDao.deleteListingById(id)

    fun getAllMessagesFlow(): Flow<List<ConversationMessage>> = appDao.getAllMessagesFlow()
    fun getMessagesForListing(listingId: Int): Flow<List<ConversationMessage>> = appDao.getMessagesForListing(listingId)
    suspend fun insertMessage(message: ConversationMessage) = appDao.insertMessage(message)
    suspend fun deleteMessagesForListing(listingId: Int) = appDao.deleteMessagesForListing(listingId)

    suspend fun insertChatMessage(message: ChatHistory) = appDao.insertChatMessage(message)
    suspend fun clearChatHistory() = appDao.clearChatHistory()

    fun getDailySummaryFlow(date: String): Flow<DailySummary?> = appDao.getDailySummaryFlow(date)
    suspend fun getDailySummaryDirect(date: String): DailySummary? = appDao.getDailySummaryDirect(date)
    suspend fun insertDailySummary(summary: DailySummary) = appDao.insertDailySummary(summary)

    // Secure Documents
    val allSecureDocuments: Flow<List<SecureDocument>> = appDao.getAllSecureDocuments()
    fun getSecureDocumentsByCategory(category: String): Flow<List<SecureDocument>> = appDao.getSecureDocumentsByCategory(category)
    suspend fun insertSecureDocument(document: SecureDocument): Long = appDao.insertSecureDocument(document)
    suspend fun deleteSecureDocumentById(id: Int) = appDao.deleteSecureDocumentById(id)
}
