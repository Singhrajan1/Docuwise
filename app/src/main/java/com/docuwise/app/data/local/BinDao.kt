package com.docuwise.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.docuwise.app.data.model.BinItemEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BinDao {

    @Query("SELECT * FROM bin_items ORDER BY deletedTimestamp DESC")
    fun getAllBinItems(): Flow<List<BinItemEntity>>

    @Query("SELECT * FROM bin_items WHERE id = :id LIMIT 1")
    suspend fun getBinItemById(id: Long): BinItemEntity?

    @Query("SELECT * FROM bin_items WHERE deletedTimestamp <= :cutoffTimestamp")
    suspend fun getExpiredBinItems(cutoffTimestamp: Long): List<BinItemEntity>

    @Query("SELECT COUNT(*) FROM bin_items")
    fun getBinItemCount(): Flow<Int>

    @Query("SELECT COALESCE(SUM(fileSizeBytes), 0) FROM bin_items")
    fun getTotalBinBytes(): Flow<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBinItem(binItem: BinItemEntity): Long

    @Query("DELETE FROM bin_items WHERE id = :id")
    suspend fun deleteBinItemById(id: Long)

    @Query("DELETE FROM bin_items")
    suspend fun clearAllBinItems()
}
