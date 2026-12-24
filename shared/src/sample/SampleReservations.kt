package nl.carsharing.app.sample

import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import nl.carsharing.app.ui.models.MyActiveRide
import nl.carsharing.app.ui.models.MyReservationItem
import nl.carsharing.app.ui.models.MyReservationStatus
import nl.carsharing.app.ui.models.ReservationCar
import nl.carsharing.app.ui.models.ReservationConfirmation

internal object SampleReservations {
    val car = ReservationCar(SampleCars.yaris.id, SampleCars.yaris.name, SampleCars.yaris.licensePlate, pricePerDay = 45.0)

    val confirmation = ReservationConfirmation(
        start = LocalDateTime(2026, 11, 20, 10, 0),
        end = LocalDateTime(2026, 11, 21, 10, 0),
        totalPrice = 45.0
    )

    val activeRide = MyActiveRide(1, SampleCars.yaris.name, LocalTime(14, 5))

    val mine = listOf(
        MyReservationItem(
            id = 1,
            carId = SampleCars.yaris.id,
            carName = SampleCars.yaris.name,
            status = MyReservationStatus.Confirmed,
            start = confirmation.start,
            end = confirmation.end,
            totalPrice = confirmation.totalPrice
        ),
        MyReservationItem(
            id = 2,
            carId = SampleCars.tesla.id,
            carName = SampleCars.tesla.name,
            status = MyReservationStatus.Confirmed,
            start = LocalDateTime(2026, 12, 2, 9, 0),
            end = LocalDateTime(2026, 12, 4, 18, 0),
            totalPrice = 158.0
        ),
        MyReservationItem(
            id = 3,
            carId = SampleCars.nexo.id,
            carName = SampleCars.nexo.name,
            status = MyReservationStatus.Cancelled,
            start = LocalDateTime(2026, 11, 9, 8, 0),
            end = LocalDateTime(2026, 11, 9, 17, 0),
            totalPrice = 65.0
        )
    )
}
