package nl.carsharing.app.db

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import nl.carsharing.app.ui.models.SearchFilters
import nl.carsharing.app.ui.models.toLastSearchEntity
import nl.carsharing.app.ui.models.toSearchFilters

class LastSearchRepository(private val lastSearchDao: LastSearchDao) {
    fun getLastSearchStream(): Flow<SearchFilters?> =
        lastSearchDao.getLastSearch().map { it?.toSearchFilters() }

    suspend fun insertLastSearch(filters: SearchFilters) = lastSearchDao.insert(filters.toLastSearchEntity())
}
