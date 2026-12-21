package com.tripcraft.app

import androidx.room.*

@Entity(tableName = "packing_items")
data class PackingItem(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val tripId: Int,
    val name: String,
    val category: String,
    val packed: Boolean = false
)

@Dao
interface PackingDao {
    @Insert
    suspend fun insert(item: PackingItem): Long

    @Query("SELECT * FROM packing_items WHERE tripId = :tripId ORDER BY id DESC")
    suspend fun getForTrip(tripId: Int): List<PackingItem>

    @Update
    suspend fun update(item: PackingItem)

    @Query("DELETE FROM packing_items WHERE tripId = :tripId")
    suspend fun deleteForTrip(tripId: Int)

    @Delete
    suspend fun delete(item: PackingItem)
}