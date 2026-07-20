package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import android.view.ViewGroup
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.ui.viewinterop.AndroidView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.ConversationMessage
import com.example.data.Listing
import com.example.viewmodel.ApartmentHuntViewModel
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.*

// Helper function to read bitmap from Uri
fun uriToBitmap(context: Context, uri: Uri): Bitmap? {
    return try {
        val inputStream: InputStream? = context.contentResolver.openInputStream(uri)
        BitmapFactory.decodeStream(inputStream)
    } catch (e: Exception) {
        null
    }
}

// Format Unix Timestamp to human readable date
fun formatTimestamp(timestamp: Long): String {
    val sdf = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
    return sdf.format(Date(timestamp))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppContent(viewModel: ApartmentHuntViewModel) {
    val context = LocalContext.current
    var currentTab by remember { mutableStateOf("dashboard") }

    // Request notification permissions dynamically on Android 13+
    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
        val permissionLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission()
        ) { _ -> }
        LaunchedEffect(Unit) {
            permissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    
    // Observed states from ViewModel
    val goalUnit by viewModel.goalUnitState.collectAsStateWithLifecycle()
    val listings by viewModel.listingsState.collectAsStateWithLifecycle()
    val reminders by viewModel.remindersState.collectAsStateWithLifecycle()
    val dailySummaryText by viewModel.dailySummary.collectAsStateWithLifecycle()
    val isGeneratingSummary by viewModel.isGeneratingSummary.collectAsStateWithLifecycle()

    // Screen state details (e.g., viewing a specific listing's details)
    var selectedListingForDetail by remember { mutableStateOf<Listing?>(null) }
    var isAddingListing by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(com.example.ui.theme.Indigo600),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Apartment,
                                contentDescription = "App Icon",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Companion",
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = com.example.ui.theme.Slate900
                            )
                            Text(
                                text = "HUNT STATUS: ACTIVE",
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = com.example.ui.theme.Indigo500,
                                letterSpacing = 0.5.sp
                            )
                        }
                    }
                },
                actions = {
                    Box(
                        modifier = Modifier
                            .padding(end = 12.dp)
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(com.example.ui.theme.Slate100)
                            .clickable { },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = "Profile",
                            tint = com.example.ui.theme.Slate600,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            NavigationBar(
                windowInsets = WindowInsets.navigationBars,
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp
            ) {
                NavigationBarItem(
                    selected = currentTab == "dashboard" && selectedListingForDetail == null,
                    onClick = {
                        selectedListingForDetail = null
                        isAddingListing = false
                        currentTab = "dashboard"
                    },
                    icon = { Icon(Icons.Default.Dashboard, contentDescription = "Dashboard") },
                    label = { Text("Dashboard") },
                    modifier = Modifier.testTag("tab_dashboard")
                )
                NavigationBarItem(
                    selected = currentTab == "listings" || selectedListingForDetail != null,
                    onClick = {
                        isAddingListing = false
                        currentTab = "listings"
                    },
                    icon = { Icon(Icons.Default.FormatListBulleted, contentDescription = "Listings") },
                    label = { Text("Listings") },
                    modifier = Modifier.testTag("tab_listings")
                )
                NavigationBarItem(
                    selected = currentTab == "map" && selectedListingForDetail == null,
                    onClick = {
                        selectedListingForDetail = null
                        isAddingListing = false
                        currentTab = "map"
                    },
                    icon = { Icon(Icons.Default.Map, contentDescription = "Inquiries Map") },
                    label = { Text("Map") },
                    modifier = Modifier.testTag("tab_map")
                )
                NavigationBarItem(
                    selected = currentTab == "chat" && selectedListingForDetail == null,
                    onClick = {
                        selectedListingForDetail = null
                        isAddingListing = false
                        currentTab = "chat"
                    },
                    icon = { Icon(Icons.Default.QuestionAnswer, contentDescription = "AI Companion") },
                    label = { Text("AI Companion") },
                    modifier = Modifier.testTag("tab_chat")
                )
                NavigationBarItem(
                    selected = currentTab == "scanner" && selectedListingForDetail == null,
                    onClick = {
                        selectedListingForDetail = null
                        isAddingListing = false
                        currentTab = "scanner"
                    },
                    icon = { Icon(Icons.Default.DocumentScanner, contentDescription = "Flyer Scanner") },
                    label = { Text("Scanner") },
                    modifier = Modifier.testTag("tab_scanner")
                )
                NavigationBarItem(
                    selected = currentTab == "vault" && selectedListingForDetail == null,
                    onClick = {
                        selectedListingForDetail = null
                        isAddingListing = false
                        currentTab = "vault"
                    },
                    icon = { Icon(Icons.Default.Lock, contentDescription = "Secure Vault") },
                    label = { Text("Vault") },
                    modifier = Modifier.testTag("tab_vault")
                )
            }
        },
        modifier = Modifier.fillMaxSize()
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Check if viewing listing detail
            if (selectedListingForDetail != null) {
                ListingDetailScreen(
                    listing = selectedListingForDetail!!,
                    viewModel = viewModel,
                    onBack = { selectedListingForDetail = null }
                )
            } else if (isAddingListing) {
                AddListingScreen(
                    viewModel = viewModel,
                    onBack = { isAddingListing = false }
                )
            } else {
                when (currentTab) {
                    "dashboard" -> DashboardTab(
                        viewModel = viewModel,
                        onEditGoalClick = { currentTab = "dashboard" }, // Edits in line
                        onListingClick = { selectedListingForDetail = it },
                        onVaultClick = { currentTab = "vault" }
                    )
                    "listings" -> ListingsTab(
                        viewModel = viewModel,
                        onAddListingClick = { isAddingListing = true },
                        onListingClick = { selectedListingForDetail = it }
                    )
                    "map" -> MapTab(
                        viewModel = viewModel,
                        onListingClick = { selectedListingForDetail = it }
                    )
                    "chat" -> ChatTab(viewModel = viewModel)
                    "scanner" -> ScannerTab(
                        viewModel = viewModel,
                        onListingAdded = {
                            selectedListingForDetail = null
                            currentTab = "listings"
                        }
                    )
                    "vault" -> VaultTab(viewModel = viewModel)
                }
            }
        }
    }
}

// ==========================================
// TAB 1: DASHBOARD
// ==========================================
@Composable
fun DashboardTab(
    viewModel: ApartmentHuntViewModel,
    onEditGoalClick: () -> Unit,
    onListingClick: (Listing) -> Unit,
    onVaultClick: () -> Unit
) {
    val goalUnit by viewModel.goalUnitState.collectAsStateWithLifecycle()
    val dailySummaryText by viewModel.dailySummary.collectAsStateWithLifecycle()
    val isGeneratingSummary by viewModel.isGeneratingSummary.collectAsStateWithLifecycle()
    val reminders by viewModel.remindersState.collectAsStateWithLifecycle()
    val followUpReminders by viewModel.followUpRemindersState.collectAsStateWithLifecycle()
    val listings by viewModel.listingsState.collectAsStateWithLifecycle()

    val voucherReadyCount = listings.count { it.voucherAccepted == 1 }
    val pendingRepliesCount = listings.count { it.status.equals("Inquired", ignoreCase = true) || it.status.equals("Interested", ignoreCase = true) }

    var isEditingGoal by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Welcome and Heading
        item {
            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                Text(
                    text = "Welcome Back!",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = com.example.ui.theme.Slate900
                )
                Text(
                    text = "Track progress, prefill inquiries, and follow up with landlords.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = com.example.ui.theme.Slate600
                )
            }
        }

        // Daily Search Summary Card (Gradient/Indigo styled)
        item {
            val gradientBrush = Brush.linearGradient(
                colors = listOf(
                    com.example.ui.theme.Indigo600,
                    com.example.ui.theme.Indigo500
                )
            )
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = Color.Transparent)
            ) {
                Box(
                    modifier = Modifier
                        .background(gradientBrush)
                        .padding(20.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = "AI Summary",
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Daily Search Summary",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }

                            IconButton(
                                onClick = { viewModel.generateDailySummary() },
                                enabled = !isGeneratingSummary,
                                modifier = Modifier.testTag("refresh_summary_button")
                            ) {
                                if (isGeneratingSummary) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = Color.White)
                                } else {
                                    Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = Color.White)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = dailySummaryText,
                            style = MaterialTheme.typography.bodyMedium,
                            lineHeight = 22.sp,
                            color = Color(0xFFEEF2F6) // soft white/indigo-100
                        )

                        // Embedded goal badges matching the HTML design block
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.White.copy(alpha = 0.15f))
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.TrackChanges,
                                    contentDescription = "Target",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Goal: ${goalUnit.bedrooms}BR in ${goalUnit.neighborhood} w/ Voucher Approval",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }

        // Quick Stats Grid Item
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Voucher Ready Stat Card
                Card(
                    modifier = Modifier
                        .weight(1f)
                        .border(
                            1.dp,
                            com.example.ui.theme.Emerald50.copy(alpha = 0.8f),
                            RoundedCornerShape(24.dp)
                        ),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = com.example.ui.theme.Emerald50
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Voucher Ready",
                            tint = com.example.ui.theme.Emerald600,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = String.format("%02d", voucherReadyCount),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF064E3B)
                        )
                        Text(
                            text = "Voucher Ready",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF047857),
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                // Pending Replies Stat Card
                Card(
                    modifier = Modifier
                        .weight(1f)
                        .border(
                            1.dp,
                            com.example.ui.theme.Amber50.copy(alpha = 0.8f),
                            RoundedCornerShape(24.dp)
                        ),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = com.example.ui.theme.Amber50
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = "Pending Replies",
                            tint = com.example.ui.theme.Amber600,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = String.format("%02d", pendingRepliesCount),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF78350F)
                        )
                        Text(
                            text = "Pending Replies",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFB45309),
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        // Secure Digital Vault Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onVaultClick() }
                    .border(
                        1.dp,
                        com.example.ui.theme.Indigo50.copy(alpha = 0.8f),
                        RoundedCornerShape(24.dp)
                    ),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = com.example.ui.theme.Indigo50.copy(alpha = 0.5f)
                )
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(com.example.ui.theme.Indigo100),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "Vault Icon",
                                tint = com.example.ui.theme.Indigo600,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Secure Digital Vault",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = com.example.ui.theme.Slate900
                            )
                            Text(
                                text = "Securely manage vouchers, IDs, & proof of income",
                                style = MaterialTheme.typography.bodySmall,
                                color = com.example.ui.theme.Slate600
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = "Go to Vault",
                        tint = com.example.ui.theme.Indigo600,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }

        // Goal Unit Info & Form Card (Vibrant Slate / CardWhite Theme)
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        com.example.ui.theme.Slate100,
                        RoundedCornerShape(24.dp)
                    ),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(com.example.ui.theme.Indigo100),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.TrackChanges,
                                    contentDescription = "Goal Icon",
                                    tint = com.example.ui.theme.Indigo600,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Your Target Apartment Goal",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = com.example.ui.theme.Slate800
                            )
                        }
                        IconButton(
                            onClick = { isEditingGoal = !isEditingGoal },
                            modifier = Modifier.testTag("edit_goal_button")
                        ) {
                            Icon(
                                imageVector = if (isEditingGoal) Icons.Default.Close else Icons.Default.Edit,
                                contentDescription = "Edit Goal",
                                tint = com.example.ui.theme.Indigo600
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    if (isEditingGoal) {
                        // Editable Form
                        var rent by remember { mutableStateOf(goalUnit.goalRent.toString()) }
                        var beds by remember { mutableStateOf(goalUnit.bedrooms.toString()) }
                        var baths by remember { mutableStateOf(goalUnit.bathrooms.toString()) }
                        var neighborhood by remember { mutableStateOf(goalUnit.neighborhood) }
                        var voucherType by remember { mutableStateOf(goalUnit.voucherType) }
                        var voucherValue by remember { mutableStateOf(goalUnit.voucherValue.toString()) }
                        var bio by remember { mutableStateOf(goalUnit.bioBackground) }

                        OutlinedTextField(
                            value = rent,
                            onValueChange = { rent = it },
                            label = { Text("Target Maximum Rent ($)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).testTag("input_goal_rent")
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = beds,
                                onValueChange = { beds = it },
                                label = { Text("Bedrooms") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f).padding(vertical = 4.dp).testTag("input_goal_beds")
                            )
                            OutlinedTextField(
                                value = baths,
                                onValueChange = { baths = it },
                                label = { Text("Bathrooms") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f).padding(vertical = 4.dp).testTag("input_goal_baths")
                            )
                        }
                        OutlinedTextField(
                            value = neighborhood,
                            onValueChange = { neighborhood = it },
                            label = { Text("Preferred Neighborhood") },
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).testTag("input_goal_neighborhood")
                        )
                        OutlinedTextField(
                            value = voucherType,
                            onValueChange = { voucherType = it },
                            label = { Text("Voucher Type (e.g. Section 8, CityFHEPS)") },
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).testTag("input_voucher_type")
                        )
                        OutlinedTextField(
                            value = voucherValue,
                            onValueChange = { voucherValue = it },
                            label = { Text("Voucher Value / Maximum Coverage ($)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).testTag("input_voucher_value")
                        )
                        OutlinedTextField(
                            value = bio,
                            onValueChange = { bio = it },
                            label = { Text("Tenant Intro Bio (Prefills inquiries)") },
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).testTag("input_tenant_bio")
                        )

                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = {
                                viewModel.updateGoalUnit(
                                    goalRent = rent.toDoubleOrNull() ?: 0.0,
                                    bedrooms = beds.toIntOrNull() ?: 1,
                                    bathrooms = baths.toIntOrNull() ?: 1,
                                    neighborhood = neighborhood,
                                    voucherType = voucherType,
                                    voucherValue = voucherValue.toDoubleOrNull() ?: 0.0,
                                    bioBackground = bio
                                )
                                isEditingGoal = false
                            },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth().testTag("save_goal_button")
                        ) {
                            Text("Save Goal & Update Search")
                        }
                    } else {
                        // Display view with beautiful icons and typography matching the theme
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.AttachMoney, contentDescription = "Rent Limit", tint = com.example.ui.theme.Indigo500, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Rent Limit: ", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium, color = com.example.ui.theme.Slate600)
                                Text("$${goalUnit.goalRent}/mo", style = MaterialTheme.typography.bodyMedium, color = com.example.ui.theme.Slate800)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Hotel, contentDescription = "Layout", tint = com.example.ui.theme.Indigo500, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Layout: ", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium, color = com.example.ui.theme.Slate600)
                                Text("${goalUnit.bedrooms} BR / ${goalUnit.bathrooms} BA", style = MaterialTheme.typography.bodyMedium, color = com.example.ui.theme.Slate800)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.LocationOn, contentDescription = "Neighborhood", tint = com.example.ui.theme.Indigo500, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Neighborhood: ", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium, color = com.example.ui.theme.Slate600)
                                Text(goalUnit.neighborhood, style = MaterialTheme.typography.bodyMedium, color = com.example.ui.theme.Slate800)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.ConfirmationNumber, contentDescription = "Voucher Program", tint = com.example.ui.theme.Indigo500, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Voucher Program: ", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium, color = com.example.ui.theme.Slate600)
                                Text("${goalUnit.voucherType} (Covers up to $${goalUnit.voucherValue})", style = MaterialTheme.typography.bodyMedium, color = com.example.ui.theme.Slate800)
                            }
                            Column(modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.AccountBox, contentDescription = "Bio", tint = com.example.ui.theme.Indigo500, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Your Bio Background: ", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium, color = com.example.ui.theme.Slate600)
                                }
                                Text(
                                    text = goalUnit.bioBackground.ifEmpty { "None set yet. Add a brief bio to prefill applications and landlord inquiries!" },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (goalUnit.bioBackground.isEmpty()) com.example.ui.theme.Slate400 else com.example.ui.theme.Slate800,
                                    modifier = Modifier.padding(start = 22.dp, top = 2.dp),
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Landlord No-Reply Alerts (3+ Business Days)
        if (followUpReminders.isNotEmpty()) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = "No Reply Alerts",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Landlord No-Reply Alerts (3+ Bus. Days)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            items(followUpReminders) { listing ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onListingClick(listing) }
                        .border(1.5.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f), RoundedCornerShape(24.dp)),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.1f))
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = listing.address,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodyLarge,
                                color = com.example.ui.theme.Slate800
                            )
                            Text(
                                text = "Landlord: ${listing.landlordName} | Rent: $${listing.rent}",
                                style = MaterialTheme.typography.bodySmall,
                                color = com.example.ui.theme.Slate600
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.HourglassEmpty, contentDescription = "Waiting", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "No reply received to your initial inquiry.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        Button(
                            onClick = { onListingClick(listing) },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                            modifier = Modifier.height(36.dp)
                        ) {
                            Text("Draft Follow-up", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Reminders & Urgent Follow Ups
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.NotificationsActive,
                    contentDescription = "Alerts",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Follow-Up Reminders Needed",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = com.example.ui.theme.Slate800
                )
            }
        }

        if (reminders.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                ) {
                    Box(modifier = Modifier.padding(16.dp), contentAlignment = Alignment.Center) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CheckCircle, contentDescription = "All good", tint = com.example.ui.theme.Emerald600)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                "No pending follow-ups! You are completely up to date.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = com.example.ui.theme.Slate800
                            )
                        }
                    }
                }
            }
        } else {
            items(reminders) { listing ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onListingClick(listing) }
                        .border(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.2f), RoundedCornerShape(24.dp)),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = listing.address,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodyLarge,
                                color = com.example.ui.theme.Slate800
                            )
                            Text(
                                text = "Rent: $${listing.rent} | Contact: ${listing.landlordName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = com.example.ui.theme.Slate600
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.AccessTime, contentDescription = "Overdue", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Overdue since: ${formatTimestamp(listing.nextFollowUpDate)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        Button(
                            onClick = { onListingClick(listing) },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                            modifier = Modifier.height(36.dp)
                        ) {
                            Text("Action", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

// ==========================================
// TAB 2: TRACK LISTINGS
// ==========================================
@Composable
fun ListingsTab(
    viewModel: ApartmentHuntViewModel,
    onAddListingClick: () -> Unit,
    onListingClick: (Listing) -> Unit
) {
    val listings by viewModel.listingsState.collectAsStateWithLifecycle()
    val craigslistFeed by viewModel.craigslistFeedState.collectAsStateWithLifecycle()
    
    var activeSubTab by remember { mutableStateOf("tracked") } // "tracked" or "craigslist"
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("All") }
    
    // Craigslist details dialog state
    var selectedCraigslistListing by remember { mutableStateOf<com.example.viewmodel.CraigslistListing?>(null) }
    var craigslistDraftInquiry by remember { mutableStateOf<String?>(null) }
    var isGeneratingCraigslistInquiry by remember { mutableStateOf(false) }
    
    val context = LocalContext.current

    val filteredListings = listings.filter {
        val matchesQuery = it.address.contains(searchQuery, ignoreCase = true) ||
                it.neighborhood.contains(searchQuery, ignoreCase = true) ||
                it.landlordName.contains(searchQuery, ignoreCase = true)
        val matchesFilter = statusFilter == "All" || it.status.equals(statusFilter, ignoreCase = true)
        matchesQuery && matchesFilter
    }

    val filteredCraigslist = craigslistFeed.filter {
        it.title.contains(searchQuery, ignoreCase = true) ||
                it.neighborhood.contains(searchQuery, ignoreCase = true) ||
                it.description.contains(searchQuery, ignoreCase = true) ||
                it.landlordName.contains(searchQuery, ignoreCase = true)
    }

    Scaffold(
        floatingActionButton = {
            if (activeSubTab == "tracked") {
                ExtendedFloatingActionButton(
                    onClick = onAddListingClick,
                    icon = { Icon(Icons.Default.Add, contentDescription = "Add") },
                    text = { Text("Track Unit") },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("add_listing_fab")
                )
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
        ) {
            // Sliding Tab Selector
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (activeSubTab == "tracked") MaterialTheme.colorScheme.primary else Color.Transparent)
                        .clickable { 
                            activeSubTab = "tracked" 
                            searchQuery = "" // clear search query on tab switch
                        }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Tracked Units",
                        color = if (activeSubTab == "tracked") MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (activeSubTab == "craigslist") MaterialTheme.colorScheme.primary else Color.Transparent)
                        .clickable { 
                            activeSubTab = "craigslist" 
                            searchQuery = "" // clear search query on tab switch
                        }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(com.example.ui.theme.Emerald600)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Craigslist Feed",
                            color = if (activeSubTab == "craigslist") MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

            if (activeSubTab == "tracked") {
                Text(
                    text = "Tracked Apartments & Landlords",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                // Search Bar
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search by address, landlord, or neighborhood...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
                    modifier = Modifier.fillMaxWidth().testTag("search_listings_input"),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Filter Chips
                val statusList = listOf("All", "Interested", "Inquired", "Scheduled", "Applied", "Accepted", "Rejected")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        horizontalAlignment = Alignment.Start
                    ) {
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                statusList.forEach { filter ->
                                    FilterChip(
                                        selected = statusFilter == filter,
                                        onClick = { statusFilter = filter },
                                        label = { Text(filter) }
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (filteredListings.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.HomeWork,
                                contentDescription = "Empty",
                                modifier = Modifier.size(64.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "No listings found.",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Add a new apartment or scan a flyer to get started!",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filteredListings) { listing ->
                            ListingCard(listing = listing, onClick = { onListingClick(listing) })
                        }
                    }
                }
            } else {
                // CRAIGSLIST FEED VIEW
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(bottom = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.FormatListBulleted,
                        contentDescription = "Craigslist Feed",
                        tint = com.example.ui.theme.Emerald600,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Craigslist Live Listings",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = com.example.ui.theme.Emerald600
                    )
                }
                
                Text(
                    text = "Browse real-time apartments from Craigslist. Easily generate custom inquiry emails optimized for housing vouchers or track them in your Saved list.",
                    style = MaterialTheme.typography.bodySmall,
                    color = com.example.ui.theme.Slate600,
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                // Search Bar for Craigslist
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search Craigslist by neighborhood, title, keywords...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
                    modifier = Modifier.fillMaxWidth().testTag("search_craigslist_input"),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(16.dp))

                if (filteredCraigslist.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.HomeWork,
                                contentDescription = "No Craigslist listings",
                                modifier = Modifier.size(64.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "No matching Craigslist posts found.",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filteredCraigslist) { listing ->
                            CraigslistListingCard(listing = listing, onClick = { selectedCraigslistListing = listing })
                        }
                    }
                }
            }
        }
    }

    // Detail Dialog for Craigslist Listing
    if (selectedCraigslistListing != null) {
        val listing = selectedCraigslistListing!!
        val isAlreadyTracked = listings.any { it.address.equals(listing.address, ignoreCase = true) }

        Dialog(onDismissRequest = { 
            selectedCraigslistListing = null 
            craigslistDraftInquiry = null
        }) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .heightIn(max = 580.dp),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
            ) {
                Column(
                    modifier = Modifier
                        .padding(20.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Craigslist Post Details",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = com.example.ui.theme.Emerald600
                        )
                        IconButton(onClick = { selectedCraigslistListing = null }) {
                            Icon(Icons.Default.Close, contentDescription = "Close")
                        }
                    }

                    Text(
                        text = listing.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = com.example.ui.theme.Slate900
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AssistChip(
                            onClick = {},
                            label = { Text("$${listing.rent.toInt()}/mo") },
                            leadingIcon = { Icon(Icons.Default.AttachMoney, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        )
                        AssistChip(
                            onClick = {},
                            label = { Text("${listing.bedrooms} BR / ${listing.bathrooms} BA") },
                            leadingIcon = { Icon(Icons.Default.Hotel, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        )
                    }

                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.LocationOn, contentDescription = null, tint = com.example.ui.theme.Slate600, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(text = listing.address, style = MaterialTheme.typography.bodyMedium, color = com.example.ui.theme.Slate800)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Person, contentDescription = null, tint = com.example.ui.theme.Slate600, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(text = "Landlord: ${listing.landlordName}", style = MaterialTheme.typography.bodyMedium, color = com.example.ui.theme.Slate800)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Schedule, contentDescription = null, tint = com.example.ui.theme.Slate600, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(text = "Posted: ${listing.postedAgo}", style = MaterialTheme.typography.bodyMedium, color = com.example.ui.theme.Slate800)
                            }
                        }
                    }

                    Text(
                        text = "Original Description",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = com.example.ui.theme.Slate900
                    )

                    Text(
                        text = listing.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = com.example.ui.theme.Slate600
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    if (craigslistDraftInquiry != null) {
                        Text(
                            text = "✨ Voucher-Optimized Inquiry Draft",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = com.example.ui.theme.Indigo600
                        )
                        OutlinedTextField(
                            value = craigslistDraftInquiry!!,
                            onValueChange = { craigslistDraftInquiry = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp),
                            textStyle = MaterialTheme.typography.bodySmall
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    val clip = ClipData.newPlainText("Craigslist Voucher Draft", craigslistDraftInquiry)
                                    clipboard.setPrimaryClip(clip)
                                    Toast.makeText(context, "Copied email draft to clipboard!", Toast.LENGTH_SHORT).show()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = com.example.ui.theme.Indigo600),
                                modifier = Modifier.weight(1.5f)
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Copy Draft", fontSize = 11.sp)
                            }
                            
                            Button(
                                onClick = { craigslistDraftInquiry = null },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Hide", fontSize = 11.sp)
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                isGeneratingCraigslistInquiry = true
                                viewModel.generateCraigslistInquiry(listing) { draft ->
                                    craigslistDraftInquiry = draft
                                    isGeneratingCraigslistInquiry = false
                                }
                            },
                            enabled = !isGeneratingCraigslistInquiry,
                            modifier = Modifier.weight(1.2f).testTag("generate_craigslist_inquiry_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = com.example.ui.theme.Emerald600)
                        ) {
                            if (isGeneratingCraigslistInquiry) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                            } else {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Draft Email", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        Button(
                            onClick = {
                                viewModel.trackCraigslistListing(listing) {
                                    Toast.makeText(context, "Listing added to tracked database!", Toast.LENGTH_SHORT).show()
                                }
                            },
                            enabled = !isAlreadyTracked,
                            modifier = Modifier.weight(1f).testTag("track_craigslist_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = if (isAlreadyTracked) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary)
                        ) {
                            Icon(if (isAlreadyTracked) Icons.Default.CheckCircle else Icons.Default.HomeWork, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (isAlreadyTracked) "Tracked" else "Track Unit", fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CraigslistListingCard(listing: com.example.viewmodel.CraigslistListing, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .border(1.dp, com.example.ui.theme.Slate100, RoundedCornerShape(24.dp)),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = listing.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = com.example.ui.theme.Slate900,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.LocationOn, contentDescription = null, tint = com.example.ui.theme.Slate400, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = listing.neighborhood,
                            style = MaterialTheme.typography.bodySmall,
                            color = com.example.ui.theme.Slate400
                        )
                    }
                }
                Text(
                    text = "$${listing.rent.toInt()}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = com.example.ui.theme.Indigo600,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Hotel, contentDescription = null, tint = com.example.ui.theme.Slate400, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(text = "${listing.bedrooms} BR", style = MaterialTheme.typography.bodySmall, color = com.example.ui.theme.Slate600)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Apartment, contentDescription = null, tint = com.example.ui.theme.Slate400, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(text = "${listing.bathrooms} BA", style = MaterialTheme.typography.bodySmall, color = com.example.ui.theme.Slate600)
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (listing.voucherFriendly) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(com.example.ui.theme.Emerald50)
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "Vouchers Welcomed",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = com.example.ui.theme.Emerald600
                            )
                        }
                    }
                    Text(
                        text = listing.postedAgo,
                        fontSize = 11.sp,
                        color = com.example.ui.theme.Slate400,
                        fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
                    )
                }
            }
        }
    }
}


@Composable
fun ListingCard(listing: Listing, onClick: () -> Unit) {
    val statusColor = when (listing.status) {
        "Accepted" -> com.example.ui.theme.Emerald600
        "Applied" -> com.example.ui.theme.Indigo600
        "Scheduled" -> Color(0xFF8B5CF6) // Elegant Purple
        "Inquired" -> com.example.ui.theme.Amber600
        "Interested" -> com.example.ui.theme.Slate600
        "Rejected" -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.secondary
    }

    val voucherStatusText = when (listing.voucherAccepted) {
        1 -> "Accepts Voucher"
        -1 -> "No Vouchers"
        else -> "Voucher Unknown"
    }

    val voucherStatusBg = when (listing.voucherAccepted) {
        1 -> com.example.ui.theme.Emerald50
        -1 -> Color(0xFFFEE2E2)
        else -> com.example.ui.theme.Slate100
    }

    val voucherStatusColor = when (listing.voucherAccepted) {
        1 -> com.example.ui.theme.Emerald600
        -1 -> Color(0xFFEF4444)
        else -> com.example.ui.theme.Slate600
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .testTag("listing_item_${listing.id}")
            .border(1.dp, com.example.ui.theme.Slate100, RoundedCornerShape(24.dp)),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = listing.address,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = com.example.ui.theme.Slate900,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${listing.bedrooms} BR / ${listing.bathrooms} BA  •  ${listing.neighborhood}",
                        style = MaterialTheme.typography.bodySmall,
                        color = com.example.ui.theme.Slate600
                    )
                }
                Text(
                    text = "$${listing.rent}/mo",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = com.example.ui.theme.Indigo600
                )
            }

            if (listing.neighborhoodNotes.isNotEmpty() || listing.landlordInteractionNotes.isNotEmpty() || listing.pros.isNotEmpty() || listing.cons.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (listing.neighborhoodNotes.isNotEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(12.dp), tint = com.example.ui.theme.Indigo600)
                            Spacer(modifier = Modifier.width(2.dp))
                            Text("Neighborhood Notes", style = MaterialTheme.typography.labelSmall, color = com.example.ui.theme.Slate600, fontSize = 9.sp)
                        }
                    }
                    if (listing.landlordInteractionNotes.isNotEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(12.dp), tint = com.example.ui.theme.Indigo600)
                            Spacer(modifier = Modifier.width(2.dp))
                            Text("Landlord Interaction Notes", style = MaterialTheme.typography.labelSmall, color = com.example.ui.theme.Slate600, fontSize = 9.sp)
                        }
                    }
                    if (listing.pros.isNotEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.ThumbUp, contentDescription = null, modifier = Modifier.size(12.dp), tint = Color(0xFF4CAF50))
                            Spacer(modifier = Modifier.width(2.dp))
                            Text("Pros", style = MaterialTheme.typography.labelSmall, color = Color(0xFF4CAF50), fontSize = 9.sp)
                        }
                    }
                    if (listing.cons.isNotEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.ThumbDown, contentDescription = null, modifier = Modifier.size(12.dp), tint = Color(0xFFF44336))
                            Spacer(modifier = Modifier.width(2.dp))
                            Text("Cons", style = MaterialTheme.typography.labelSmall, color = Color(0xFFF44336), fontSize = 9.sp)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Landlord Contact
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Person,
                        contentDescription = "Landlord",
                        modifier = Modifier.size(16.dp),
                        tint = com.example.ui.theme.Slate400
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = listing.landlordName,
                        style = MaterialTheme.typography.bodySmall,
                        color = com.example.ui.theme.Slate600,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    // Voucher Badge
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(voucherStatusBg)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = voucherStatusText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = voucherStatusColor
                        )
                    }

                    // Status Badge
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(statusColor.copy(alpha = 0.15f))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = listing.status,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = statusColor
                        )
                    }
                }
            }
        }
    }
}

// ==========================================
// SCREEN: LISTING DETAIL MODE
// ==========================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListingDetailScreen(
    listing: Listing,
    viewModel: ApartmentHuntViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val messageList by viewModel.getMessages(listing.id).collectAsStateWithLifecycle(emptyList())

    val followUpReminders by viewModel.followUpRemindersState.collectAsStateWithLifecycle()
    val isNoReplyRemind = followUpReminders.any { it.id == listing.id }

    var generatedInquiry by remember { mutableStateOf<String?>(null) }
    var generatedReply by remember { mutableStateOf<String?>(null) }
    var isGeneratingInquiry by remember { mutableStateOf(false) }
    var isGeneratingReply by remember { mutableStateOf(false) }
    var isGeneratingFollowUp by remember { mutableStateOf(false) }

    var inputLandlordLastMessage by remember { mutableStateOf("") }
    var logMsgInput by remember { mutableStateOf("") }
    var isLoggedSenderLandlord by remember { mutableStateOf(false) }

    var showDraftDialogText by remember { mutableStateOf<String?>(null) }

    var editGeneralNotes by remember(listing.notes) { mutableStateOf(listing.notes) }
    var editNeighborhoodNotes by remember(listing.neighborhoodNotes) { mutableStateOf(listing.neighborhoodNotes) }
    var editLandlordInteractionNotes by remember(listing.landlordInteractionNotes) { mutableStateOf(listing.landlordInteractionNotes) }
    var editPros by remember(listing.pros) { mutableStateOf(listing.pros) }
    var editCons by remember(listing.cons) { mutableStateOf(listing.cons) }
    var editLandlordName by remember(listing.landlordName) { mutableStateOf(listing.landlordName) }
    var editLandlordPhone by remember(listing.landlordPhone) { mutableStateOf(listing.landlordPhone) }
    var editLandlordEmail by remember(listing.landlordEmail) { mutableStateOf(listing.landlordEmail) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Back Navigation
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onBack() }
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                Spacer(modifier = Modifier.width(8.dp))
                Text("Back to Listings", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        }

        // Overdue No-Reply Follow-Up Alert Banner
        if (isNoReplyRemind) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth().testTag("no_reply_followup_banner"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Warning, contentDescription = "Overdue follow up", tint = MaterialTheme.colorScheme.error)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                "Overdue Follow-Up Alert",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "It has been 3+ business days since you sent your inquiry to ${listing.landlordName}, and no reply has been received yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = {
                                isGeneratingFollowUp = true
                                viewModel.generateFollowUp(listing) { draft ->
                                    showDraftDialogText = draft
                                    isGeneratingFollowUp = false
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.fillMaxWidth().testTag("banner_draft_followup_button")
                        ) {
                            if (isGeneratingFollowUp) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onError)
                            } else {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Draft Follow-up Message", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // Header listing info card
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = listing.address,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${listing.bedrooms} BR / ${listing.bathrooms} BA • ${listing.neighborhood}",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "$${listing.rent}/mo",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Divider()

                    Spacer(modifier = Modifier.height(12.dp))

                    // Editable statuses inside Detail screen
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Current Status", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                            var statusExpanded by remember { mutableStateOf(false) }
                            Box {
                                OutlinedButton(
                                    onClick = { statusExpanded = true },
                                    modifier = Modifier.fillMaxWidth().testTag("change_status_dropdown")
                                ) {
                                    Text(listing.status)
                                }
                                DropdownMenu(expanded = statusExpanded, onDismissRequest = { statusExpanded = false }) {
                                    listOf("Interested", "Inquired", "Scheduled", "Applied", "Accepted", "Rejected").forEach { s ->
                                        DropdownMenuItem(
                                            text = { Text(s) },
                                            onClick = {
                                                viewModel.updateListing(listing.copy(status = s))
                                                statusExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text("Voucher Status", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                            var voucherExpanded by remember { mutableStateOf(false) }
                            Box {
                                OutlinedButton(
                                    onClick = { voucherExpanded = true },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        when (listing.voucherAccepted) {
                                            1 -> "Accepts Voucher"
                                            -1 -> "Denied Voucher"
                                            else -> "Voucher Unknown"
                                        }
                                    )
                                }
                                DropdownMenu(expanded = voucherExpanded, onDismissRequest = { voucherExpanded = false }) {
                                    DropdownMenuItem(text = { Text("Accepts Voucher") }, onClick = {
                                        viewModel.updateListing(listing.copy(voucherAccepted = 1))
                                        voucherExpanded = false
                                    })
                                    DropdownMenuItem(text = { Text("Denied Voucher") }, onClick = {
                                        viewModel.updateListing(listing.copy(voucherAccepted = -1))
                                        voucherExpanded = false
                                    })
                                    DropdownMenuItem(text = { Text("Voucher Unknown") }, onClick = {
                                        viewModel.updateListing(listing.copy(voucherAccepted = 0))
                                        voucherExpanded = false
                                    })
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text("Next Follow Up Reminder: ", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                        Text(formatTimestamp(listing.nextFollowUpDate), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }

                    // Note: Old static notes removed. They are now managed in the comprehensive card below.
                }
            }
        }

        // Neighborhood & Landlord Notes & Pros/Cons Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth().testTag("neighborhood_landlord_notes_card"),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                "Neighborhood & Landlord Notes",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        
                        val hasChanges = editGeneralNotes != listing.notes ||
                                editNeighborhoodNotes != listing.neighborhoodNotes ||
                                editLandlordInteractionNotes != listing.landlordInteractionNotes ||
                                editPros != listing.pros ||
                                editCons != listing.cons
                                
                        if (hasChanges) {
                            Button(
                                onClick = {
                                    viewModel.updateListing(
                                        listing.copy(
                                            notes = editGeneralNotes,
                                            neighborhoodNotes = editNeighborhoodNotes,
                                            landlordInteractionNotes = editLandlordInteractionNotes,
                                            pros = editPros,
                                            cons = editCons
                                        )
                                    )
                                    Toast.makeText(context, "Saved changes successfully!", Toast.LENGTH_SHORT).show()
                                },
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Default.Save, contentDescription = "Save", modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Save Updates", fontSize = 12.sp)
                            }
                        }
                    }

                    Divider()

                    // General Notes
                    Column {
                        Text(
                            "General Notes",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        OutlinedTextField(
                            value = editGeneralNotes,
                            onValueChange = { editGeneralNotes = it },
                            placeholder = { Text("Add general highlights, view dates, rent details...") },
                            modifier = Modifier.fillMaxWidth().testTag("detail_edit_general_notes"),
                            maxLines = 4,
                            textStyle = MaterialTheme.typography.bodyMedium
                        )
                    }

                    // Neighborhood Notes
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                "Neighborhood & Environment Notes",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        OutlinedTextField(
                            value = editNeighborhoodNotes,
                            onValueChange = { editNeighborhoodNotes = it },
                            placeholder = { Text("E.g. safety, transport vibe, nearest trains, supermarkets...") },
                            modifier = Modifier.fillMaxWidth().testTag("detail_edit_neighborhood_notes"),
                            maxLines = 4,
                            textStyle = MaterialTheme.typography.bodyMedium
                        )
                    }

                    // Landlord Notes
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                "Landlord Interaction Notes",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        OutlinedTextField(
                            value = editLandlordInteractionNotes,
                            onValueChange = { editLandlordInteractionNotes = it },
                            placeholder = { Text("E.g. responsiveness, document requirements, interview feedback...") },
                            modifier = Modifier.fillMaxWidth().testTag("detail_edit_landlord_notes"),
                            maxLines = 4,
                            textStyle = MaterialTheme.typography.bodyMedium
                        )
                    }

                    // Pros & Cons Side-by-Side
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.ThumbUp,
                                    contentDescription = null,
                                    tint = Color(0xFF4CAF50),
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    "Pros List",
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF4CAF50)
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            OutlinedTextField(
                                value = editPros,
                                onValueChange = { editPros = it },
                                placeholder = { Text("Pros...") },
                                modifier = Modifier.fillMaxWidth().testTag("detail_edit_pros"),
                                maxLines = 4,
                                textStyle = MaterialTheme.typography.bodyMedium
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.ThumbDown,
                                    contentDescription = null,
                                    tint = Color(0xFFF44336),
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    "Cons List",
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFF44336)
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            OutlinedTextField(
                                value = editCons,
                                onValueChange = { editCons = it },
                                placeholder = { Text("Cons...") },
                                modifier = Modifier.fillMaxWidth().testTag("detail_edit_cons"),
                                maxLines = 4,
                                textStyle = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
        }

        // Landlord Contact card
        item {
            Card(
                modifier = Modifier.fillMaxWidth().testTag("landlord_contact_card"),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                "Contact Details",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        
                        val contactChanged = editLandlordName != listing.landlordName ||
                                editLandlordPhone != listing.landlordPhone ||
                                editLandlordEmail != listing.landlordEmail
                                
                        if (contactChanged) {
                            Button(
                                onClick = {
                                    if (editLandlordName.isBlank()) {
                                        Toast.makeText(context, "Landlord / Agent name cannot be empty", Toast.LENGTH_SHORT).show()
                                    } else {
                                        viewModel.updateListing(
                                            listing.copy(
                                                landlordName = editLandlordName,
                                                landlordPhone = editLandlordPhone,
                                                landlordEmail = editLandlordEmail
                                            )
                                        )
                                        Toast.makeText(context, "Saved contact updates successfully!", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Default.Save, contentDescription = "Save Contact", modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Save Contact", fontSize = 12.sp)
                            }
                        }
                    }

                    Divider()

                    // Name Input
                    Column {
                        Text(
                            "Landlord / Agent Name",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        OutlinedTextField(
                            value = editLandlordName,
                            onValueChange = { editLandlordName = it },
                            placeholder = { Text("E.g. John Doe") },
                            modifier = Modifier.fillMaxWidth().testTag("detail_edit_landlord_name"),
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium
                        )
                    }

                    // Phone and Email Inputs Side-by-Side
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Phone,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    "Phone",
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.weight(1f))
                                if (listing.landlordPhone.isNotEmpty()) {
                                    IconButton(
                                        onClick = {
                                            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${listing.landlordPhone}"))
                                            context.startActivity(intent)
                                        },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Phone,
                                            contentDescription = "Call",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            OutlinedTextField(
                                value = editLandlordPhone,
                                onValueChange = { editLandlordPhone = it },
                                placeholder = { Text("E.g. 555-0199") },
                                modifier = Modifier.fillMaxWidth().testTag("detail_edit_landlord_phone"),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                textStyle = MaterialTheme.typography.bodyMedium
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Email,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    "Email",
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.weight(1f))
                                if (listing.landlordEmail.isNotEmpty()) {
                                    IconButton(
                                        onClick = {
                                            val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${listing.landlordEmail}"))
                                            context.startActivity(intent)
                                        },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Email,
                                            contentDescription = "Email",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            OutlinedTextField(
                                value = editLandlordEmail,
                                onValueChange = { editLandlordEmail = it },
                                placeholder = { Text("E.g. agent@example.com") },
                                modifier = Modifier.fillMaxWidth().testTag("detail_edit_landlord_email"),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                textStyle = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
        }

        // AI DRAFTING ASSISTANT STATION
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.2f)),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = "AI Assistant", tint = Color(0xFFFF9800))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("AI Drafting Station", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text("Generate custom inquiries or landlord replies prefilled with your voucher details.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Button(
                            onClick = {
                                isGeneratingInquiry = true
                                viewModel.generateInquiry(listing) { draft ->
                                    generatedInquiry = draft
                                    showDraftDialogText = draft
                                    isGeneratingInquiry = false
                                }
                            },
                            enabled = !isGeneratingInquiry,
                            modifier = Modifier.weight(1f).testTag("generate_inquiry_button")
                        ) {
                            if (isGeneratingInquiry) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Text("Inquiry Draft", fontSize = 11.sp)
                            }
                        }

                        Button(
                            onClick = {
                                if (inputLandlordLastMessage.isEmpty()) {
                                    Toast.makeText(context, "Please enter landlord last message first", Toast.LENGTH_SHORT).show()
                                    return@Button
                                }
                                isGeneratingReply = true
                                viewModel.generateReplySuggestion(listing, inputLandlordLastMessage) { draft ->
                                    generatedReply = draft
                                    showDraftDialogText = draft
                                    isGeneratingReply = false
                                }
                            },
                            enabled = !isGeneratingReply,
                            modifier = Modifier.weight(1f).testTag("generate_reply_button")
                        ) {
                            if (isGeneratingReply) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Text("Reply Draft", fontSize = 11.sp)
                            }
                        }

                        Button(
                            onClick = {
                                isGeneratingFollowUp = true
                                viewModel.generateFollowUp(listing) { draft ->
                                    showDraftDialogText = draft
                                    isGeneratingFollowUp = false
                                }
                            },
                            enabled = !isGeneratingFollowUp,
                            modifier = Modifier.weight(1f).testTag("generate_followup_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                        ) {
                            if (isGeneratingFollowUp) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Text("Follow-up Draft", fontSize = 11.sp)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = inputLandlordLastMessage,
                        onValueChange = { inputLandlordLastMessage = it },
                        placeholder = { Text("Paste landlord's message here to draft a reply...") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth().testTag("landlord_message_paste")
                    )
                }
            }
        }

        // CONVERSATION HISTORIES LOGS
        item {
            Text("Conversation Communication Log", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }

        if (messageList.isEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Box(modifier = Modifier.padding(16.dp), contentAlignment = Alignment.Center) {
                        Text("No messages logged yet. Log inquiries, scheduled tours, and emails to track communication!", style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
                    }
                }
            }
        } else {
            items(messageList) { msg ->
                val bubbleBg = if (msg.sender == "Tenant") MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer
                val alignment = if (msg.sender == "Tenant") Alignment.End else Alignment.Start
                val label = if (msg.sender == "Tenant") "You" else listing.landlordName

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = alignment
                ) {
                    Text(text = label, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 4.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(bubbleBg)
                            .padding(10.dp)
                            .widthIn(max = 280.dp)
                    ) {
                        Text(msg.messageText, style = MaterialTheme.typography.bodyMedium)
                    }
                    Text(
                        text = formatTimestamp(msg.timestamp),
                        fontSize = 9.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }
            }
        }

        // Input to Log Message
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("Add Communication Event", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = !isLoggedSenderLandlord, onClick = { isLoggedSenderLandlord = false })
                            Text("Sent by You", style = MaterialTheme.typography.bodySmall)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = isLoggedSenderLandlord, onClick = { isLoggedSenderLandlord = true })
                            Text("Sent by Landlord", style = MaterialTheme.typography.bodySmall)
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = logMsgInput,
                            onValueChange = { logMsgInput = it },
                            placeholder = { Text("Log sent inquiry, landlord answer, etc...") },
                            modifier = Modifier.weight(1f).testTag("log_message_input")
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        IconButton(
                            onClick = {
                                if (logMsgInput.trim().isNotEmpty()) {
                                    viewModel.addMessage(
                                        listingId = listing.id,
                                        sender = if (isLoggedSenderLandlord) "Landlord" else "Tenant",
                                        text = logMsgInput
                                    )
                                    logMsgInput = ""
                                }
                            },
                            modifier = Modifier.testTag("log_message_send")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Log Event")
                        }
                    }
                }
            }
        }

        // Danger Zone
        item {
            Spacer(modifier = Modifier.height(16.dp))
            OutlinedButton(
                onClick = {
                    viewModel.deleteListing(listing.id)
                    onBack()
                },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth().testTag("delete_listing_button")
            ) {
                Icon(Icons.Default.Delete, contentDescription = "Delete")
                Spacer(modifier = Modifier.width(8.dp))
                Text("Delete Listing")
            }
        }
    }

    // AI generated draft display dialog
    if (showDraftDialogText != null) {
        Dialog(onDismissRequest = { showDraftDialogText = null }) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "✨ Generated AI Draft",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    OutlinedTextField(
                        value = showDraftDialogText!!,
                        onValueChange = { showDraftDialogText = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(280.dp)
                            .testTag("generated_draft_text"),
                        textStyle = MaterialTheme.typography.bodyMedium
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                val clip = ClipData.newPlainText("Apartment Draft", showDraftDialogText)
                                clipboard.setPrimaryClip(clip)
                                Toast.makeText(context, "Copied draft to clipboard!", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.weight(1f).testTag("copy_draft_button")
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy")
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Copy", fontSize = 11.sp)
                        }

                        Button(
                            onClick = {
                                // Automatically save as inquiry
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                val clip = ClipData.newPlainText("Apartment Draft", showDraftDialogText)
                                clipboard.setPrimaryClip(clip)
                                
                                // Update status to Inquired
                                viewModel.updateListing(listing.copy(status = "Inquired"))
                                
                                // Add log message automatically
                                viewModel.addMessage(
                                    listingId = listing.id,
                                    sender = "Tenant",
                                    text = "Inquiry Sent: \n${showDraftDialogText?.take(150)}..."
                                )
                                
                                Toast.makeText(context, "Inquiry Sent! Status updated to 'Inquired'", Toast.LENGTH_SHORT).show()
                                showDraftDialogText = null
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = com.example.ui.theme.Indigo600),
                            modifier = Modifier.weight(1.5f).testTag("log_inquiry_button")
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = "Inquire")
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Log Inquiry", fontSize = 11.sp)
                        }

                        Button(
                            onClick = { showDraftDialogText = null },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Done", fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}

// ==========================================
// SCREEN: ADD LISTING FORM
// ==========================================
@Composable
fun AddListingScreen(viewModel: ApartmentHuntViewModel, onBack: () -> Unit) {
    var address by remember { mutableStateOf("") }
    var rent by remember { mutableStateOf("") }
    var beds by remember { mutableStateOf("1") }
    var baths by remember { mutableStateOf("1") }
    var neighborhood by remember { mutableStateOf("") }
    var landlordName by remember { mutableStateOf("") }
    var landlordPhone by remember { mutableStateOf("") }
    var landlordEmail by remember { mutableStateOf("") }
    var voucherAccepted by remember { mutableStateOf(0) } // 0 = Unknown, 1 = Yes, -1 = No
    var status by remember { mutableStateOf("Interested") }
    var notes by remember { mutableStateOf("") }
    var neighborhoodNotes by remember { mutableStateOf("") }
    var landlordInteractionNotes by remember { mutableStateOf("") }
    var pros by remember { mutableStateOf("") }
    var cons by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onBack() }
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                Spacer(modifier = Modifier.width(8.dp))
                Text("Cancel", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        }

        item {
            Text(
                text = "Track New Apartment Unit",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }

        item {
            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                label = { Text("Apartment Address *") },
                modifier = Modifier.fillMaxWidth().testTag("add_listing_address")
            )
        }

        item {
            OutlinedTextField(
                value = rent,
                onValueChange = { rent = it },
                label = { Text("Monthly Rent ($) *") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth().testTag("add_listing_rent")
            )
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = beds,
                    onValueChange = { beds = it },
                    label = { Text("Bedrooms") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f).testTag("add_listing_beds")
                )
                OutlinedTextField(
                    value = baths,
                    onValueChange = { baths = it },
                    label = { Text("Bathrooms") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f).testTag("add_listing_baths")
                )
            }
        }

        item {
            OutlinedTextField(
                value = neighborhood,
                onValueChange = { neighborhood = it },
                label = { Text("Neighborhood") },
                modifier = Modifier.fillMaxWidth().testTag("add_listing_neighborhood")
            )
        }

        item {
            OutlinedTextField(
                value = landlordName,
                onValueChange = { landlordName = it },
                label = { Text("Landlord / Agent Name *") },
                modifier = Modifier.fillMaxWidth().testTag("add_listing_landlord")
            )
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = landlordPhone,
                    onValueChange = { landlordPhone = it },
                    label = { Text("Phone") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.weight(1f).testTag("add_listing_phone")
                )
                OutlinedTextField(
                    value = landlordEmail,
                    onValueChange = { landlordEmail = it },
                    label = { Text("Email") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.weight(1f).testTag("add_listing_email")
                )
            }
        }

        item {
            Text("Voucher Acceptance", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                listOf(
                    Triple(0, "Unknown", Color.Gray),
                    Triple(1, "Accepts", Color(0xFF4CAF50)),
                    Triple(-1, "Denied", Color(0xFFF44336))
                ).forEach { (valType, label, color) ->
                    val selected = voucherAccepted == valType
                    Button(
                        onClick = { voucherAccepted = valType },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (selected) color else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(label, fontSize = 12.sp)
                    }
                }
            }
        }

        item {
            Text("Hunt Status", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("Interested", "Inquired", "Scheduled", "Applied").forEach { s ->
                    val selected = status == s
                    val chipBg = if (selected) com.example.ui.theme.Indigo600 else MaterialTheme.colorScheme.surfaceVariant
                    val chipFg = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                    Button(
                        onClick = { status = s },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = chipBg,
                            contentColor = chipFg
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).testTag("status_button_$s"),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        Text(s, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("General Notes (Flyer highlights, view dates)") },
                modifier = Modifier.fillMaxWidth().height(100.dp).testTag("add_listing_notes")
            )
        }

        item {
            OutlinedTextField(
                value = neighborhoodNotes,
                onValueChange = { neighborhoodNotes = it },
                label = { Text("Neighborhood Notes (Vibe, safety, transport, schools)") },
                modifier = Modifier.fillMaxWidth().height(100.dp).testTag("add_listing_neighborhood_notes")
            )
        }

        item {
            OutlinedTextField(
                value = landlordInteractionNotes,
                onValueChange = { landlordInteractionNotes = it },
                label = { Text("Landlord Interaction Notes (Responsiveness, requirements)") },
                modifier = Modifier.fillMaxWidth().height(100.dp).testTag("add_listing_landlord_notes")
            )
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = pros,
                    onValueChange = { pros = it },
                    label = { Text("Pros (e.g. laundry, near train)") },
                    modifier = Modifier.weight(1f).height(100.dp).testTag("add_listing_pros")
                )
                OutlinedTextField(
                    value = cons,
                    onValueChange = { cons = it },
                    label = { Text("Cons (e.g. noisy, high fee)") },
                    modifier = Modifier.weight(1f).height(100.dp).testTag("add_listing_cons")
                )
            }
        }

        item {
            Button(
                onClick = {
                    if (address.isEmpty() || rent.isEmpty() || landlordName.isEmpty()) {
                        return@Button
                    }
                    viewModel.addListing(
                        Listing(
                            address = address,
                            rent = rent.toDoubleOrNull() ?: 0.0,
                            bedrooms = beds.toIntOrNull() ?: 1,
                            bathrooms = baths.toIntOrNull() ?: 1,
                            neighborhood = neighborhood,
                            landlordName = landlordName,
                            landlordPhone = landlordPhone,
                            landlordEmail = landlordEmail,
                            voucherAccepted = voucherAccepted,
                            status = status,
                            notes = notes,
                            neighborhoodNotes = neighborhoodNotes,
                            landlordInteractionNotes = landlordInteractionNotes,
                            pros = pros,
                            cons = cons
                        )
                    )
                    onBack()
                },
                modifier = Modifier.fillMaxWidth().testTag("add_listing_submit")
            ) {
                Text("Save and Track Unit")
            }
        }
    }
}

// ==========================================
// TAB 3: AI CHAT COMPANION
// ==========================================
@Composable
fun ChatTab(viewModel: ApartmentHuntViewModel) {
    val chatHistory by viewModel.chatHistoryState.collectAsStateWithLifecycle()
    val isChatLoading by viewModel.isChatLoading.collectAsStateWithLifecycle()
    val selectedMode by viewModel.selectedChatMode.collectAsStateWithLifecycle()

    var inputMessage by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    // Auto-scroll chat to bottom
    LaunchedEffect(chatHistory.size) {
        if (chatHistory.isNotEmpty()) {
            listState.animateScrollToItem(chatHistory.size - 1)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Voucher Assistant Chat",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Ask questions about housing vouchers and landlord rights",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            IconButton(onClick = { viewModel.clearChat() }, modifier = Modifier.testTag("clear_chat_button")) {
                Icon(Icons.Default.DeleteSweep, contentDescription = "Clear Chat")
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Mode Selector Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val modes = listOf(
                Triple(ApartmentHuntViewModel.ChatMode.FAST, "Fast Mode", "⚡"),
                Triple(ApartmentHuntViewModel.ChatMode.THINKING, "Thinking Mode", "🧠"),
                Triple(ApartmentHuntViewModel.ChatMode.SEARCH, "Search Grounded", "🔍")
            )
            
            modes.forEach { (mode, label, icon) ->
                val isSelected = selectedMode == mode
                val bg = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                val contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                val borderStroke = if (isSelected) null else androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                
                Surface(
                    onClick = { viewModel.setSelectedChatMode(mode) },
                    color = bg,
                    contentColor = contentColor,
                    shape = RoundedCornerShape(16.dp),
                    border = borderStroke,
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                        .testTag("chat_mode_${mode.name.lowercase()}")
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        ) {
                            Text(icon, fontSize = 12.sp)
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Chat Message List
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(chatHistory) { chat ->
                val isUser = chat.sender == "user"
                val alignment = if (isUser) Alignment.End else Alignment.Start
                val bg = if (isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer
                val textColor = if (isUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = alignment
                ) {
                    if (!isUser) {
                        val modeTag = when (chat.mode) {
                            "THINKING" -> "🧠 Thinking Mode"
                            "SEARCH" -> "🔍 Search Grounded"
                            else -> "⚡ Fast Response"
                        }
                        Text(
                            text = modeTag,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 4.dp, bottom = 2.dp),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(bg)
                            .padding(12.dp)
                            .widthIn(max = 280.dp)
                    ) {
                        Text(chat.message, style = MaterialTheme.typography.bodyMedium, color = textColor)
                    }
                }
            }

            if (isChatLoading) {
                item {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        val loadingText = when (selectedMode) {
                            ApartmentHuntViewModel.ChatMode.THINKING -> "Companion is reasoning deeply..."
                            ApartmentHuntViewModel.ChatMode.SEARCH -> "Companion is searching Google..."
                            else -> "Companion is typing..."
                        }
                        Text(loadingText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Quick prompts suggestions
        val suggestions = listOf(
            "How do I explain my voucher to a landlord?",
            "What are my housing protection rights?",
            "Voucher inspection checklist"
        )
        LazyColumn(
            modifier = Modifier.fillMaxWidth().height(48.dp),
            horizontalAlignment = Alignment.Start
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    suggestions.forEach { prompt ->
                        SuggestionChip(
                            onClick = { viewModel.sendChatMessage(prompt) },
                            label = { Text(prompt, fontSize = 11.sp) }
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Input row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = inputMessage,
                onValueChange = { inputMessage = it },
                placeholder = { Text("Ask your companion...") },
                modifier = Modifier.weight(1f).testTag("chat_input_text"),
                shape = RoundedCornerShape(24.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            IconButton(
                onClick = {
                    if (inputMessage.trim().isNotEmpty()) {
                        viewModel.sendChatMessage(inputMessage)
                        inputMessage = ""
                    }
                },
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.primary, CircleShape)
                    .size(48.dp)
                    .testTag("chat_send_button")
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Send",
                    tint = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
    }
}

// ==========================================
// TAB 4: FLYER SCANNER
// ==========================================
@Composable
fun ScannerTab(viewModel: ApartmentHuntViewModel, onListingAdded: () -> Unit) {
    val context = LocalContext.current
    val isAnalyzing by viewModel.isAnalyzingImage.collectAsStateWithLifecycle()
    val resultText by viewModel.imageAnalysisResult.collectAsStateWithLifecycle()
    val extractedDraft by viewModel.extractedListingDraft.collectAsStateWithLifecycle()

    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }
    var selectedBitmap by remember { mutableStateOf<Bitmap?>(null) }

    val pickMedia = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedImageUri = uri
            val bitmap = uriToBitmap(context, uri)
            if (bitmap != null) {
                selectedBitmap = bitmap
                viewModel.analyzeImage(bitmap)
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Icon(
                    imageVector = Icons.Default.DocumentScanner,
                    contentDescription = "Scan Logo",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(54.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "AI Apartment Flyer Scanner",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Pick a screenshot, flyer image, or landlord letter to let Gemini extract details instantly into your listing files.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }

        item {
            Button(
                onClick = {
                    pickMedia.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                modifier = Modifier.fillMaxWidth().testTag("select_flyer_button")
            ) {
                Icon(Icons.Default.CloudUpload, contentDescription = "Upload")
                Spacer(modifier = Modifier.width(8.dp))
                Text("Select Flyer Image / Letter")
            }
        }

        if (selectedBitmap != null) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Image(
                        bitmap = selectedBitmap!!.asImageBitmap(),
                        contentDescription = "Selected Doc",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        if (isAnalyzing) {
            item {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(16.dp)) {
                    CircularProgressIndicator()
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Gemini is reading document...", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        if (resultText != null) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Gemini Scanner Review", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                            IconButton(onClick = { viewModel.clearImageAnalysis() }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear")
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(resultText!!, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        if (extractedDraft != null) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(16.dp)),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.2f))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = "Extracted", tint = Color(0xFFFF9800))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("✨ Detected Apartment Listing", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth()) {
                                Text("Address: ", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                                Text(extractedDraft!!.address, style = MaterialTheme.typography.bodySmall)
                            }
                            Row(modifier = Modifier.fillMaxWidth()) {
                                Text("Rent: ", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                                Text("$${extractedDraft!!.rent}/mo", style = MaterialTheme.typography.bodySmall)
                            }
                            Row(modifier = Modifier.fillMaxWidth()) {
                                Text("Layout: ", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                                Text("${extractedDraft!!.bedrooms} BR / ${extractedDraft!!.bathrooms} BA", style = MaterialTheme.typography.bodySmall)
                            }
                            Row(modifier = Modifier.fillMaxWidth()) {
                                Text("Landlord Name: ", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                                Text(extractedDraft!!.landlordName, style = MaterialTheme.typography.bodySmall)
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Button(
                            onClick = {
                                viewModel.addListing(extractedDraft!!) {
                                    Toast.makeText(context, "Extracted Listing saved successfully!", Toast.LENGTH_SHORT).show()
                                    viewModel.clearImageAnalysis()
                                    selectedBitmap = null
                                    onListingAdded()
                                }
                            },
                            modifier = Modifier.fillMaxWidth().testTag("save_extracted_listing")
                        ) {
                            Text("Prefill & Save Listing Draft")
                        }
                    }
                }
            }
        }
    }
}

// ==========================================
// MAP HELPERS & COMPOSABLES
// ==========================================

fun getListingCoordinates(listing: Listing): Pair<Double, Double> {
    val baseLat: Double
    val baseLng: Double
    
    val neighborhoodLower = listing.neighborhood.lowercase()
    val addressLower = listing.address.lowercase()
    
    when {
        neighborhoodLower.contains("downtown") || addressLower.contains("downtown") -> {
            baseLat = 40.7128
            baseLng = -74.0060
        }
        neighborhoodLower.contains("brooklyn") || addressLower.contains("brooklyn") -> {
            baseLat = 40.6782
            baseLng = -73.9442
        }
        neighborhoodLower.contains("manhattan") || addressLower.contains("manhattan") -> {
            baseLat = 40.7589
            baseLng = -73.9851
        }
        neighborhoodLower.contains("queens") || addressLower.contains("queens") -> {
            baseLat = 40.7282
            baseLng = -73.7949
        }
        neighborhoodLower.contains("bronx") || addressLower.contains("bronx") -> {
            baseLat = 40.8448
            baseLng = -73.8648
        }
        neighborhoodLower.contains("harlem") || addressLower.contains("harlem") -> {
            baseLat = 40.8116
            baseLng = -73.9465
        }
        neighborhoodLower.contains("chelsea") || addressLower.contains("chelsea") -> {
            baseLat = 40.7465
            baseLng = -74.0014
        }
        neighborhoodLower.contains("astoria") || addressLower.contains("astoria") -> {
            baseLat = 40.7644
            baseLng = -73.9235
        }
        neighborhoodLower.contains("williamsburg") || addressLower.contains("williamsburg") -> {
            baseLat = 40.7081
            baseLng = -73.9571
        }
        neighborhoodLower.contains("bushwick") || addressLower.contains("bushwick") -> {
            baseLat = 40.6944
            baseLng = -73.9213
        }
        neighborhoodLower.contains("flushing") || addressLower.contains("flushing") -> {
            baseLat = 40.7673
            baseLng = -73.8331
        }
        neighborhoodLower.contains("greenpoint") || addressLower.contains("greenpoint") -> {
            baseLat = 40.7305
            baseLng = -73.9515
        }
        else -> {
            baseLat = 40.7200
            baseLng = -73.9600
        }
    }
    
    val index = listing.id
    val latOffset = ((index * 17) % 100 - 50) / 1500.0
    val lngOffset = ((index * 23) % 100 - 50) / 1500.0
    
    return Pair(baseLat + latOffset, baseLng + lngOffset)
}

fun generateLeafletHtml(listings: List<Listing>): String {
    val markersJs = StringBuilder()
    var centerLat = 40.7128
    var centerLng = -74.0060
    
    if (listings.isNotEmpty()) {
        var totalLat = 0.0
        var totalLng = 0.0
        listings.forEach { listing ->
            val (lat, lng) = getListingCoordinates(listing)
            totalLat += lat
            totalLng += lng
            
            val escapedAddress = listing.address.replace("'", "\\'")
            val escapedNeighborhood = listing.neighborhood.replace("'", "\\'")
            val escapedLandlord = listing.landlordName.replace("'", "\\'")
            
            val markerColor = when (listing.voucherAccepted) {
                1 -> "#10B981"
                -1 -> "#EF4444"
                else -> "#6366F1"
            }
            
            markersJs.append("""
                var marker = L.circleMarker([$lat, $lng], {
                    radius: 12,
                    fillColor: '$markerColor',
                    color: '#fff',
                    weight: 2,
                    opacity: 1,
                    fillOpacity: 0.9
                }).addTo(map);
                
                marker.bindPopup(`
                    <div style="font-family: sans-serif; padding: 4px;">
                        <h4 style="margin: 0 0 4px; color: #1e293b; font-size: 14px;">${escapedAddress}</h4>
                        <p style="margin: 0 0 4px; color: #475569; font-size: 12px;">
                            <b>Rent:</b> $${listing.rent}/mo<br/>
                            <b>Neighborhood:</b> ${escapedNeighborhood}<br/>
                            <b>Landlord:</b> ${escapedLandlord}<br/>
                            <b>Status:</b> <span style="background: ${markerColor}22; color: ${markerColor}; padding: 2px 6px; border-radius: 4px; font-weight: bold;">${listing.status}</span>
                        </p>
                        <button onclick="AndroidMapInterface.onMarkerClicked(${listing.id})" style="background: #4f46e5; color: white; border: none; padding: 6px 12px; border-radius: 6px; cursor: pointer; font-size: 11px; width: 100%; font-weight: bold; margin-top: 6px;">View Details</button>
                    </div>
                `);
            """.trimIndent())
        }
        
        centerLat = totalLat / listings.size
        centerLng = totalLng / listings.size
    }

    return """
        <!DOCTYPE html>
        <html>
        <head>
            <meta name="viewport" content="initial-scale=1.0, user-scalable=no, width=device-width" />
            <link rel="stylesheet" href="https://unpkg.com/leaflet@1.9.4/dist/leaflet.css" />
            <script src="https://unpkg.com/leaflet@1.9.4/dist/leaflet.js"></script>
            <style>
                html, body, #map { height: 100%; margin: 0; padding: 0; background-color: #f8fafc; }
                .leaflet-popup-content-wrapper { border-radius: 12px; padding: 4px; box-shadow: 0 4px 12px rgba(0,0,0,0.1); }
                .leaflet-popup-close-button { font-size: 16px !important; color: #94a3b8 !important; }
            </style>
        </head>
        <body>
            <div id="map"></div>
            <script>
                var map = L.map('map', { zoomControl: false }).setView([$centerLat, $centerLng], 12);
                L.control.zoom({ position: 'bottomright' }).addTo(map);
                
                L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
                    maxZoom: 19,
                    attribution: '© OSM'
                }).addTo(map);
                
                $markersJs
            </script>
        </body>
        </html>
    """.trimIndent()
}

@Composable
fun LeafletMapView(
    listings: List<Listing>,
    onListingClick: (Listing) -> Unit,
    modifier: Modifier = Modifier
) {
    val htmlContent = remember(listings) {
        generateLeafletHtml(listings)
    }

    AndroidView(
        factory = { context ->
            WebView(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                webViewClient = WebViewClient()
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                
                addJavascriptInterface(object {
                    @android.webkit.JavascriptInterface
                    fun onMarkerClicked(listingId: Int) {
                        post {
                            listings.find { it.id == listingId }?.let {
                                onListingClick(it)
                            }
                        }
                    }
                }, "AndroidMapInterface")
            }
        },
        update = { webView ->
            webView.loadDataWithBaseURL("https://openstreetmap.org", htmlContent, "text/html", "UTF-8", null)
        },
        modifier = modifier
    )
}

@Composable
fun MapTab(
    viewModel: ApartmentHuntViewModel,
    onListingClick: (Listing) -> Unit
) {
    val listings by viewModel.listingsState.collectAsStateWithLifecycle()
    var showInquiredOnly by remember { mutableStateOf(true) }
    
    val mapListings = remember(listings, showInquiredOnly) {
        if (showInquiredOnly) {
            listings.filter { it.status.equals("Inquired", ignoreCase = true) }
        } else {
            listings
        }
    }
    
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Apartment Search Map",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = com.example.ui.theme.Indigo600
                )
                Text(
                    text = "Visual track of your apartment hunt",
                    style = MaterialTheme.typography.bodySmall,
                    color = com.example.ui.theme.Slate600
                )
            }
            
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Inquired Only",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = if (showInquiredOnly) com.example.ui.theme.Indigo600 else com.example.ui.theme.Slate600
                )
                Switch(
                    checked = showInquiredOnly,
                    onCheckedChange = { showInquiredOnly = it },
                    modifier = Modifier.testTag("map_toggle_inquired")
                )
            }
        }
        
        Spacer(modifier = Modifier.height(4.dp))
        
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = com.example.ui.theme.Slate100)
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Default.PinDrop,
                    contentDescription = "Map Pins",
                    tint = com.example.ui.theme.Indigo600,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (mapListings.isEmpty()) {
                        if (showInquiredOnly) "No apartments found with 'Inquired' status. Track an apartment and draft an inquiry first!" 
                        else "No tracked apartments yet. Add some to view them on the map!"
                    } else {
                        "Showing ${mapListings.size} apartment pins on the map. Click a pin to view details."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = com.example.ui.theme.Slate600,
                    fontWeight = FontWeight.Medium
                )
            }
        }
        
        Spacer(modifier = Modifier.height(12.dp))
        
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .border(1.dp, com.example.ui.theme.Slate400, RoundedCornerShape(24.dp)),
            shape = RoundedCornerShape(24.dp)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (mapListings.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(com.example.ui.theme.OffWhiteBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Map,
                                contentDescription = "Empty Map",
                                modifier = Modifier.size(64.dp),
                                tint = com.example.ui.theme.Slate400
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Empty Map View",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = com.example.ui.theme.Slate600
                            )
                            Text(
                                text = "Track a unit and update its status to 'Inquired' to see it on this map.",
                                style = MaterialTheme.typography.bodySmall,
                                color = com.example.ui.theme.Slate600,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    LeafletMapView(
                        listings = mapListings,
                        onListingClick = onListingClick,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}

// ==========================================
// SECURE VAULT TAB
// ==========================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VaultTab(viewModel: ApartmentHuntViewModel) {
    val context = LocalContext.current
    val goalUnit by viewModel.goalUnitState.collectAsStateWithLifecycle()
    val documents by viewModel.secureDocumentsState.collectAsStateWithLifecycle()

    var isUnlockedInSession by remember { mutableStateOf(false) }
    var selectedCategoryFilter by remember { mutableStateOf("All") }

    // Dialog state for adding document details after picking a file
    var showAddDocumentDialog by remember { mutableStateOf(false) }
    var selectedUriToSave by remember { mutableStateOf<Uri?>(null) }
    var detectedFileName by remember { mutableStateOf("") }
    var detectedFileSize by remember { mutableStateOf("") }
    var detectedExtension by remember { mutableStateOf("") }
    
    var docTitleInput by remember { mutableStateOf("") }
    var docCategoryInput by remember { mutableStateOf("Housing Voucher") }
    var docNotesInput by remember { mutableStateOf("") }

    // Dialog state for viewing a document
    var selectedDocumentForView by remember { mutableStateOf<com.example.data.SecureDocument?>(null) }

    // Dialog state for PIN settings (Enabling / Disabling PIN)
    var showPinSetupDialog by remember { mutableStateOf(false) }
    var pinSetupInput by remember { mutableStateOf("") }
    var pinSetupConfirmInput by remember { mutableStateOf("") }
    var pinSetupError by remember { mutableStateOf("") }

    var showPinDisableDialog by remember { mutableStateOf(false) }
    var pinDisableInput by remember { mutableStateOf("") }
    var pinDisableError by remember { mutableStateOf("") }

    // File Picker Contract Launcher
    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            val (originalName, sizeInBytes) = getUriMetadata(context, uri)
            val extension = originalName.substringAfterLast('.', "dat").lowercase()
            
            selectedUriToSave = uri
            detectedFileName = originalName
            detectedFileSize = formatFileSize(sizeInBytes)
            detectedExtension = extension
            
            // Prefill title with original name without extension
            docTitleInput = originalName.substringBeforeLast('.')
            showAddDocumentDialog = true
        }
    }

    // Filter documents
    val filteredDocuments = remember(documents, selectedCategoryFilter) {
        if (selectedCategoryFilter == "All") {
            documents
        } else {
            documents.filter { it.category == selectedCategoryFilter }
        }
    }

    // Check if lock screen is needed
    if (goalUnit.pinEnabled && !isUnlockedInSession) {
        PinEntryScreen(
            correctPin = goalUnit.securePin,
            onUnlocked = { isUnlockedInSession = true }
        )
    } else {
        Scaffold(
            floatingActionButton = {
                ExtendedFloatingActionButton(
                    onClick = { documentPickerLauncher.launch("*/*") },
                    icon = { Icon(Icons.Default.Add, contentDescription = "Upload Document") },
                    text = { Text("Upload Doc") },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("upload_document_fab")
                )
            }
        ) { paddingValues ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Header block
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Security,
                                contentDescription = "Vault Icon",
                                tint = com.example.ui.theme.Indigo600,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Secure Digital Vault",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = com.example.ui.theme.Slate900
                            )
                        }
                        Text(
                            text = "Private local storage for housing documents",
                            style = MaterialTheme.typography.bodySmall,
                            color = com.example.ui.theme.Slate600
                        )
                    }

                    // Lock Session Button (only if PIN is enabled)
                    if (goalUnit.pinEnabled) {
                        IconButton(
                            onClick = { isUnlockedInSession = false },
                            modifier = Modifier.testTag("lock_vault_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "Lock Session",
                                tint = com.example.ui.theme.Indigo600
                            )
                        }
                    }
                }

                // Security Passcode Settings Banner
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (goalUnit.pinEnabled) com.example.ui.theme.Emerald50.copy(alpha = 0.5f)
                                         else com.example.ui.theme.Amber50.copy(alpha = 0.5f)
                    ),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        if (goalUnit.pinEnabled) Color(0xFFD1FAE5)
                        else Color(0xFFFEF3C7)
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (goalUnit.pinEnabled) Icons.Default.CheckCircle else Icons.Default.Info,
                                contentDescription = "Security Status",
                                tint = if (goalUnit.pinEnabled) com.example.ui.theme.Emerald600 else com.example.ui.theme.Amber600,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = if (goalUnit.pinEnabled) "Vault Security Active" else "Vault Unsecured",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (goalUnit.pinEnabled) Color(0xFF064E3B) else Color(0xFF78350F)
                                )
                                Text(
                                    text = if (goalUnit.pinEnabled) "Lock screen PIN protection is enabled." else "Set up a PIN code to protect sensitive voucher files.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (goalUnit.pinEnabled) Color(0xFF047857) else Color(0xFFB45309)
                                )
                            }
                        }
                        Button(
                            onClick = {
                                if (goalUnit.pinEnabled) {
                                    showPinDisableDialog = true
                                } else {
                                    showPinSetupDialog = true
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (goalUnit.pinEnabled) com.example.ui.theme.Emerald600 else com.example.ui.theme.Amber600,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = if (goalUnit.pinEnabled) "Disable PIN" else "Set up PIN",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Category Tabs Selector
                val categories = listOf("All", "Housing Voucher", "ID Card", "Proof of Income", "Other")
                Row(
                    modifier = Modifier.fillMaxWidth().height(40.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().height(40.dp),
                        horizontalAlignment = Alignment.Start
                    ) {
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                categories.forEach { category ->
                                    val displayName = when (category) {
                                        "Housing Voucher" -> "Vouchers"
                                        "ID Card" -> "IDs"
                                        "Proof of Income" -> "Income"
                                        else -> category
                                    }
                                    FilterChip(
                                        selected = selectedCategoryFilter == category,
                                        onClick = { selectedCategoryFilter = category },
                                        label = { Text(displayName, fontSize = 12.sp) }
                                    )
                                }
                            }
                        }
                    }
                }

                // Document List
                if (filteredDocuments.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Description,
                                contentDescription = "Empty Documents",
                                modifier = Modifier.size(64.dp),
                                tint = Color(0xFFCBD5E1)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "No documents found",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = com.example.ui.theme.Slate600
                            )
                            Text(
                                text = "Upload digital copies of your Section 8 vouchers, IDs, or paystubs for instant, safe offline access.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF64748B),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filteredDocuments) { doc ->
                            DocumentCard(
                                doc = doc,
                                onClick = { selectedDocumentForView = doc },
                                onDelete = {
                                    // Delete local file
                                    try {
                                        val file = java.io.File(doc.localUri)
                                        if (file.exists()) {
                                            file.delete()
                                        }
                                    } catch (e: Exception) {
                                        e.printStackTrace()
                                    }
                                    viewModel.deleteSecureDocument(doc.id)
                                    Toast.makeText(context, "Document deleted securely", Toast.LENGTH_SHORT).show()
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    // Dialog: Add Document Info
    if (showAddDocumentDialog) {
        Dialog(onDismissRequest = { showAddDocumentDialog = false }) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Save Document Securely",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = com.example.ui.theme.Indigo600
                    )

                    Text(
                        text = "Selected file: $detectedFileName ($detectedFileSize)",
                        style = MaterialTheme.typography.bodySmall,
                        color = com.example.ui.theme.Slate600
                    )

                    OutlinedTextField(
                        value = docTitleInput,
                        onValueChange = { docTitleInput = it },
                        label = { Text("Document Title") },
                        modifier = Modifier.fillMaxWidth().testTag("doc_title_input"),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true
                    )

                    Text(
                        text = "Document Category",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = com.example.ui.theme.Slate800
                    )

                    // Simple segmented chip categories selector
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val inputCats = listOf("Housing Voucher", "ID Card", "Proof of Income", "Other")
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            item {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    inputCats.forEach { cat ->
                                        val displayCat = when (cat) {
                                            "Housing Voucher" -> "Voucher"
                                            "ID Card" -> "ID"
                                            "Proof of Income" -> "Income"
                                            else -> cat
                                        }
                                        FilterChip(
                                            selected = docCategoryInput == cat,
                                            onClick = { docCategoryInput = cat },
                                            label = { Text(displayCat, fontSize = 11.sp) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = docNotesInput,
                        onValueChange = { docNotesInput = it },
                        label = { Text("Private Notes (Optional)") },
                        modifier = Modifier.fillMaxWidth().height(100.dp).testTag("doc_notes_input"),
                        shape = RoundedCornerShape(12.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { showAddDocumentDialog = false },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Cancel")
                        }
                        Button(
                            onClick = {
                                if (docTitleInput.trim().isEmpty()) {
                                    Toast.makeText(context, "Please enter a document title", Toast.LENGTH_SHORT).show()
                                    return@Button
                                }
                                selectedUriToSave?.let { uri ->
                                    val uniqueFileName = "doc_${System.currentTimeMillis()}.${detectedExtension}"
                                    val savedPath = copyUriToInternalStorage(context, uri, uniqueFileName)
                                    if (savedPath != null) {
                                        viewModel.insertSecureDocument(
                                            title = docTitleInput.trim(),
                                            category = docCategoryInput,
                                            localUri = savedPath,
                                            fileExtension = detectedExtension,
                                            fileSizeFormatted = detectedFileSize,
                                            notes = docNotesInput.trim()
                                        )
                                        Toast.makeText(context, "Saved securely to Vault!", Toast.LENGTH_SHORT).show()
                                        showAddDocumentDialog = false
                                        // Reset inputs
                                        docTitleInput = ""
                                        docNotesInput = ""
                                        selectedUriToSave = null
                                    } else {
                                        Toast.makeText(context, "Failed to copy secure document", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = com.example.ui.theme.Indigo600),
                            modifier = Modifier.weight(1.5f).testTag("save_secure_doc_button")
                        ) {
                            Text("Save Securely")
                        }
                    }
                }
            }
        }
    }

    // Dialog: View Document Details
    if (selectedDocumentForView != null) {
        val doc = selectedDocumentForView!!
        Dialog(onDismissRequest = { selectedDocumentForView = null }) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = doc.category,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = com.example.ui.theme.Indigo600
                        )
                        IconButton(onClick = { selectedDocumentForView = null }) {
                            Icon(Icons.Default.Close, contentDescription = "Close")
                        }
                    }

                    Text(
                        text = doc.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = com.example.ui.theme.Slate900
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AssistChip(
                            onClick = {},
                            label = { Text(doc.fileSizeFormatted) },
                            leadingIcon = { Icon(Icons.Default.Info, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        )
                        AssistChip(
                            onClick = {},
                            label = { Text(doc.fileExtension.uppercase()) }
                        )
                    }

                    // A super cool graphic preview or placeholder of a secured document
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(com.example.ui.theme.Slate100)
                            .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = when (doc.category) {
                                    "Housing Voucher" -> Icons.Default.VerifiedUser
                                    "ID Card" -> Icons.Default.Portrait
                                    "Proof of Income" -> Icons.Default.AttachMoney
                                    else -> Icons.Default.Description
                                },
                                contentDescription = null,
                                tint = com.example.ui.theme.Indigo600,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "🔐 Encrypted Secure Preview",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = com.example.ui.theme.Slate600
                            )
                            Text(
                                text = "Stored safely in private sandbox",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF64748B)
                            )
                        }
                    }

                    if (doc.notes.isNotEmpty()) {
                        Text(
                            text = "Private Notes",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = com.example.ui.theme.Slate900
                        )
                        Text(
                            text = doc.notes,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFF334155)
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                val clip = ClipData.newPlainText("Secure Document Note", "${doc.title} - ${doc.notes}")
                                clipboard.setPrimaryClip(clip)
                                Toast.makeText(context, "Copied document info to clipboard!", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = com.example.ui.theme.Indigo600),
                            modifier = Modifier.weight(1.5f)
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Copy Info")
                        }
                        Button(
                            onClick = { selectedDocumentForView = null },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Close")
                        }
                    }
                }
            }
        }
    }

    // Dialog: Set Up PIN Lock
    if (showPinSetupDialog) {
        Dialog(onDismissRequest = { showPinSetupDialog = false }) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Set Up Vault PIN Lock",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = com.example.ui.theme.Indigo600
                    )

                    Text(
                        text = "Enter a 4-digit PIN to restrict unauthorized access to your private vouchers and housing documents.",
                        style = MaterialTheme.typography.bodySmall,
                        color = com.example.ui.theme.Slate600
                    )

                    OutlinedTextField(
                        value = pinSetupInput,
                        onValueChange = { 
                            if (it.length <= 4 && it.all { char -> char.isDigit() }) {
                                pinSetupInput = it
                            }
                        },
                        label = { Text("4-digit PIN") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth().testTag("setup_pin_input"),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true
                    )

                    OutlinedTextField(
                        value = pinSetupConfirmInput,
                        onValueChange = { 
                            if (it.length <= 4 && it.all { char -> char.isDigit() }) {
                                pinSetupConfirmInput = it
                            }
                        },
                        label = { Text("Confirm 4-digit PIN") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth().testTag("setup_pin_confirm_input"),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true
                    )

                    if (pinSetupError.isNotEmpty()) {
                        Text(
                            text = pinSetupError,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { 
                                showPinSetupDialog = false
                                pinSetupInput = ""
                                pinSetupConfirmInput = ""
                                pinSetupError = ""
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Cancel")
                        }
                        Button(
                            onClick = {
                                if (pinSetupInput.length != 4) {
                                    pinSetupError = "PIN must be exactly 4 digits."
                                    return@Button
                                }
                                if (pinSetupInput != pinSetupConfirmInput) {
                                    pinSetupError = "PIN codes do not match."
                                    return@Button
                                }
                                viewModel.updateSecurePin(pinSetupInput, true)
                                isUnlockedInSession = true
                                Toast.makeText(context, "Secure PIN enabled!", Toast.LENGTH_SHORT).show()
                                showPinSetupDialog = false
                                pinSetupInput = ""
                                pinSetupConfirmInput = ""
                                pinSetupError = ""
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = com.example.ui.theme.Indigo600),
                            modifier = Modifier.weight(1.5f).testTag("save_pin_button")
                        ) {
                            Text("Enable Lock")
                        }
                    }
                }
            }
        }
    }

    // Dialog: Disable PIN Lock
    if (showPinDisableDialog) {
        Dialog(onDismissRequest = { showPinDisableDialog = false }) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Disable PIN Protection",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.error
                    )

                    Text(
                        text = "Please enter your current 4-digit PIN to disable secure padlock protection.",
                        style = MaterialTheme.typography.bodySmall,
                        color = com.example.ui.theme.Slate600
                    )

                    OutlinedTextField(
                        value = pinDisableInput,
                        onValueChange = { 
                            if (it.length <= 4 && it.all { char -> char.isDigit() }) {
                                pinDisableInput = it
                            }
                        },
                        label = { Text("Current PIN") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth().testTag("disable_pin_input"),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true
                    )

                    if (pinDisableError.isNotEmpty()) {
                        Text(
                            text = pinDisableError,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { 
                                showPinDisableDialog = false
                                pinDisableInput = ""
                                pinDisableError = ""
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Cancel")
                        }
                        Button(
                            onClick = {
                                if (pinDisableInput != goalUnit.securePin) {
                                    pinDisableError = "Incorrect PIN code."
                                    return@Button
                                }
                                viewModel.updateSecurePin("", false)
                                isUnlockedInSession = false
                                Toast.makeText(context, "PIN protection disabled", Toast.LENGTH_SHORT).show()
                                showPinDisableDialog = false
                                pinDisableInput = ""
                                pinDisableError = ""
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.weight(1.5f).testTag("disable_pin_confirm_button")
                        ) {
                            Text("Disable")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DocumentCard(
    doc: com.example.data.SecureDocument,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .border(1.dp, com.example.ui.theme.Slate100, RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(com.example.ui.theme.Indigo100),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = when (doc.category) {
                            "Housing Voucher" -> Icons.Default.VerifiedUser
                            "ID Card" -> Icons.Default.Portrait
                            "Proof of Income" -> Icons.Default.AttachMoney
                            else -> Icons.Default.Description
                        },
                        contentDescription = null,
                        tint = com.example.ui.theme.Indigo600,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column {
                    Text(
                        text = doc.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = com.example.ui.theme.Slate900,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = when (doc.category) {
                                "Housing Voucher" -> "Voucher"
                                "ID Card" -> "ID"
                                "Proof of Income" -> "Income"
                                else -> doc.category
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = com.example.ui.theme.Indigo600,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "•",
                            style = MaterialTheme.typography.bodySmall,
                            color = com.example.ui.theme.Slate400
                        )
                        Text(
                            text = doc.fileSizeFormatted,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF64748B)
                        )
                    }
                }
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("delete_document_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Delete Document",
                    tint = com.example.ui.theme.Slate400
                )
            }
        }
    }
}

@Composable
fun PinEntryScreen(
    correctPin: String,
    onUnlocked: () -> Unit
) {
    var enteredPin by remember { mutableStateOf("") }
    var showError by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.Lock,
            contentDescription = "Secured Vault",
            tint = com.example.ui.theme.Indigo600,
            modifier = Modifier.size(64.dp)
        )
        
        Spacer(modifier = Modifier.height(16.dp))
        
        Text(
            text = "Enter Security PIN",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = com.example.ui.theme.Slate900
        )
        
        Text(
            text = "This section is passcode protected to secure your personal documents.",
            style = MaterialTheme.typography.bodySmall,
            color = com.example.ui.theme.Slate600,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
        )
        
        Spacer(modifier = Modifier.height(24.dp))
        
        // Passcode Dots
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.padding(bottom = 32.dp)
        ) {
            for (i in 1..4) {
                val filled = enteredPin.length >= i
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(
                            if (filled) com.example.ui.theme.Indigo600 
                            else Color(0xFFE2E8F0)
                        )
                )
            }
        }
        
        if (showError) {
            Text(
                text = "Incorrect PIN. Please try again.",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 16.dp)
            )
        }
        
        // Numeric Keypad Grid
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val rows = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf("Clear", "0", "Delete")
            )
            
            for (row in rows) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    for (key in row) {
                        Button(
                            onClick = {
                                showError = false
                                when (key) {
                                    "Clear" -> enteredPin = ""
                                    "Delete" -> {
                                        if (enteredPin.isNotEmpty()) {
                                            enteredPin = enteredPin.dropLast(1)
                                        }
                                    }
                                    else -> {
                                        if (enteredPin.length < 4) {
                                            enteredPin += key
                                            if (enteredPin.length == 4) {
                                                if (enteredPin == correctPin) {
                                                    onUnlocked()
                                                } else {
                                                    showError = true
                                                    enteredPin = ""
                                                }
                                            }
                                        }
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (key == "Clear" || key == "Delete") MaterialTheme.colorScheme.surfaceVariant 
                                                 else com.example.ui.theme.Slate100,
                                contentColor = if (key == "Clear" || key == "Delete") MaterialTheme.colorScheme.onSurfaceVariant 
                                               else com.example.ui.theme.Slate900
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .size(width = 80.dp, height = 56.dp)
                        ) {
                            Text(
                                text = key,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Bold,
                                fontSize = if (key == "Clear" || key == "Delete") 12.sp else 18.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

// Helpers for files handling in Secure Document Storage
fun copyUriToInternalStorage(context: Context, uri: Uri, destFileName: String): String? {
    return try {
        val inputStream = context.contentResolver.openInputStream(uri) ?: return null
        val outFile = java.io.File(context.filesDir, destFileName)
        outFile.outputStream().use { outputStream ->
            inputStream.use { it.copyTo(outputStream) }
        }
        outFile.absolutePath
    } catch (e: Exception) {
        e.printStackTrace()
        null
    }
}

fun getUriMetadata(context: Context, uri: Uri): Pair<String, Long> {
    var name = "document"
    var size = 0L
    try {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIndex = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
            val sizeIndex = cursor.getColumnIndex(android.provider.OpenableColumns.SIZE)
            if (cursor.moveToFirst()) {
                if (nameIndex != -1) {
                    val n = cursor.getString(nameIndex)
                    if (n != null) name = n
                }
                if (sizeIndex != -1) {
                    size = cursor.getLong(sizeIndex)
                }
            }
        }
    } catch (e: Exception) {
        e.printStackTrace()
    }
    return Pair(name, size)
}

fun formatFileSize(sizeInBytes: Long): String {
    if (sizeInBytes <= 0) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB")
    val digitGroups = (Math.log10(sizeInBytes.toDouble()) / Math.log10(1024.0)).toInt()
    if (digitGroups < 0 || digitGroups >= units.size) return "$sizeInBytes B"
    return String.format(Locale.US, "%.1f %s", sizeInBytes / Math.pow(1024.0, digitGroups.toDouble()), units[digitGroups])
}
