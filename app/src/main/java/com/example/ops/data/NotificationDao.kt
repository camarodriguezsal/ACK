package com.example.ops.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface NotificationDao {
    @Insert
    suspend fun insert(entity: NotificationEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<NotificationEntity>)

    @Query("SELECT * FROM notifications ORDER BY timestamp DESC")
    fun getAllOrderedByDate(): Flow<List<NotificationEntity>>

    @Query("DELETE FROM notifications WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM notifications")
    suspend fun deleteAll()

    @Query("UPDATE notifications SET isRead = 1 WHERE id IN (:ids)")
    suspend fun markAsRead(ids: List<Long>)

    @Query("UPDATE notifications SET isStarred = :starred WHERE id = :id")
    suspend fun setStarred(id: Long, starred: Boolean)

    @Query("DELETE FROM notifications WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("UPDATE notifications SET isStarred = :starred WHERE id IN (:ids)")
    suspend fun setStarredBatch(ids: List<Long>, starred: Boolean)

    @Query("UPDATE notifications SET note = :note WHERE id = :id")
    suspend fun updateNote(id: Long, note: String)

    @Query("SELECT COUNT(*) FROM notifications WHERE isRead = 0")
    fun getUnreadCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM notifications WHERE isRead = 0")
    suspend fun getUnreadCountOnce(): Int

    @Query("UPDATE notifications SET ackTriggered = 1 WHERE timestamp = :timestamp AND title = :title")
    suspend fun markAckTriggered(timestamp: Long, title: String)

    @Query("SELECT COUNT(*) FROM notifications WHERE timestamp = :timestamp AND packageName = :packageName")
    suspend fun countByTimestampAndPackage(timestamp: Long, packageName: String): Int

    @Query(
        "SELECT * FROM notifications WHERE packageName = :packageName AND title = :title " +
            "AND body = :body AND timestamp >= :since ORDER BY timestamp DESC LIMIT 1"
    )
    suspend fun findRecentDuplicate(packageName: String, title: String, body: String, since: Long): NotificationEntity?

    @Query(
        "UPDATE notifications SET timestamp = :timestamp, occurrences = occurrences + 1, " +
            "isRead = 0, ackTriggered = 0 WHERE id = :id"
    )
    suspend fun updateAsRepeated(id: Long, timestamp: Long)
}
