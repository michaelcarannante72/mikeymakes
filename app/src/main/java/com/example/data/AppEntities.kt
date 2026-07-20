package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "goal_units")
data class GoalUnit(
    @PrimaryKey val id: Int = 1,
    val goalRent: Double = 2000.0,
    val bedrooms: Int = 1,
    val bathrooms: Int = 1,
    val neighborhood: String = "Any",
    val voucherType: String = "None", // e.g. "Section 8 HCV", "CityFHEPS", etc.
    val voucherValue: Double = 0.0,
    val bioBackground: String = "", // info for prefilling inquiries
    val securePin: String = "", // PIN code for lock, e.g. "1234"
    val pinEnabled: Boolean = false // Whether secure screen is locked with PIN
)

@Entity(tableName = "listings")
data class Listing(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val address: String,
    val rent: Double,
    val bedrooms: Int,
    val bathrooms: Int,
    val neighborhood: String,
    val landlordName: String,
    val landlordPhone: String,
    val landlordEmail: String,
    val voucherAccepted: Int = 0, // 0 = Unknown, 1 = Yes, -1 = No
    val status: String = "Interested", // Interested, Inquired, Scheduled, Applied, Rejected, Accepted
    val notes: String = "",
    val lastContactDate: Long = System.currentTimeMillis(),
    val nextFollowUpDate: Long = System.currentTimeMillis() + (3 * 24 * 60 * 60 * 1000L), // default 3 days follow up
    val imageUrl: String? = null,
    val neighborhoodNotes: String = "",
    val landlordInteractionNotes: String = "",
    val pros: String = "",
    val cons: String = ""
)

@Entity(tableName = "conversation_messages")
data class ConversationMessage(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val listingId: Int,
    val sender: String, // "Tenant" or "Landlord"
    val messageText: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "chat_history")
data class ChatHistory(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val sender: String, // "user" or "model"
    val message: String,
    val timestamp: Long = System.currentTimeMillis(),
    val mode: String = "FAST"
)

@Entity(tableName = "daily_summaries")
data class DailySummary(
    @PrimaryKey val date: String, // "YYYY-MM-DD"
    val summaryText: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "secure_documents")
data class SecureDocument(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val category: String, // "Housing Voucher", "ID Card", "Proof of Income", "Other"
    val localUri: String, // Path in internal app storage
    val fileExtension: String, // e.g. "pdf", "jpg", "png", "docx", etc.
    val fileSizeFormatted: String, // e.g. "1.2 MB"
    val uploadTimestamp: Long = System.currentTimeMillis(),
    val notes: String = ""
)
