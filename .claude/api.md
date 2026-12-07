# API-laag van de app (`shared/src/api/`)

Hoe de app met de server praat: repositories, foutafhandeling, base URL en token. Hoe een ViewModel ze gebruikt: `uistate.md` sectie 4. Registreren: `koin.md`.

Bronnen: slides-p2 les 11 (dia 4, 6, 9, 14); Ktor-docs *Response validation* (`expectSuccess`); projectkeuze.

## 1. Opbouw
| Bestand | Wat |
|---|---|
| `api/ApiClient.kt` | `createApiClient(session)`: de ene `HttpClient` (Koin `single` in `coreModule`). JSON = `DefaultJson` (gelijk aan de server), base URL, token, `expectSuccess = true`. |
| `api/Session.kt` | JWT van de ingelogde gebruiker (`StateFlow<String?>`). |
| `api/<Feature>Repository.kt` | Eén repository per soort data (slides les 11 dia 4): `AuthRepository`, `CarRepository`, … |
| `ui/viewmodels/ErrorMessage.kt` | `errorMessage(e, …)`: de **enige** plek waar een fout tekst wordt. |
| `ui/models/` | Mapping DTO (`contracts`) ↔ UI-model (slides-p2 les 11 *Aanvulling*). |

- **Base URL:** `DEFAULT_BASE_URL` in `ApiClient.kt` (nu `localhost:8080` via `adb reverse`, zie `device-testing.md`). Paden in repositories zonder `/` vooraan: `client.get("cars/mine")`.
- **Token:** `defaultRequest` zet bij elke request het actuele token uit `Session` als `Authorization: Bearer`. Een repository doet niets met tokens en krijgt geen `Session`.

## 2. Repository
```kotlin
class CarRepository(private val client: HttpClient) {
    suspend fun getCar(carId: Int): Car = client.get("cars/$carId").body()

    suspend fun importCar(request: CarDto): Car = client.post("cars/import") {
        contentType(ContentType.Application.Json)
        setBody(request)
    }.body()

    suspend fun deleteCar(carId: Int) {
        client.delete("cars/$carId")
    }
}
```
- Gewone klasse, alleen `HttpClient` in de constructor, geen interface; registreren met `singleOf(::XRepository)` in de feature-module (`koin.md`).
- Alleen `suspend`-functies, één per endpoint. Geeft **`contracts`-DTO's** terug (`Car`, `TcoResponse`, …), geen UI-modellen en geen `Result`/`ApiOperation`.
- Fout = exception (niet afvangen in de repository). Uitzondering: een status die "geen data" betekent, wordt `null`:
  ```kotlin
  suspend fun rentalTerms(carId: Int): RentalTerms? = try {
      client.get("cars/$carId/rental-terms").body()
  } catch (e: ClientRequestException) {
      if (e.response.status == HttpStatusCode.NotFound) null else throw e
  }
  ```
- Query-parameters met `parameter("naam", waarde)`; `null` wordt niet meegestuurd. `Instant` gaat als ISO-8601 (`2027-01-15T10:00:00Z`), zoals de server verwacht.
- Mapping: DTO → UI-model als extension in `ui/models/` (bv. `fun Car.toCarDetail(): CarDetail`), formulier → request-DTO ook daar. De ViewModel roept de mapping aan.
- Car-mappers staan samen in `ui/models/CarMappers.kt` (één plek, gedeelde private helpers als `Car.energyType`):
  | Mapper | Bijzonder |
  |---|---|
  | `Car.toCarDetail()` | `photoCount = 0` tot de foto-endpoints gebruikt worden (TODO) |
  | `RentalTerms.toRentalTermsDetail()` | geen `returnLocation` = inleveren op het ophaaladres |
  | `CarMapResponse.toCarListItem(fromLatitude, fromLongitude)` | `null` zonder prijs (geen voorwaarden) of zonder locatie; afstand met `distanceKm()` (`ui/util/Distance.kt`). Gebruik `mapNotNull` |
  | `TcoResponse.toTcoDetail()` | `perKm = annualTotal / annualKm` (de app vraagt alleen > 0 km) |
  | `FuelCostResponse.toFuelCostDetail()` | alleen bedragen; het label van de prijs komt van `energyType.drive.priceLabel` |
  | `CarImportForm.toCarDto()` | capaciteit in het veld van de gekozen aandrijving |
  | `Car.toCarDetailsForm(decimalSeparator)` | separator in de ViewModel ophalen met `getString(Res.string.decimal_separator)` (suspend, in het `load`-blok); alleen invoervelden (geen locatie/foto's, zie `uistate.md` sectie 6) |
  | `CarDetailsForm.canSave(original: Car)` | elk getal leesbaar en geen veld leeggemaakt: de server kan een veld niet leegmaken (`null` = ongewijzigd) |
  | `CarDetailsForm.toCarChangeDto(original: Car)` | alleen gewijzigde velden (`null` = ongewijzigd); eerst `canSave`, anders wordt een onleesbaar getal stil `null` |
- Getallen uit een invoerveld lezen: `String.toDecimalOrNull()` (`ui/util/Formatting.kt`, komma of punt), niet zelf `toDouble()`.

## 3. Fouten: één route
1. `expectSuccess = true` in `createApiClient`: elke niet-2xx-response gooit een Ktor-`ResponseException` (`ClientRequestException` 4xx, `ServerResponseException` 5xx). Zonder die vlag gooit Ktor niets en mislukt pas `body()` (Ktor-docs *Response validation*).
2. Geen verbinding / server uit: `kotlinx.io.IOException`.
3. `load()` en `submit()` vangen alles en roepen `errorMessage(e, …)` aan; het resultaat is een `StringResource`.

Generieke teksten (`errorMessage` in `ui/viewmodels/ErrorMessage.kt`):

| Fout | String-key |
|---|---|
| 400 | `error_invalid_input` |
| 401 | `error_unauthorized` |
| 403 | `error_forbidden` |
| 404 | `error_not_found` |
| overige status (409, 422, 5xx, …) | `error_unknown` |
| `IOException` | `error_network` |
| andere exception (bv. JSON past niet) | `error_unknown` |

- De server stuurt `ErrorResponse(status, message)` met een **Nederlandse** `message`. De app toont die niet (niet vertaald); de app kiest zelf de tekst op basis van de status.
- `//check` in `ErrorMessage.kt`: netwerkfouten zijn alleen voor Android gecontroleerd. Vóór iOS-werk eerst met de gebruiker bespreken.

### Featurespecifieke foutmelding
Geef per actie `status to tekst` mee; alleen statussen met een eigen betekenis, de rest blijft generiek:
```kotlin
val status = submit(
    409 to Res.string.car_error_plate_exists,
    422 to Res.string.car_import_error_rdw_rejected
) {
    carRepository.importCar(request)
}

fun refresh() = load(uiState, CarDetailUiState.Loading, CarDetailUiState::Error, 404 to Res.string.car_detail_error_not_found) {
    CarDetailUiState.Success(carRepository.getCar(carId).toCarDetail(), carRepository.rentalTerms(carId)?.toRentalTermsDetail())
}
```
- Tekst toevoegen: nieuwe key `<feature>_error_<wat>` in `values/strings.xml` én `values-en/strings.xml`. Dezelfde betekenis in meer schermen = één key (`car_error_plate_exists` bij importeren én bewerken).
- Geen eigen `when (status)` of try/catch in de ViewModel; geen generieke tekst (401/403/404/netwerk) opnieuw definiëren.
- Welke status een endpoint geeft: zie de `throw` in de service op de server (`server/src/services/`) en `server/src/StatusPages.kt`.

## 4. Nieuw endpoint toevoegen (stappenplan)
1. Controleer route, method, body en antwoord in `server/src/routes/` en de DTO in `contracts`. Auth nodig (`requireAuthentication`)? Dan moet de gebruiker ingelogd zijn, anders 401.
2. Functie in de repository van die feature (of nieuwe `<Feature>Repository` + `singleOf` in `dependencies/<Feature>Module.kt`).
3. Mapping naar het UI-model in `ui/models/` als het scherm iets anders nodig heeft dan de DTO.
4. ViewModel: laden met `load()`, actie met `submit()`, featurespecifieke statussen als `status to Res.string.x` (`uistate.md`).
5. `.\kotlin.bat build`.

## 5. Endpoints van de car-schermen (`CarRepository`)
| Functie | Endpoint | Auth | Bijzonder |
|---|---|---|---|
| `searchCars(lat, lon, maxPrice, maxDistanceKm, startTime, endTime)` | `GET /cars/map` | nee | Locatie gaat alleen mee samen met `maxDistanceKm` (server eist alle drie samen); `startTime`/`endTime` samen, eind na start (anders 400). Afstand tot de auto rekent de app zelf uit. |
| `getCar(id)` | `GET /cars/{id}` | nee | |
| `myCars()` | `GET /cars/mine` | ja | Zonder voorwaarden; die per auto via `rentalTerms`. |
| `rentalTerms(id)` | `GET /cars/{id}/rental-terms` | nee | 404 → `null` |
| `deleteCar(id)` | `DELETE /cars/{id}` | eigenaar | 409 = actieve reservering of lopende rit |
| `importCar(CarDto)` | `POST /cars/import` | ja | 409 = kenteken bestaat al, 422 = RDW kent het kenteken niet of gegevens passen niet, 502 = RDW onbereikbaar |
| `updateCar(id, CarChangeDto)` | `PATCH /cars/{id}` | eigenaar | 409 = kenteken bestaat al |
| `updateLocation(id, lat, lon)` | `PUT /cars/{id}/location` | eigenaar | |
| `tco(id, annualKm)` | `GET /cars/{id}/tco` | eigenaar | zonder `annualKm` de serverdefault; 502 = Gemini faalt, 422 = verbruik/wegenbelasting nog onbekend (`cost_error_estimate_failed`) |
| `fuelCost(id, distanceKm)` | `GET /cars/{id}/fuel-cost` | eigenaar | 502/422 als bij `tco` |

"eigenaar" = ingelogd én eigenaar, anders 403.

## 6. Don'ts
1. Geen `HttpClient` buiten `coreModule`; geen `Session` of token in een repository.
2. Geen `Result`/`ApiOperation`/`safeApiCall` en geen try/catch in de repository (behalve status → `null`).
3. Geen statuscheck per request (`if (!status.isSuccess())`): dat doet `expectSuccess`.
4. Geen `e.message` of server-`message` tonen; altijd een `StringResource` via `errorMessage`.
5. Geen `java.*` (netwerkfout = `kotlinx.io.IOException`).
