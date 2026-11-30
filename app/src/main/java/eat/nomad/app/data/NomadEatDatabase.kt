package eat.nomad.app.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

/**
 * Local persistence for decoded menus. The full structured menu is stored as
 * JSON (DecodedMenu is @Serializable) so the schema can evolve without
 * migrations while the AI layer is still moving fast.
 */
@Entity(tableName = "menus")
data class MenuRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val menuLanguage: String,
    val restaurantContext: String,
    val menuJson: String,
    /** Which backend decoded it: ON_DEVICE or IN_CLOUD. */
    val decodedBy: String
)

@Dao
interface MenuDao {
    @Insert
    suspend fun insert(menu: MenuRecord): Long

    @Query("SELECT * FROM menus ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<MenuRecord>>

    @Query("SELECT * FROM menus WHERE id = :id")
    suspend fun byId(id: Long): MenuRecord?

    @Query("DELETE FROM menus WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM menus")
    suspend fun deleteAll()
}

@Database(entities = [MenuRecord::class], version = 1, exportSchema = false)
abstract class NomadEatDatabase : RoomDatabase() {
    abstract fun menuDao(): MenuDao
}
