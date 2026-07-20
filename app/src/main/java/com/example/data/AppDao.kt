package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface AppDao {
    // Goal Unit
    @Query("SELECT * FROM goal_units WHERE id = 1 LIMIT 1")
    fun getGoalUnitFlow(): Flow<GoalUnit?>

    @Query("SELECT * FROM goal_units WHERE id = 1 LIMIT 1")
    suspend fun getGoalUnitDirect(): GoalUnit?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGoalUnit(goalUnit: GoalUnit)

    // Listings
    @Query("SELECT * FROM listings ORDER BY nextFollowUpDate ASC")
    fun getAllListings(): Flow<List<Listing>>

    @Query("SELECT * FROM listings WHERE id = :id LIMIT 1")
    fun getListingByIdFlow(id: Int): Flow<Listing?>

    @Query("SELECT * FROM listings WHERE id = :id LIMIT 1")
    suspend fun getListingByIdDirect(id: Int): Listing?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertListing(listing: Listing): Long

    @Update
    suspend fun updateListing(listing: Listing)

    @Query("DELETE FROM listings WHERE id = :id")
    suspend fun deleteListingById(id: Int)

    // Conversation Messages
    @Query("SELECT * FROM conversation_messages ORDER BY timestamp ASC")
    fun getAllMessagesFlow(): Flow<List<ConversationMessage>>

    @Query("SELECT * FROM conversation_messages WHERE listingId = :listingId ORDER BY timestamp ASC")
    fun getMessagesForListing(listingId: Int): Flow<List<ConversationMessage>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ConversationMessage)

    @Query("DELETE FROM conversation_messages WHERE listingId = :listingId")
    suspend fun deleteMessagesForListing(listingId: Int)

    // Chat History
    @Query("SELECT * FROM chat_history ORDER BY timestamp ASC")
    fun getChatHistory(): Flow<List<ChatHistory>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChatMessage(message: ChatHistory)

    @Query("DELETE FROM chat_history")
    suspend fun clearChatHistory()

    // Daily Summary
    @Query("SELECT * FROM daily_summaries WHERE date = :date LIMIT 1")
    fun getDailySummaryFlow(date: String): Flow<DailySummary?>

    @Query("SELECT * FROM daily_summaries WHERE date = :date LIMIT 1")
    suspend fun getDailySummaryDirect(date: String): DailySummary?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDailySummary(summary: DailySummary)

    // Secure Documents
    @Query("SELECT * FROM secure_documents ORDER BY uploadTimestamp DESC")
    fun getAllSecureDocuments(): Flow<List<SecureDocument>>

    @Query("SELECT * FROM secure_documents WHERE category = :category ORDER BY uploadTimestamp DESC")
    fun getSecureDocumentsByCategory(category: String): Flow<List<SecureDocument>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSecureDocument(document: SecureDocument): Long

    @Query("DELETE FROM secure_documents WHERE id = :id")
    suspend fun deleteSecureDocumentById(id: Int)
}
