import config.configureGemini
import config.configureRdw
import config.jwtConfig
import config.photoStorage
import services.CarCostService
import services.CarImportService
import services.CarService
import routes.*
import io.ktor.server.application.*
import io.ktor.server.routing.*
import io.ktor.server.plugins.swagger.*
import repositories.ExposedCarRepository
import repositories.ExposedLocationRepository
import repositories.ExposedPhotoRepository
import repositories.ExposedProblemReportRepository
import repositories.ExposedRentalTermsRepository
import repositories.ExposedReservationRepository
import repositories.ExposedUserRepository
import services.AuthService
import services.PhotoService
import services.ProblemReportService
import services.RentalTermsService
import services.ReservationService
import repositories.ExposedRideRepository
import services.RideService
import services.TokenService
import services.UserService
import services.LocationService

fun Application.configureRouting() {
    val rdwClient = configureRdw()
    val carRepository = ExposedCarRepository()
    val locationRepository = ExposedLocationRepository()
    val userRepository = ExposedUserRepository()
    val photoRepository = ExposedPhotoRepository()
    val photoStorage = photoStorage()
    val rentalTermsRepository = ExposedRentalTermsRepository()
    val reservationRepository = ExposedReservationRepository()
    val carService = CarService(carRepository, locationRepository, photoRepository, photoStorage, rentalTermsRepository, reservationRepository)
    val carImportService = CarImportService(rdwClient, carRepository, userRepository)
    val carCostService = CarCostService(configureGemini(), carRepository)
    val photoService = PhotoService(photoRepository, carRepository, photoStorage)
    val rentalTermsService = RentalTermsService(rentalTermsRepository, carRepository)
    val reservationService = ReservationService(reservationRepository, carRepository, userRepository, rentalTermsRepository)
    val rideRepository = ExposedRideRepository()
    val rideService = RideService(rideRepository, reservationRepository)
    val locationService = LocationService(carRepository, locationRepository)
    val userService = UserService(userRepository, photoStorage)
    val problemReportService = ProblemReportService(ExposedProblemReportRepository())
    val tokenService = TokenService(jwtConfig())
    val authService = AuthService(userRepository, tokenService)
    configureAuthentication(tokenService)
    routing {
        swaggerUI(path = "swagger", swaggerFile = "openapi/documentation.yaml")
        carRoutes(carService, carImportService, carCostService)
        photoRoutes(photoService)
        mapRoutes(locationService)
        rentalTermsRoutes(rentalTermsService)
        reservationRoutes(reservationService)
        rideRoutes(rideService)
        userRoutes(userService, authService)
        problemReportRoutes(problemReportService)
    }
}