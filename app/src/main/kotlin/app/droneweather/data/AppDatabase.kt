package app.droneweather.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** Відповідь сервера як є: розбір відбувається при читанні. */
@Entity(tableName = "cached_response")
data class CachedResponseEntity(
    @PrimaryKey val key: String,
    val body: String,
    val fetchedAtEpochSecond: Long,
)

@Entity(tableName = "place")
data class PlaceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val name: String,
    val latitude: Double,
    val longitude: Double,
)

@Entity(tableName = "profile")
data class ProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val name: String,
    val limitsJson: String,
)

@Dao
interface CacheDao {
    @Query("SELECT * FROM cached_response WHERE `key` = :key")
    fun observe(key: String): Flow<CachedResponseEntity?>

    @Upsert
    suspend fun put(response: CachedResponseEntity)

    @Query("DELETE FROM cached_response WHERE `key` = :key")
    suspend fun delete(key: String)
}

@Dao
interface PlaceDao {
    @Query("SELECT * FROM place ORDER BY name COLLATE NOCASE, id")
    fun observeAll(): Flow<List<PlaceEntity>>

    @Upsert
    suspend fun put(place: PlaceEntity): Long

    @Query("DELETE FROM place WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface ProfileDao {
    @Query("SELECT * FROM profile ORDER BY id")
    fun observeAll(): Flow<List<ProfileEntity>>

    @Upsert
    suspend fun put(profile: ProfileEntity): Long

    @Query("DELETE FROM profile WHERE id = :id")
    suspend fun delete(id: Long)
}

@Database(
    entities = [CachedResponseEntity::class, PlaceEntity::class, ProfileEntity::class],
    version = 1,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun cacheDao(): CacheDao
    abstract fun placeDao(): PlaceDao
    abstract fun profileDao(): ProfileDao
}
