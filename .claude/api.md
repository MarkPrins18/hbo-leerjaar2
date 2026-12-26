# API-laag van de app (`shared/src/api/`)

Hoe de app met de server praat: repositories, foutafhandeling, base URL en token. Hoe een ViewModel ze gebruikt: `uistate.md` sectie 4. Registreren: `koin.md`.

Bronnen: slides-p2 les 11 (dia 4, 6, 9, 14); Ktor-docs *Response validation* (`expectSuccess`, `handleResponseExceptionWithRequest`) en *Timeout* (`HttpTimeout`); projectkeuze.

## 1. Opbouw
| Bestand | Wat |
|---|---|
| `api/ApiClient.kt` | `createApiClient(session)`: de ene `HttpClient` (Koin `single` in `coreModule`). JSON = `DefaultJson` (gelijk aan de server), base URL, token, `expectSuccess = true`, timeouts, sessie beëindigen bij een afgewezen token. `UNKNOWN_ID` voor een wijzigingssignaal zonder id. |
| `api/Session.kt` | JWT van de ingelogde gebruiker (`StateFlow<String?>`), `userId` (uit de JWT), `expiredUserId` en `nextLogins`. Bewaart het token ook in key-value-opslag (`Settings`) en leest het bij de start, dus na een herstart blijf je ingelogd; `clear()` en `expire()` wissen het, een onleesbaar token telt als niet ingelogd. |
| `api/<Feature>Repository.kt` | Eén repository per soort data (slides les 11 dia 4): `AuthRepository`, `CarRepository`, … |
| `ui/viewmodels/ErrorMessage.kt` | `errorMessage(e, …)`: de **enige** plek waar een fout tekst wordt. |
| `ui/models/` | Mapping DTO (`contracts`) ↔ UI-model (slides-p2 les 11 *Aanvulling*). |

- **Base URL:** `DEFAULT_BASE_URL` in `ApiClient.kt` (nu `localhost:8080` via `adb reverse`, zie `device-testing.md`). Paden in repositories zonder `/` vooraan: `client.get("cars/mine")`.
- **Foto's (Coil):** `AsyncImage`/`SubcomposeAsyncImage` laden met een eigen `HttpClient` van Coil (`coil-network-ktor3`), dus zonder token en zonder onze timeouts. Daarom zijn de foto-URL's publiek: `Photo.toPhotoUrl()` en `coverUrl(carId)` (`GET /cars/{id}/cover`, eerste foto; 404 = placeholder) in `ApiClient.kt`. `toPhotoUrl()` plakt `?v=<uploadedAt>` achter `Photo.url`: de server reset zijn database bij elke start, dus `/photos/{id}` wordt hergebruikt en Coil toonde anders een oude foto uit zijn cache. De cover laadt zonder disk cache: Coil cachet anders ook de 404, waardoor de eerste foto van een auto nooit verschijnt. Lijsten tonen de cover (`PhotoListRow(carId, …)`, geen request per item in de ViewModel), de carrousel de lijst uit `GET /cars/{id}/photos`.
- **Token:** `defaultRequest` zet bij elke request het actuele token uit `Session` als `Authorization: Bearer`. Een repository doet niets met tokens en krijgt geen `Session`.
- **Verlopen token (401):** het JWT verloopt na 60 min (`server/resources/application.yaml`). Geeft de server 401 op een request dat het *huidige* token meestuurde, dan roept de client `Session.expire()` aan (`HttpResponseValidator { handleResponseExceptionWithRequest { … } }` in `createApiClient`; de exception wordt daarna gewoon gegooid). `App.kt` reageert op `token == null` (`LaunchedEffect(loggedIn)`) en zet het inlogscherm met `error_unauthorized` bovenop het huidige scherm (`nav3.md` *Gedrag*). Waarom alleen bij het huidige token: login stuurt geen token (401 = verkeerd wachtwoord, blijft gewoon een fout op het loginscherm) en een oud request mag een nieuwe sessie niet beëindigen. Een ViewModel of repository doet niets met 401 (uitzondering: de foto-upload geeft er een eigen melding bij, sectie 3). Een verlopen bewaard token loopt na een herstart op dezelfde manier: de eerste 401 roept `expire()` aan.
- **Timeouts:** `HttpTimeout` met vaste waarden, omdat de engines verschillen (OkHttp leest standaard 10 s, Darwin wacht 60 s). Standaard: verbinden 10 s, socket en hele request 20 s. Endpoints waarbij de server eerst een externe dienst aanroept (RDW, Gemini) krijgen `externalServiceTimeout()` (90 s, socket én request): de server wacht tot 60 s per aanroep en antwoordt dan zelf 502; dat antwoord moet nog aankomen. Waarden staan als constanten in `ApiClient.kt`. Nieuw traag endpoint: eigen `timeout { }` in die repository-functie, niet de standaard verhogen. Foto-upload: `uploadTimeout()` (60 s, socket én request).

## 2. Repository
```kotlin
class CarRepository(private val client: HttpClient) {
    suspend fun getCar(carId: Int): Car = client.get("cars/$carId").body()

    suspend fun importCar(request: CarDto): Car = client.post("cars/import") {
        jsonBody(request)
    }.body()

    suspend fun deleteCar(carId: Int) {
        client.delete("cars/$carId")
    }
}
```
- JSON-body: `jsonBody(request)` (`ApiClient.kt`) zet het content type én de body. Niet zelf `contentType(…)` + `setBody(…)` schrijven.
- Gewone klasse, alleen `HttpClient` in de constructor, geen interface; registreren met `singleOf(::XRepository)` in de feature-module (`koin.md`).
- Alleen `suspend`-functies, één per endpoint. Uitzondering: `CarRepository.carChanges`, het signaal na een schrijfactie op een auto, zodat schermen verderop in een stack opnieuw laden (`uistate.md` sectie 4, *Verversen na een wijziging*). Elke nieuwe schrijffunctie op auto-data roept `carChanges.emit(carId)` aan na de gelukte request. `importCar` en de schrijfacties in `ReservationRepository` en `RideRepository.finish` sturen hun signaal ook bij een fout (`finally`), omdat de server toch iets veranderd kan hebben. Geeft **`contracts`-DTO's** terug (`Car`, `TcoResponse`, …), geen UI-modellen en geen `Result`/`ApiOperation`.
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
- Car-mappers staan samen in `ui/models/CarMappers.kt` (één plek, gedeelde private helpers als `Car.energyType`; `Car.name` (merk + model) is publiek, ook voor schermtitels):
  | Mapper | Bijzonder |
  |---|---|
  | `Car.toCarDetail(photos)` | `photoUrls` = absolute URL's van `GET /cars/{id}/photos` (`Photo.toPhotoUrl()`); zonder `photos` leeg (bv. `/cars/mine`: daar laadt `MyCarsViewModel.onCarOpened` ze pas als het venster opent) |
  | `RentalTerms.toRentalTermsDetail()` | geen `returnLocation` = inleveren op het ophaaladres |
  | `MyCarResponse.toMyCarItem()` | auto + voorwaarden (of `null`) + `hasLocation`; samen `RentalStatus` (te huur, geen voorwaarden, locatie ontbreekt) |
  | `CarMapResponse.toCarListItem(fromLatitude, fromLongitude)` | `null` zonder prijs (geen voorwaarden) of zonder locatie; afstand met `distanceKm()` (`ui/util/Distance.kt`). Gebruik `mapNotNull` |
  | `TcoResponse.toTcoDetail()` | `perKm = annualTotal / annualKm` (de app vraagt alleen > 0 km) |
  | `FuelCostResponse.toFuelCostDetail()` | alleen bedragen; het label van de prijs komt van `energyType.drive.priceLabel` |
  | `CarImportForm.toCarDto()` | capaciteit in het veld van de gekozen aandrijving |
  | `Car.toCarDetailsForm(decimalSeparator)` | separator komt van het scherm (`stringResource(Res.string.decimal_separator)` → `parametersOf`, zie `uistate.md` sectie 3), nooit `getString` in de ViewModel; alleen invoervelden (geen locatie/foto's, zie `uistate.md` sectie 6) |
  | `CarDetailsForm.toCarChangeDto(original: Car)` | alleen gewijzigde velden (`null` = ongewijzigd); eerst `errors(original).none`, anders wordt een onleesbaar getal stil `null` |
  | `CarDetailsForm.hasChanges(original: Car)` | `toCarChangeDto` is niet leeg; zonder wijziging geen PATCH |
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
| 401 | `error_unauthorized` (en de sessie verloopt, sectie 1); `submit()` geeft dan `Idle`, want het inlogscherm toont de melding al, tenzij de actie zelf een 401-tekst meegeeft (foto-upload) |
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
    uiState.value = CarDetailUiState.Success(carRepository.getCar(carId).toCarDetail(), carRepository.rentalTerms(carId)?.toRentalTermsDetail())
}
```
- Tekst toevoegen: nieuwe key `<feature>_error_<wat>` in `values/strings.xml` én `values-en/strings.xml`. Dezelfde betekenis in meer schermen = één key (`car_error_plate_exists` bij importeren én bewerken).
- Geen eigen `when (status)` of try/catch in de ViewModel; geen generieke tekst (401/403/404/netwerk/timeout) opnieuw definiëren.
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
| `myCars()` | `GET /cars/mine` | ja | `MyCarResponse`: auto + voorwaarden (`null` = nog geen voorwaarden) + `hasLocation`, in één request. |
| `rentalTerms(id)` | `GET /cars/{id}/rental-terms` | nee | 404 → `null` |
| `saveRentalTerms(id, request)` | `PUT /cars/{id}/rental-terms` | eigenaar | Aanmaken én wijzigen (`RentalTermsRequest`), antwoord `RentalTerms`; daarna `carChanges`. 400 = veld buiten de grenzen (`RentalTermsRequest.validate()`), 404 = auto bestaat niet |
| `deleteCar(id)` | `DELETE /cars/{id}` | eigenaar | 409 = actieve reservering of lopende rit |
| `importCar(CarDto)` | `POST /cars/import` | ja | `externalServiceTimeout()` (RDW). 400 = geen Nederlands kenteken of een veld buiten de grenzen (`CarDto.validate()`; app: `car_import_error_invalid`), 409 = kenteken bestaat al, 422 = RDW kent het kenteken niet of gegevens passen niet, 502 = RDW onbereikbaar. `carChanges` ook bij een fout (`UNKNOWN_ID`) |
| `updateCar(id, CarChangeDto)` | `PATCH /cars/{id}` | eigenaar | 409 = kenteken bestaat al |
| `updateLocation(id, lat, lon)` | `PUT /cars/{id}/location` | eigenaar | 400 = coördinaten buiten bereik. De positie leest `EditCarScreen` met MapLibre `rememberLocationState` (zoals S01); geen fix binnen 15 s → `form_location_error_unavailable` |
| `routeUrl(id)` | `GET /cars/{id}/maps` | ja | Platte tekst (Google Maps-link). 404 = geen locatie bekend (`route_error_no_location`). Openen via `OpenUrlEffect` (`LocalUriHandler`, common Compose); geen app die hem opent → `route_error_open` |
| `photos(id)` | `GET /cars/{id}/photos` | nee | `List<Photo>`; `url` is een serverpad (`/photos/{id}`) |
| `uploadPhoto(id, jpeg)` | `POST /cars/{id}/photos` | eigenaar | `submitFormWithBinaryData`, veld `photo`, `image/jpeg`; `uploadTimeout()`. 413 = groter dan 5 MB (`car_photo_error_too_large`), 415 = geen JPEG (`car_photo_error_type`), 409 = maximaal 30 foto's bereikt (`car_photo_error_maximum`), 401 = sessie verlopen, foto opnieuw maken (`car_photo_error_session`). De JPEG komt van `PlatformSettings.rememberTakePhoto` |
| `deletePhoto(carId, photoId)` | `DELETE /photos/{id}` | eigenaar | 204; de rij en het bestand. Daarna `carChanges` en `forgetCover` (de cover-URL blijft gelijk, dus uit Coils geheugencache halen). 404 = al weg, `EditCarViewModel` behandelt dat als gelukt |
| `tco(id, annualKm)` | `GET /cars/{id}/tco` | eigenaar | `externalServiceTimeout()` (Gemini); zonder `annualKm` de serverdefault; 502 = Gemini faalt, 422 = verbruik/wegenbelasting nog onbekend (`cost_error_estimate_failed`) |
| `fuelCost(id, distanceKm)` | `GET /cars/{id}/fuel-cost` | eigenaar | als bij `tco` |

"eigenaar" = ingelogd én eigenaar, anders 403.

## 6. Endpoints van het accountscherm (`AccountRepository`)
| Functie | Endpoint | Auth | Bijzonder |
|---|---|---|---|
| `me()` | `GET /users/me` | ja | |
| `changeEmail(newEmail, password)` | `PATCH /users/me/email` | ja | Geeft de `UserResponse` met het nieuwe adres. 403 = wachtwoord onjuist (`account_error_wrong_password`), 409 = adres bestaat al (`auth_error_email_taken`) |
| `changePassword(current, new)` | `PATCH /users/me/password` | ja | 204; zelfde regels als registreren. 403 = huidig wachtwoord onjuist |
| `deleteAccount(password)` | `DELETE /users/me` | ja | JSON-body met het wachtwoord. 403 = wachtwoord onjuist, 409 = actieve reservering of rit, als huurder of op een eigen auto (`account_delete_error_in_use`). Gelukt → het scherm logt uit |
| `reportProblem(ProblemReportRequest)` | `POST /problem-reports` | ja | 201 |

Een onjuist wachtwoord is bewust 403 en geen 401: bij een 401 op een request met het huidige token verloopt de sessie (sectie 1), zie `decisions.md` *Account verwijderen*.

### Inloggen, reserveringen en ritten (`AuthRepository`, `ReservationRepository`, `RideRepository`)
| Functie | Endpoint | Auth | Bijzonder |
|---|---|---|---|
| `login(email, password)` | `POST /users/login` | nee | Geeft het token terug. 401 = onjuist e-mailadres of wachtwoord |
| `register(email, password)` | `POST /users/register` | nee | 201; 409 = adres bestaat al |
| `mine()` | `GET /reservations` | ja | |
| `create(ReservationRequest)` | `POST /reservations` | ja | 201. `reservationChanges` ook bij een fout (`UNKNOWN_ID`). 400 = ongeldige periode, 403 = eigen auto, 409 = overlap, 422 = geen verhuurvoorwaarden |
| `cancel(id)` | `PATCH /reservations/{id}/cancel` | ja | `reservationChanges` ook bij een fout. 409 = niet meer te annuleren |
| `all()` | `GET /rides` | ja | |
| `active()` | `GET /rides/active` | ja | 204 → `null` |
| `start(reservationId)` | `POST /reservations/{id}/rides` | ja | 201; daarna `rideChanges`. 409 = reservering nu niet actief of er loopt al een rit |
| `finish(rideId, RideFinishRequest)` | `PATCH /rides/{id}/finish` | ja | `rideChanges` ook bij een fout (409 of verloren antwoord kan toch afgerond zijn). 409 = al afgerond |

## 7. Don'ts
1. Geen `HttpClient` buiten `coreModule`; geen `Session` of token in een repository.
2. Geen `Result`/`ApiOperation`/`safeApiCall` en geen try/catch in de repository (behalve status → `null`).
3. Geen statuscheck per request (`if (!status.isSuccess())`): dat doet `expectSuccess`.
4. Geen `e.message` of server-`message` tonen; altijd een `StringResource` via `errorMessage`.
5. Geen `java.*` (netwerkfout = `kotlinx.io.IOException`).
6. Geen eigen 401-afhandeling (uitloggen, navigeren) in een ViewModel of scherm: dat doen `ApiClient.kt` en `App.kt`.
