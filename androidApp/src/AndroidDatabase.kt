package nl.carsharing.app

import android.content.Context
import androidx.room3.Room
import androidx.room3.RoomDatabase
import nl.carsharing.app.db.AppDatabase
import nl.carsharing.app.db.DATABASE_NAME

fun androidDatabaseBuilder(context: Context): RoomDatabase.Builder<AppDatabase> {
    val appContext = context.applicationContext
    return Room.databaseBuilder<AppDatabase>(
        context = appContext,
        name = appContext.getDatabasePath(DATABASE_NAME).absolutePath
    )
}
