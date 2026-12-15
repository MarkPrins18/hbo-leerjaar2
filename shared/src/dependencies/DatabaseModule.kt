package nl.carsharing.app.dependencies

import androidx.room3.RoomDatabase
import nl.carsharing.app.db.AppDatabase
import nl.carsharing.app.db.createDatabase
import org.koin.dsl.module

fun databaseModule(builder: RoomDatabase.Builder<AppDatabase>) = module {
    single { createDatabase(builder) }
    single { get<AppDatabase>().lastSearchDao() }
}
