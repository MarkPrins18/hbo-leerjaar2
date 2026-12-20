# API-laag van de app (`shared/src/api/`)

Hoe de app met de server praat: repositories, foutafhandeling, base URL en token. Hoe een ViewModel ze gebruikt: `uistate.md` sectie 4. Registreren: `koin.md`.

Bronnen: slides-p2 les 11 (dia 4, 6, 9, 14); Ktor-docs *Response validation* (`expectSuccess`, `handleResponseExceptionWithRequest`) en *Timeout* (`HttpTimeout`); projectkeuze.

## 1. Opbouw
| Bestand | Wat |
|---|---|
| `api/ApiClient.kt` | `createApiClient(session)`: de ene `HttpClient` (Koin `single` in `coreModule`). JSON = `DefaultJson` (gelijk aan de server), base URL, token, `expectSuccess = true`, timeouts, uitloggen bij een afgewezen token. |
| `api/Session.kt` | JWT van de ingelogde gebruiker (`StateFlow<String?>`). |
| `api/<Feature>Repository.kt` | Eén repository per soort data (slides les 11 dia 4): `AuthRepository`, `CarRepository`, … |
| `ui/viewmodels/ErrorMessage.kt` | `errorMessage(e, …)`: de **enige** plek waar een fout tekst wordt. |
| `ui/models/` | Mapping DTO (`contracts`) ↔ UI-model (slides-p2 les 11 *Aanvulling*). |

- **Base URL:** `DEFAULT_BASE_URL` in `ApiClient.kt` (nu `localhost:8080` via `adb reverse`, zie `device-testing.md`). Paden in repositories zonder `/` vooraan: `client.get("cars/mine")`.
- **Token:** `defaultRequest` zet bij elke request het actuele token uit `Session` als `Authorization: Bearer`. Een repository doet niets met tokens en krijgt geen `Session`.
- **Verlopen token (401):** het JWT verloopt na 60 min (`server/resources/application.yaml`). Geeft de server 401 op een request dat het *huidige* token meestuurde, dan wist de client `Session` (`HttpResponseValidator { handleResponseExceptionWithRequest { … } }` in `createApiClient`; de exception wordt daarna gewoon gegooid). `App.kt` reageert al op `token == null` (`LaunchedEffect(loggedIn)`): de ingelogde stacks gaan leeg en de gebruiker staat op Zoeken; het scherm toont kort `error_unauthorized`. Waarom alleen bij het huidige token: login stuurt geen token (401 = verkeerd wachtwoord, blijft gewoon een fout op het loginscherm) en een oud request mag een nieuwe sessie niet beëindigen. Een ViewModel of repository doet niets met 401.
- **Timeouts:** `HttpTimeout` met vaste waarden, omdat de engines verschillen (OkHttp leest standaard 10 s, Darwin wacht 60 s). Standaard: verbinden 10 s, socket en hele request 20 s. Endpoints waarbij de server eerst een externe dienst aanroept (RDW, Gemini) krijgen `externalServiceTimeout()` (90 s, socket én request): de server wacht tot 60 s per aanroep en antwoordt dan zelf 502; dat antwoord moet nog aankomen. Waarden staan als constanten in `ApiClient.kt`. Nieuw traag endpoint (bv. foto-upload): eigen `timeout { }` in die repository-functie, niet de standaard verhogen.

## 2. Repository
```kotlin
class CarRepository(private val client: HttpClient) {
    suspend fun getCar(carId: Int): Car = client.get("cars/$carId").body()

    suspend fun importCar(request: CarImportRequest): Car = client.post("cars/import") {
        contentType(ContentType.Application.Json)
        setBody(request)
    }.body()

    suspend fun deleteCar(carId: Int) {
        client.delete("cars/$carId")
    }
}
```
- **Naamgeving:** werkwoord + zelfstandig naamwoord, zoals de server-services: `get<X>` (lezen: `getCar`, `getMyCars`, `getAccount`, `getMyReservations`, `getActiveRide`), `search<X>`, `create<X>`/`import<X>`, `update<X>`/`save<X>`, `delete<X>`/`cancel<X>`, `start<X>`/`finish<X>`. Uitzondering: `login`/`register` (`AuthRepository`).
- **Body = request-DTO uit `contracts`:** de functie krijgt het request (`importCar(request: CarImportRequest)`, `updateLocation(carId, request: LocationRequest)`, `login(request: LoginRequest)`); de ViewModel of een mapper in `ui/models/` maakt het, de repository bouwt geen DTO uit losse velden. Alleen query-parameters gaan als losse argumenten (`searchCars`, `getTco`).
- **`contentType(ContentType.Application.Json)` per request met een body**, zoals slides-p2 les 11 dia 6 (`TaskApi`: `defaultRequest` alleen voor host/poort, `contentType` + `setBody` in `put`/`post`). Niet naar `defaultRequest` verplaatsen.
- Gewone klasse, alleen `HttpClient` in de constructor, geen interface; registreren met `singleOf(::XRepository)` in de feature-module (`koin.md`).
- Alleen `suspend`-functies, één per endpoint. Uitzondering: `CarRepository.carChanges`, het signaal na een schrijfactie op een auto, zodat schermen verderop in een stack opnieuw laden (`uistate.md` sectie 4, *Verversen na een wijziging*). Elke nieuwe schrijffunctie op auto-data roept `carChanges.emit(carId)` aan na de gelukte request. Geeft **`contracts`-DTO's** terug (`Car`, `TcoResponse`, …), geen UI-modellen en geen `Result`/`ApiOperation`.
- Fout = exception (niet afvangen in de repository). Uitzondering: "geen data" geeft de server altijd als 404 (slides-p1 les 2, REST-tabel: GET item 200/404), en de repository maakt daar `null` van (`getRentalTerms`, `RideRepository.getActiveRide`):
  ```kotlin
  suspend fun getRentalTerms(carId: Int): RentalTerms? = try {
      client.get("cars/$carId/rental-terms").body()
  } catch (e: ClientRequestException) {
      if (e.response.status == HttpStatusCode.NotFound) null else throw e
  }
  ```
- Query-parameters met `parameter("naam", waarde)`; `null` wordt niet meegestuurd. `Instant` gaat als ISO-8601 (`2027-01-15T10:00:00Z`), zoals de server verwacht.
- Mapping: DTO → UI-model als extension in `ui/models/` (bv. `fun Car.toCarDetail(): CarDetail`), formulier → request-DTO ook daar. De ViewModel roept de mapping aan.
- Car-mappers staan samen in `ui/models/CarMappers.kt` (één plek, gedeelde private helpers als `Car.energyType`; `Car.name` (merk + model) is publiek, ook voor schermtitels):
  | Mapper | Bijzonder |
  |---|---|
  | `Car.toCarDetail()` | `photoCount = 0` tot de foto-endpoints gebruikt worden (TODO) |
  | `RentalTerms.toRentalTermsDetail()` | geen `returnLocation` = inleveren op het ophaaladres |
  | `MyCarResponse.toMyCarItem()` | auto + voorwaarden (of `null`) |
  | `CarMapResponse.toCarListItem(fromLatitude, fromLongitude)` | `null` zonder prijs (geen voorwaarden) of zonder locatie; afstand met `distanceKm()` (`ui/util/Distance.kt`). Gebruik `mapNotNull` |
  | `TcoResponse.toTcoDetail()` | `perKm = annualTotal / annualKm` (de app vraagt alleen > 0 km) |
  | `FuelCostResponse.toFuelCostDetail()` | alleen bedragen; het label van de prijs komt van `energyType.drive.priceLabel` |
  | `CarImportForm.toCarImportRequest()` | capaciteit in het veld van de gekozen aandrijving |
  | `Car.toCarDetailsForm(decimalSeparator)` | separator komt van het scherm (`stringResource(Res.string.decimal_separator)` → `parametersOf`, zie `uistate.md` sectie 3), nooit `getString` in de ViewModel; alleen invoervelden (geen locatie/foto's, zie `uistate.md` sectie 6) |
  | `CarDetailsForm.toCarChangeRequest(original: Car)` | alleen gewijzigde velden (`null` = ongewijzigd); eerst `errors(original).none`, anders wordt een onleesbaar getal stil `null` |
  | `CarDetailsForm.hasChanges(original: Car)` | `toCarChangeRequest` is niet leeg; zonder wijziging geen PATCH |
- Getallen uit een invoerveld lezen: `String.toDecimalOrNull()` (`ui/util/Formatting.kt`, komma of punt), niet zelf `toDouble()`.

## 3. Fouten: één route
1. `expectSuccess = true` in `createApiClient`: elke niet-2xx-response gooit een Ktor-`ResponseException` (`ClientRequestException` 4xx, `ServerResponseException` 5xx). Zonder die vlag gooit Ktor niets en mislukt pas `body()` (Ktor-docs *Response validation*).
2. Geen verbinding / server uit: `kotlinx.io.IOException` (ook `ConnectTimeoutException`).
3. Server antwoordt te traag: `HttpRequestTimeoutException` of `SocketTimeoutException` (beide een `IOException`, dus vóór `IOException` in de `when`).
4. `Loader.load()` en `submit()` vangen alles en roepen `errorMessage(e, …)` aan; het resultaat is een `StringResource`.

Generieke teksten (`errorMessage` in `ui/viewmodels/ErrorMessage.kt`):

| Fout | String-key |
|---|---|
| 400 | `error_invalid_input` |
| 401 | `error_unauthorized` (en de client wist `Session`, sectie 1) |
| 403 | `error_forbidden` |
| 404 | `error_not_found` |
| overige status (409, 422, 5xx, …) | `error_unknown` |
| `HttpRequestTimeoutException`, `SocketTimeoutException` | `error_timeout` |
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

loader.load({ message -> uiState.value = CarDetailUiState.Error(message) }, 404 to Res.string.car_detail_error_not_found) {
    uiState.value = CarDetailUiState.Success(carRepository.getCar(carId).toCarDetail(), carRepository.getRentalTerms(carId)?.toRentalTermsDetail())
}
```
- Tekst toevoegen: nieuwe key `<feature>_error_<wat>` in `values/strings.xml` én `values-en/strings.xml`. Dezelfde betekenis in meer schermen = één key (`car_error_plate_exists` bij importeren én bewerken).
- Geen eigen `when (status)` of try/catch in de ViewModel; geen generieke tekst (400/401/403/404/5xx/netwerk/timeout) opnieuw definiëren en geen eigen key met dezelfde betekenis als een `error_*`-key. Alleen een status die op dít scherm iets eigens betekent krijgt een eigen tekst: 401 bij inloggen (`auth_error_invalid_credentials`), 409 bij reserveren, afronden of verwijderen, 400/422/502 bij importeren. Werkt de generieke tekst al, dan geen override.
- Welke status een endpoint geeft: zie de `throw` in de service op de server (`server/src/services/`) en `server/src/StatusPages.kt`.

## 4. Nieuw endpoint toevoegen (stappenplan)
1. Controleer route, method, body en antwoord in `server/src/routes/` en de DTO in `contracts`. Toont het scherm een lijst met per item extra data, dan levert het lijstendpoint die mee (`/cars/mine` met voorwaarden), geen request per item (N+1: traag, en één mislukte request maakt de hele lijst een fout). Auth nodig (`requireAuthentication`)? Dan moet de gebruiker ingelogd zijn, anders 401.
2. Functie in de repository van die feature (of nieuwe `<Feature>Repository` + `singleOf` in `dependencies/<Feature>Module.kt`). Roept de server een externe dienst aan (`callExternal` in de service)? Zet `externalServiceTimeout()` in het request (sectie 1).
3. Mapping naar het UI-model in `ui/models/` als het scherm iets anders nodig heeft dan de DTO.
4. ViewModel: laden met een `Loader`, actie met `submit()`, featurespecifieke statussen als `status to Res.string.x` (`uistate.md`).
5. `.\kotlin.bat build`.

## 5. Endpoints van de car-schermen (`CarRepository`)
| Functie | Endpoint | Auth | Bijzonder |
|---|---|---|---|
| `searchCars(lat, lon, maxPrice, maxDistanceKm, startTime, endTime)` | `GET /cars/map` | nee | Locatie gaat alleen mee samen met `maxDistanceKm` (server eist alle drie samen); `startTime`/`endTime` samen, eind na start (anders 400). Afstand tot de auto rekent de app zelf uit. |
| `getCar(id)` | `GET /cars/{id}` | nee | |
| `getMyCars()` | `GET /cars/mine` | ja | `MyCarResponse`: auto + voorwaarden (`null` = nog geen voorwaarden), in één request. |
| `getRentalTerms(id)` | `GET /cars/{id}/rental-terms` | nee | 404 → `null` (zelfde afspraak als `RideRepository.getActiveRide()`) |
| `saveRentalTerms(id, RentalTermsRequest)` | `PUT /cars/{id}/rental-terms` | eigenaar | Aanmaken of vervangen; 400 = prijs, locatie of tijdvenster buiten de grenzen (`RentalTermsRequest.validate()`) |
| `deleteCar(id)` | `DELETE /cars/{id}` | eigenaar | 409 = actieve reservering of lopende rit |
| `importCar(CarImportRequest)` | `POST /cars/import` | ja | `externalServiceTimeout()` (RDW). 400 = geen Nederlands kenteken of een veld buiten de grenzen (`CarImportRequest.validate()`; app: `car_import_error_invalid`), 409 = kenteken bestaat al, 422 = RDW kent het kenteken niet of gegevens passen niet, 502 = RDW onbereikbaar |
| `updateCar(id, CarChangeRequest)` | `PATCH /cars/{id}` | eigenaar | 409 = kenteken bestaat al |
| `updateLocation(id, LocationRequest)` | `PUT /cars/{id}/location` | eigenaar | |
| `getTco(id, annualKm)` | `GET /cars/{id}/tco` | eigenaar | `externalServiceTimeout()` (Gemini); zonder `annualKm` de serverdefault; 502 = Gemini faalt, 422 = verbruik/wegenbelasting nog onbekend (`cost_error_estimate_failed`) |
| `getFuelCost(id, distanceKm)` | `GET /cars/{id}/fuel-cost` | eigenaar | als bij `getTco` |

"eigenaar" = ingelogd én eigenaar, anders 403.

## 6. Don'ts
1. Geen `HttpClient` buiten `coreModule`; geen `Session` of token in een repository.
2. Geen `Result`/`ApiOperation`/`safeApiCall` en geen try/catch in de repository (behalve status → `null`).
3. Geen statuscheck per request (`if (!status.isSuccess())`): dat doet `expectSuccess`.
4. Geen `e.message` of server-`message` tonen; altijd een `StringResource` via `errorMessage`.
5. Geen `java.*` (netwerkfout = `kotlinx.io.IOException`).
6. Geen eigen 401-afhandeling (uitloggen, navigeren) in een ViewModel of scherm: dat doen `ApiClient.kt` en `App.kt`.
