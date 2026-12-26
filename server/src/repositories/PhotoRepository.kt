package repositories

import contracts.models.Photo

interface PhotoRepository {
    /** Returns null, without saving, when the car already has [maxPhotos] photos. */
    suspend fun createPhotoIfBelowLimit(carId: Int, fileName: String, maxPhotos: Int): Photo?

    suspend fun getPhoto(photoId: Int): Photo?

    /** Returns the file name of the deleted photo, or null when there is no such photo. */
    suspend fun deletePhoto(photoId: Int): String?

    suspend fun getPhotosByCarId(carId: Int): List<Photo>

    suspend fun getFileName(photoId: Int): String?

    suspend fun getFileNamesByCarId(carId: Int): List<String>
}
