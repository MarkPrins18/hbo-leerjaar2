import config.PhotoStorage
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.delete
import io.ktor.client.request.forms.MultiPartFormDataContent
import io.ktor.client.request.forms.formData
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.readRawBytes
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.files.SystemTemporaryDirectory
import contracts.models.Photo
import repositories.PhotoRepository
import services.ConflictException
import services.FileTooLargeException
import services.ForbiddenException
import services.PhotoService
import services.ResourceNotFoundException
import services.UnsupportedFileTypeException
import services.ValidationException
import services.validatePhoto
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.uuid.Uuid

// ==================== Test data ====================

private const val MAX_PHOTO_BYTES = 5 * 1024 * 1024
private const val MAX_PHOTOS_PER_CAR = 30
private const val OWNER_ID = 1
private const val OTHER_USER_ID = 2
private const val CAR_ID = 10

private val jpegHeader = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte())

private fun jpegOfSize(size: Int): ByteArray = ByteArray(size).also { jpegHeader.copyInto(it) }

// ==================== Fakes ====================

private class FakePhotoRepository(private val failOnCreate: Boolean = false) : PhotoRepository {
    private data class Row(val photo: Photo, val fileName: String)

    private val rows = mutableListOf<Row>()

    private var lastId = 0

    override suspend fun createPhotoIfBelowLimit(carId: Int, fileName: String, maxPhotos: Int): Photo? {
        if (failOnCreate) throw IllegalStateException("Database niet bereikbaar")
        if (rows.count { it.photo.carId == carId } >= maxPhotos) return null
        val id = ++lastId
        val photo = Photo(id, carId, "/photos/$id", Clock.System.now())
        rows += Row(photo, fileName)
        return photo
    }

    override suspend fun getPhoto(photoId: Int): Photo? =
        rows.find { it.photo.id == photoId }?.photo

    override suspend fun deletePhoto(photoId: Int): String? {
        val row = rows.find { it.photo.id == photoId } ?: return null
        rows -= row
        return row.fileName
    }

    override suspend fun getPhotosByCarId(carId: Int): List<Photo> =
        rows.map { it.photo }.filter { it.carId == carId }

    override suspend fun getFileName(photoId: Int): String? =
        rows.find { it.photo.id == photoId }?.fileName

    override suspend fun getFileNamesByCarId(carId: Int): List<String> =
        rows.filter { it.photo.carId == carId }.map { it.fileName }
}

// ==================== 1. Validation: ByteArray.validatePhoto() ====================

class PhotoValidationTest {
    @Test
    fun `valid jpeg is accepted`() {
        jpegHeader.validatePhoto()
    }

    @Test
    fun `jpeg of exactly the maximum size is accepted`() {
        jpegOfSize(MAX_PHOTO_BYTES).validatePhoto()
    }

    @Test
    fun `empty photo throws ValidationException`() {
        assertFailsWith<ValidationException> { ByteArray(0).validatePhoto() }
    }

    @Test
    fun `photo one byte above the maximum size throws FileTooLargeException`() {
        assertFailsWith<FileTooLargeException> { jpegOfSize(MAX_PHOTO_BYTES + 1).validatePhoto() }
    }

    @Test
    fun `png throws UnsupportedFileTypeException`() {
        val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47)
        assertFailsWith<UnsupportedFileTypeException> { png.validatePhoto() }
    }

    @Test
    fun `file shorter than the jpeg header throws UnsupportedFileTypeException`() {
        assertFailsWith<UnsupportedFileTypeException> { jpegHeader.copyOf(2).validatePhoto() }
    }
}

// ==================== 2. Service: PhotoService ====================

class PhotoServiceTest {
    private val directory = Path(SystemTemporaryDirectory, "photo-test-${Uuid.random()}")
    private val storage = PhotoStorage(directory)
    private val photo = jpegOfSize(100)

    private fun service(photoRepository: PhotoRepository = FakePhotoRepository()) =
        PhotoService(photoRepository, FakeCarRepository(testCar()), storage)

    private fun storedFileCount(): Int =
        if (SystemFileSystem.exists(directory)) SystemFileSystem.list(directory).size else 0

    @AfterTest
    fun cleanUp() {
        storage.clear()
        SystemFileSystem.delete(directory, mustExist = false)
    }

    // ---------- uploadPhoto ----------

    @Test
    fun `owner can upload a photo`() = runBlocking {
        val photoRepository = FakePhotoRepository()

        val result = service(photoRepository).uploadPhoto(CAR_ID, OWNER_ID, photo)

        assertEquals(CAR_ID, result.carId)
        assertEquals(listOf(result), photoRepository.getPhotosByCarId(CAR_ID))
        assertEquals(1, storedFileCount())
    }

    @Test
    fun `upload for unknown car throws ResourceNotFoundException`() = runBlocking {
        assertFailsWith<ResourceNotFoundException> { service().uploadPhoto(999, OWNER_ID, photo) }
        assertEquals(0, storedFileCount())
    }

    @Test
    fun `upload by non-owner throws ForbiddenException`() = runBlocking {
        assertFailsWith<ForbiddenException> { service().uploadPhoto(CAR_ID, OTHER_USER_ID, photo) }
        assertEquals(0, storedFileCount())
    }

    @Test
    fun `invalid photo is not saved`() = runBlocking {
        assertFailsWith<ValidationException> { service().uploadPhoto(CAR_ID, OWNER_ID, ByteArray(0)) }
        assertEquals(0, storedFileCount())
    }

    @Test
    fun `file is deleted when saving to the database fails`() = runBlocking {
        val service = service(FakePhotoRepository(failOnCreate = true))

        assertFailsWith<IllegalStateException> { service.uploadPhoto(CAR_ID, OWNER_ID, photo) }
        assertEquals(0, storedFileCount())
    }

    @Test
    fun `the thirtieth photo is still allowed, the next throws ConflictException`() = runBlocking {
        val service = service()
        repeat(MAX_PHOTOS_PER_CAR) { service.uploadPhoto(CAR_ID, OWNER_ID, photo) }

        assertFailsWith<ConflictException> { service.uploadPhoto(CAR_ID, OWNER_ID, photo) }
        assertFailsWith<ConflictException> { service.checkUploadAllowed(CAR_ID, OWNER_ID) }
        assertEquals(MAX_PHOTOS_PER_CAR, service.getPhotos(CAR_ID).size)
        assertEquals(MAX_PHOTOS_PER_CAR, storedFileCount())
    }

    // ---------- deletePhoto ----------

    @Test
    fun `owner deletes a photo along with the file`() = runBlocking {
        val service = service()
        val first = service.uploadPhoto(CAR_ID, OWNER_ID, photo)
        val second = service.uploadPhoto(CAR_ID, OWNER_ID, photo)

        service.deletePhoto(first.id, OWNER_ID)

        assertEquals(listOf(second), service.getPhotos(CAR_ID))
        assertEquals(1, storedFileCount())
    }

    @Test
    fun `deleting unknown photo throws ResourceNotFoundException`() = runBlocking {
        assertFailsWith<ResourceNotFoundException> { service().deletePhoto(999, OWNER_ID) }
        Unit
    }

    @Test
    fun `deleting by non-owner throws ForbiddenException and keeps the photo`() = runBlocking {
        val service = service()
        val uploaded = service.uploadPhoto(CAR_ID, OWNER_ID, photo)

        assertFailsWith<ForbiddenException> { service.deletePhoto(uploaded.id, OTHER_USER_ID) }
        assertEquals(listOf(uploaded), service.getPhotos(CAR_ID))
        assertEquals(1, storedFileCount())
    }

    // ---------- getPhotos ----------

    @Test
    fun `getPhotos returns all photos of the car`() = runBlocking {
        val service = service()
        val first = service.uploadPhoto(CAR_ID, OWNER_ID, photo)
        val second = service.uploadPhoto(CAR_ID, OWNER_ID, photo)

        assertEquals(listOf(first, second), service.getPhotos(CAR_ID))
    }

    @Test
    fun `getPhotos for unknown car throws ResourceNotFoundException`() = runBlocking {
        assertFailsWith<ResourceNotFoundException> { service().getPhotos(999) }
        Unit
    }

    // ---------- getPhotoData ----------

    @Test
    fun `getPhotoData returns the uploaded bytes`() = runBlocking {
        val service = service()
        val uploaded = service.uploadPhoto(CAR_ID, OWNER_ID, photo)

        assertContentEquals(photo, service.getPhotoData(uploaded.id))
    }

    @Test
    fun `getPhotoData for unknown photo throws ResourceNotFoundException`() = runBlocking {
        assertFailsWith<ResourceNotFoundException> { service().getPhotoData(999) }
        Unit
    }

    @Test
    fun `getPhotoData throws ResourceNotFoundException when the file is missing`() = runBlocking {
        val service = service()
        val uploaded = service.uploadPhoto(CAR_ID, OWNER_ID, photo)
        storage.clear()

        assertFailsWith<ResourceNotFoundException> { service.getPhotoData(uploaded.id) }
        Unit
    }

    // ---------- getCoverPhotoData ----------

    @Test
    fun `getCoverPhotoData returns the bytes of the first photo`() = runBlocking {
        val service = service()
        val first = jpegOfSize(100)
        service.uploadPhoto(CAR_ID, OWNER_ID, first)
        service.uploadPhoto(CAR_ID, OWNER_ID, jpegOfSize(200))

        assertContentEquals(first, service.getCoverPhotoData(CAR_ID))
    }

    @Test
    fun `getCoverPhotoData without photos throws ResourceNotFoundException`() = runBlocking {
        assertFailsWith<ResourceNotFoundException> { service().getCoverPhotoData(CAR_ID) }
        Unit
    }
}

// ==================== 3. E2E: photo routes ====================

class PhotoRoutesTest {
    private val seedCarId = 1
    private val seedOwnerId = 1
    private val photo = jpegOfSize(100)

    private suspend fun HttpClient.uploadPhoto(
        carId: Int,
        bytes: ByteArray,
        token: String? = null,
        fieldName: String = "photo"
    ): HttpResponse = post("/cars/$carId/photos") {
        token?.let { bearerAuth(it) }
        setBody(MultiPartFormDataContent(formData {
            append(fieldName, bytes, Headers.build {
                append(HttpHeaders.ContentDisposition, "filename=\"test.jpg\"")
            })
        }))
    }

    // ---------- POST /cars/{id}/photos ----------

    @Test
    fun `owner uploads photo and can fetch it afterwards`() = e2eTest { client ->
        val token = client.login(seedOwnerId)

        val response = client.uploadPhoto(seedCarId, photo, token)

        assertEquals(HttpStatusCode.Created, response.status)
        val uploaded = response.body<Photo>()
        assertEquals(seedCarId, uploaded.carId)

        val download = client.get(uploaded.url)
        assertEquals(HttpStatusCode.OK, download.status)
        assertEquals(ContentType.Image.JPEG, download.contentType())
        assertContentEquals(photo, download.readRawBytes())
    }

    @Test
    fun `upload without token returns 401`() = e2eTest { client ->
        assertEquals(HttpStatusCode.Unauthorized, client.uploadPhoto(seedCarId, photo).status)
    }

    @Test
    fun `upload by non-owner returns 403`() = e2eTest { client ->
        val token = client.login(OTHER_USER_ID)

        assertEquals(HttpStatusCode.Forbidden, client.uploadPhoto(seedCarId, photo, token).status)
    }

    @Test
    fun `upload for unknown car returns 404`() = e2eTest { client ->
        val token = client.login(seedOwnerId)

        assertEquals(HttpStatusCode.NotFound, client.uploadPhoto(999, photo, token).status)
    }

    @Test
    fun `upload without photo field returns 400`() = e2eTest { client ->
        val token = client.login(seedOwnerId)

        assertEquals(HttpStatusCode.BadRequest, client.uploadPhoto(seedCarId, photo, token, fieldName = "file").status)
    }

    @Test
    fun `upload of png returns 415`() = e2eTest { client ->
        val token = client.login(seedOwnerId)
        val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47)

        assertEquals(HttpStatusCode.UnsupportedMediaType, client.uploadPhoto(seedCarId, png, token).status)
    }

    @Test
    fun `upload above the maximum size returns 413`() = e2eTest { client ->
        val token = client.login(seedOwnerId)

        val response = client.uploadPhoto(seedCarId, jpegOfSize(MAX_PHOTO_BYTES + 1), token)

        assertEquals(HttpStatusCode.PayloadTooLarge, response.status)
    }

    @Test
    fun `upload of far above the maximum size returns 413`() = e2eTest { client ->
        val token = client.login(seedOwnerId)

        val response = client.uploadPhoto(seedCarId, jpegOfSize(4 * MAX_PHOTO_BYTES), token)

        assertEquals(HttpStatusCode.PayloadTooLarge, response.status)
    }

    @Test
    fun `upload above the maximum number of photos returns 409`() = e2eTest { client ->
        val token = client.login(seedOwnerId)
        // The seed car already has one photo
        repeat(MAX_PHOTOS_PER_CAR - 1) {
            assertEquals(HttpStatusCode.Created, client.uploadPhoto(seedCarId, photo, token).status)
        }

        assertEquals(HttpStatusCode.Conflict, client.uploadPhoto(seedCarId, photo, token).status)
    }

    @Test
    fun `concurrent uploads do not exceed the maximum`() = e2eTest { client ->
        val token = client.login(seedOwnerId)
        // The seed car already has one photo, so there is room for two more
        repeat(MAX_PHOTOS_PER_CAR - 3) { client.uploadPhoto(seedCarId, photo, token) }

        val statuses = coroutineScope {
            (1..6).map { async(Dispatchers.IO) { client.uploadPhoto(seedCarId, photo, token).status } }.awaitAll()
        }

        assertEquals(2, statuses.count { it == HttpStatusCode.Created }, "statuses: $statuses")
        assertEquals(4, statuses.count { it == HttpStatusCode.Conflict }, "statuses: $statuses")
        assertEquals(MAX_PHOTOS_PER_CAR, client.get("/cars/$seedCarId/photos").body<List<Photo>>().size)
    }

    // ---------- DELETE /photos/{id} ----------

    @Test
    fun `owner deletes a photo and after that it returns 404`() = e2eTest { client ->
        val token = client.login(seedOwnerId)

        val response = client.delete("/photos/1") { bearerAuth(token) }

        assertEquals(HttpStatusCode.NoContent, response.status)
        assertEquals(HttpStatusCode.NotFound, client.get("/photos/1").status)
        assertEquals(HttpStatusCode.NotFound, client.get("/cars/$seedCarId/cover").status)
    }

    @Test
    fun `delete photo without token returns 401`() = e2eTest { client ->
        assertEquals(HttpStatusCode.Unauthorized, client.delete("/photos/1").status)
    }

    @Test
    fun `delete photo by non-owner returns 403`() = e2eTest { client ->
        val token = client.login(OTHER_USER_ID)

        assertEquals(HttpStatusCode.Forbidden, client.delete("/photos/1") { bearerAuth(token) }.status)
    }

    @Test
    fun `deleting unknown photo returns 404`() = e2eTest { client ->
        val token = client.login(seedOwnerId)

        assertEquals(HttpStatusCode.NotFound, client.delete("/photos/999") { bearerAuth(token) }.status)
    }

    // ---------- GET /cars/{id}/photos ----------

    @Test
    fun `fetching photos of a car works without token`() = e2eTest { client ->
        val response = client.get("/cars/$seedCarId/photos")

        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals(listOf(seedCarId), response.body<List<Photo>>().map { it.carId })
    }

    @Test
    fun `fetching photos of unknown car returns 404`() = e2eTest { client ->
        assertEquals(HttpStatusCode.NotFound, client.get("/cars/999/photos").status)
    }

    // ---------- GET /cars/{id}/cover ----------

    @Test
    fun `fetching cover photo works without token`() = e2eTest { client ->
        val response = client.get("/cars/$seedCarId/cover")

        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals(ContentType.Image.JPEG, response.contentType())
        assertContentEquals(client.get("/photos/1").readRawBytes(), response.readRawBytes())
    }

    @Test
    fun `cover photo of unknown car returns 404`() = e2eTest { client ->
        assertEquals(HttpStatusCode.NotFound, client.get("/cars/999/cover").status)
    }

    // ---------- GET /photos/{id} ----------

    @Test
    fun `seed photo can be downloaded`() = e2eTest { client ->
        val response = client.get("/photos/1")

        assertEquals(HttpStatusCode.OK, response.status)
        assertTrue(response.readRawBytes().isNotEmpty())
    }

    @Test
    fun `unknown photo returns 404`() = e2eTest { client ->
        assertEquals(HttpStatusCode.NotFound, client.get("/photos/999").status)
    }

    @Test
    fun `invalid photo id returns 400`() = e2eTest { client ->
        assertEquals(HttpStatusCode.BadRequest, client.get("/photos/abc").status)
    }
}
