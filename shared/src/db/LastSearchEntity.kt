package nl.carsharing.app.db

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.PrimaryKey

@Entity(tableName = "last_search")
data class LastSearchEntity(
    @PrimaryKey val id: Int = 0,
    @ColumnInfo(name = "max_price") val maxPrice: String,
    @ColumnInfo(name = "max_distance_km") val maxDistanceKm: String,
    @ColumnInfo(name = "start_time") val startTime: String?,
    @ColumnInfo(name = "end_time") val endTime: String?
)
