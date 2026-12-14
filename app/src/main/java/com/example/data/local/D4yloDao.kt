package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface D4yloDao {

    @Query("SELECT * FROM activity_routines ORDER BY isEnabled DESC, activityId ASC")
    fun observeAllRoutines(): Flow<List<ActivityRoutineEntity>>

    @Query("SELECT * FROM activity_routines")
    suspend fun getAllRoutinesOnce(): List<ActivityRoutineEntity>

    @Query("SELECT * FROM activity_routines WHERE isEnabled = 1")
    suspend fun getEnabledRoutinesOnce(): List<ActivityRoutineEntity>

    @Query("SELECT * FROM activity_routines WHERE activityId = :activityId LIMIT 1")
    suspend fun getRoutineById(activityId: String): ActivityRoutineEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRoutines(routines: List<ActivityRoutineEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRoutine(routine: ActivityRoutineEntity)

    @Update
    suspend fun updateRoutine(routine: ActivityRoutineEntity)

    @Query("SELECT * FROM behaviour_events WHERE dayKey = :dayKey ORDER BY timestampMillis DESC")
    fun observeEventsForDay(dayKey: String): Flow<List<BehaviourEventEntity>>

    @Query("SELECT * FROM behaviour_events ORDER BY timestampMillis DESC LIMIT :limit")
    fun observeRecentEvents(limit: Int = 120): Flow<List<BehaviourEventEntity>>

    @Query("SELECT * FROM behaviour_events WHERE activityId = :activityId ORDER BY timestampMillis DESC LIMIT :limit")
    suspend fun getRecentEventsForActivity(activityId: String, limit: Int = 20): List<BehaviourEventEntity>

    @Query("SELECT * FROM behaviour_events WHERE activityId = :activityId AND dayKey = :dayKey")
    suspend fun getEventsForActivityOnDay(activityId: String, dayKey: String): List<BehaviourEventEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBehaviourEvent(event: BehaviourEventEntity): Long

    @Query("SELECT * FROM adaptation_logs ORDER BY timestampMillis DESC LIMIT :limit")
    fun observeAdaptationLogs(limit: Int = 40): Flow<List<AdaptationLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAdaptationLog(log: AdaptationLogEntity): Long

    @Query("DELETE FROM behaviour_events")
    suspend fun clearBehaviourEvents()

    @Query("DELETE FROM adaptation_logs")
    suspend fun clearAdaptationLogs()
}
