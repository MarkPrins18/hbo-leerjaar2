package nl.carsharing.app.api

import contracts.models.RentalTerms
import contracts.requests.RentalTermsRequest
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType

class RentalTermsRepository(private val client: HttpClient) {

    suspend fun rentalTerms(carId: Int): RentalTerms? {
        val response = client.get("cars/$carId/rental-terms")
        return if (response.status == HttpStatusCode.NotFound) null else response.successBody()
    }

    suspend fun save(carId: Int, request: RentalTermsRequest): RentalTerms =
        client.put("cars/$carId/rental-terms") {
            contentType(ContentType.Application.Json)
            setBody(request)
        }.successBody()
}
