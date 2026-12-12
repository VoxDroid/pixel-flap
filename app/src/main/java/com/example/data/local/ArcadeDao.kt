package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ArcadeDao {
    @Query("SELECT * FROM player_profile WHERE id = 1")
    fun observeProfile(): Flow<PlayerProfileEntity?>

    @Query("SELECT * FROM player_profile WHERE id = 1")
    suspend fun getProfileOnce(): PlayerProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: PlayerProfileEntity)

    @Insert
    suspend fun insertRun(run: RunRecordEntity)

    @Query("SELECT * FROM run_records ORDER BY score DESC, timestamp DESC LIMIT 15")
    fun observeTopRuns(): Flow<List<RunRecordEntity>>

    @Query("SELECT * FROM daily_records WHERE dateKey = :dateKey")
    fun observeDailyRecord(dateKey: Int): Flow<DailyRecordEntity?>

    @Query("SELECT * FROM daily_records WHERE dateKey = :dateKey")
    suspend fun getDailyRecordOnce(dateKey: Int): DailyRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDailyRecord(record: DailyRecordEntity)

    @Query("SELECT * FROM daily_records ORDER BY dateKey DESC LIMIT 7")
    fun observeRecentDailies(): Flow<List<DailyRecordEntity>>

    @Query("SELECT * FROM ghost_replays WHERE trackId = :trackId")
    suspend fun getGhostReplayOnce(trackId: String): GhostReplayEntity?

    @Query("SELECT * FROM ghost_replays WHERE trackId = :trackId")
    fun observeGhostReplay(trackId: String): Flow<GhostReplayEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGhostReplay(replay: GhostReplayEntity)

    @Query("SELECT COUNT(*) FROM ghost_replays")
    fun observeGhostCount(): Flow<Int>
}
