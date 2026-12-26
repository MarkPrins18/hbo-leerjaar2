package services

import contracts.models.Photo
import repositories.CarRepository
import repositories.PhotoRepository
import config.PhotoStorage
import kotlin.uuid.Uuid

class PhotoService(
    private val photoRepository: PhotoRepository,
    private val carRepository: CarRepository,
    private val photoStorage: PhotoStorage
) {
    /** Called before the upload is read, so a refused upload is not loaded into memory. */
    suspend fun checkUploadAllowed(carId: Int, userId: Int) {
        carRepository.getOwnedCar(carId, userId)

        if (photoRepository.getPhotosByCarId(carId).size >= MAX_PHOTOS_PER_CAR) throw tooManyPhotos()
    }

    suspend fun uploadPhoto(carId: Int, userId: Int, data: ByteArray): Photo {
        checkUploadAllowed(carId, userId)

        data.validatePhoto()

        val fileName = "car${carId}_${Uuid.random()}.jpg"
        photoStorage.save(fileName, data)

        return try {
            photoRepository.createPhotoIfBelowLimit(carId, fileName, MAX_PHOTOS_PER_CAR) ?: throw tooManyPhotos()
        } catch (exception: Exception) {
            photoStorage.delete(fileName)
            throw exception
        }
    }

    suspend fun deletePhoto(photoId: Int, userId: Int) {
        val photo = photoRepository.getPhoto(photoId) ?: throw photoNotFound(photoId)
        carRepository.getOwnedCar(photo.carId, userId)

        val fileName = photoRepository.deletePhoto(photoId) ?: throw photoNotFound(photoId)
        photoStorage.delete(fileName)
    }

    suspend fun getPhotos(carId: Int): List<Photo> {
        carRepository.requireCar(carId)
        return photoRepository.getPhotosByCarId(carId)
    }

    suspend fun getPhotoData(photoId: Int): ByteArray =
        photoRepository.getFileName(photoId)?.let(photoStorage::read)
            ?: throw photoNotFound(photoId)

    suspend fun getCoverPhotoData(carId: Int): ByteArray {
        val cover = photoRepository.getPhotosByCarId(carId).firstOrNull()
            ?: throw ResourceNotFoundException("Deze auto heeft geen foto's")
        return getPhotoData(cover.id)
    }

    private fun photoNotFound(photoId: Int) = ResourceNotFoundException("Foto", photoId)

    private fun tooManyPhotos() =
        ConflictException("Deze auto heeft al het maximum van $MAX_PHOTOS_PER_CAR foto's")
}
