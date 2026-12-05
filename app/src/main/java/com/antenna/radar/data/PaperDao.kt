package com.antenna.radar.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.antenna.radar.model.AntennaPaper
import kotlinx.coroutines.flow.Flow

@Dao
interface PaperDao {
    @Query("SELECT * FROM papers ORDER BY savedAtMillis DESC")
    fun observeSavedPapers(): Flow<List<AntennaPaper>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPaper(paper: AntennaPaper)

    @Delete
    suspend fun deletePaper(paper: AntennaPaper)

    @Query("SELECT COUNT(*) FROM papers")
    suspend fun countSaved(): Int
}
