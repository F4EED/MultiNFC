package fr.multinfc.cartes.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CardDao {
    @Query(
        """
        SELECT * FROM business_cards
        ORDER BY CASE category
            WHEN 'PERSONAL' THEN 0
            WHEN 'PROFESSIONAL' THEN 1
            ELSE 2
        END, label COLLATE NOCASE
        """,
    )
    fun observeAll(): Flow<List<BusinessCard>>

    @Query("SELECT * FROM business_cards WHERE id = :id")
    suspend fun get(id: Long): BusinessCard?

    @Query("SELECT label FROM business_cards WHERE category = :category")
    suspend fun labels(category: CardCategory): List<String>

    @Insert
    suspend fun insert(card: BusinessCard): Long

    @Update
    suspend fun update(card: BusinessCard)

    @Query("DELETE FROM business_cards WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT * FROM received_cards ORDER BY receivedAt DESC")
    fun observeReceived(): Flow<List<ReceivedCard>>

    @Insert
    suspend fun insertReceived(card: ReceivedCard): Long

    @Query("SELECT * FROM received_cards WHERE id = :id")
    suspend fun getReceived(id: Long): ReceivedCard?

    @Query("DELETE FROM received_cards WHERE id = :id")
    suspend fun deleteReceived(id: Long)
}
