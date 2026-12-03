package repositories

import contracts.models.Photo

interface PhotoRepository {
    suspend fun createPhoto(carId: Int, fileName: String): Photo

    suspend fun getPhotosByCarId(carId: Int): List<Photo>

    suspend fun getFileName(photoId: Int): String?

    suspend fun getFileNamesByCarId(carId: Int): List<String>
}
