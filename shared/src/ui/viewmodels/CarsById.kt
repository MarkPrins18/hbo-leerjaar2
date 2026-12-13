package nl.carsharing.app.ui.viewmodels

import contracts.models.Car
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import nl.carsharing.app.api.CarRepository

/** The cars by id, requested together. One that cannot be loaded is left out: the screen shows "unknown car". */
internal suspend fun CarRepository.carsById(ids: Collection<Int>): Map<Int, Car> = coroutineScope {
    ids.distinct().map { id -> async { attemptOrNull { getCar(id) } } }.awaitAll().filterNotNull().associateBy { it.id }
}
