package nl.carsharing.app.db

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LastSearchDao {
    // REPLACE: the table holds a single row (id 0)
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(search: LastSearchEntity)

    @Query("SELECT * FROM last_search WHERE id = 0")
    fun getLastSearch(): Flow<LastSearchEntity?>
}
