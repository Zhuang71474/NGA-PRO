package com.zhuang.ngapro.core.data.db

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "favorite_boards")
data class FavoriteBoardEntity(
    @PrimaryKey val uniqueKey: String,
    val fid: Int,
    val stid: Int = 0,
    val name: String,
    val description: String = "",
    val iconId: Int = fid,
    val sortOrder: Int = 0
)

@Entity(tableName = "recent_boards")
data class RecentBoardEntity(
    @PrimaryKey val uniqueKey: String,
    val fid: Int,
    val stid: Int = 0,
    val name: String,
    val description: String = "",
    val iconId: Int = fid,
    val visitedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "read_history")
data class ReadHistoryEntity(
    @PrimaryKey val tid: Int,
    val fid: Int,
    val subject: String,
    val author: String,
    val boardName: String,
    val replies: Int,
    val lastPage: Int = 1,
    val visitedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "blocked_keywords")
data class BlockedKeywordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val keyword: String,
    val enabled: Boolean = true
)

@Entity(tableName = "blocked_users")
data class BlockedUserEntity(
    @PrimaryKey val uid: String,
    val username: String,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "saved_accounts")
data class SavedAccountEntity(
    @PrimaryKey val uid: String,
    val cid: String,
    val username: String,
    val avatarUrl: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Dao
interface NgaDao {
    // Favorite boards
    @Query("SELECT * FROM favorite_boards ORDER BY sortOrder ASC")
    fun observeFavoriteBoards(): Flow<List<FavoriteBoardEntity>>

    @Query("SELECT COUNT(*) FROM favorite_boards")
    suspend fun favoriteBoardCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFavoriteBoard(board: FavoriteBoardEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertFavoriteBoards(boards: List<FavoriteBoardEntity>)

    @Query("DELETE FROM favorite_boards WHERE uniqueKey = :uniqueKey")
    suspend fun deleteFavoriteBoard(uniqueKey: String)

    // Recent boards
    @Query("SELECT * FROM recent_boards ORDER BY visitedAt DESC LIMIT 12")
    fun observeRecentBoards(): Flow<List<RecentBoardEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecentBoard(board: RecentBoardEntity)

    @Query("DELETE FROM recent_boards")
    suspend fun clearRecentBoards()

    // Read history
    @Query("SELECT * FROM read_history ORDER BY visitedAt DESC LIMIT 100")
    fun observeReadHistory(): Flow<List<ReadHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReadHistory(history: ReadHistoryEntity)

    @Query("DELETE FROM read_history")
    suspend fun clearReadHistory()

    // Blocked keywords
    @Query("SELECT * FROM blocked_keywords ORDER BY id DESC")
    fun observeBlockedKeywords(): Flow<List<BlockedKeywordEntity>>

    @Query("SELECT * FROM blocked_keywords WHERE enabled = 1")
    suspend fun getEnabledBlockedKeywords(): List<BlockedKeywordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBlockedKeyword(entity: BlockedKeywordEntity)

    @Query("UPDATE blocked_keywords SET enabled = :enabled WHERE id = :id")
    suspend fun setKeywordEnabled(id: Long, enabled: Boolean)

    @Query("DELETE FROM blocked_keywords WHERE id = :id")
    suspend fun deleteBlockedKeyword(id: Long)

    // Blocked users
    @Query("SELECT * FROM blocked_users ORDER BY addedAt DESC")
    fun observeBlockedUsers(): Flow<List<BlockedUserEntity>>

    @Query("SELECT * FROM blocked_users")
    suspend fun getBlockedUsers(): List<BlockedUserEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBlockedUser(user: BlockedUserEntity)

    @Query("DELETE FROM blocked_users WHERE uid = :uid")
    suspend fun deleteBlockedUser(uid: String)

    // Saved accounts
    @Query("SELECT * FROM saved_accounts ORDER BY updatedAt DESC")
    fun observeSavedAccounts(): Flow<List<SavedAccountEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSavedAccount(account: SavedAccountEntity)

    @Query("DELETE FROM saved_accounts WHERE uid = :uid")
    suspend fun deleteSavedAccount(uid: String)
}

@Database(
    entities = [
        FavoriteBoardEntity::class,
        RecentBoardEntity::class,
        ReadHistoryEntity::class,
        BlockedKeywordEntity::class,
        BlockedUserEntity::class,
        SavedAccountEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class NgaDatabase : RoomDatabase() {
    abstract fun ngaDao(): NgaDao

    companion object {
        fun create(context: Context): NgaDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                NgaDatabase::class.java,
                "nga_pro.db"
            ).fallbackToDestructiveMigration().build()
        }
    }
}
