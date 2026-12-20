package mappers

import models.Location
import contracts.responses.LocationResponse

fun Location.toResponse(): LocationResponse = LocationResponse(
    carId = carId,
    latitude = latitude,
    longitude = longitude,
    timestamp = timestamp
)
