# UiState en ViewModels in de app

Hoe een scherm in `shared` zijn state krijgt. Koin-registratie en het stappenplan: `koin.md`.

Bronnen (staan achter elke regel):
- **Dave Leeds**: gastles state management in les 11 (eigen slides, verwerkt in `informatie/slides-p2.md` onder *Les 11 – Gastles*, label *Uit de gastles*): flow-API, ViewModel per flow, ViewModel i.p.v. `remember`, `SavedStateHandle` ≈ `rememberSaveable`, UI-state als sealed type (`MatchUiState`).
- **Slides**: `informatie/slides-p2.md` (les X dia Y).
- **Requirements**: `informatie/requirements-kort.md`.
- **Projectkeuze**: besluit van ons team.

## 1. Vormen van UiState

### Scherm dat data laadt → sealed interface
Per scherm een eigen type (Dave Leeds `MatchUiState`; slides les 11 dia 16–17):
```kotlin
sealed interface MyCarsUiState {
    data object Loading : MyCarsUiState
    data class Success(val cars: List<MyCarItem>) : MyCarsUiState
    data object Empty : MyCarsUiState
    data class Error(val message: StringResource) : MyCarsUiState
}
```
- `Success` bevat precies wat het scherm toont, liefst UI-modellen uit `ui/models/` (Dave Leeds; projectkeuze).
- **Een lijst die leeg kan zijn krijgt een expliciet `Empty`** (requirements.md: loading / success / error / empty). De ViewModel zet `Empty` als de (gefilterde) lijst leeg is, nooit `Success(emptyList())`; het scherm toont het met `EmptyText` (`ui/components/EmptyText.kt`, overgenomen uit Sherwins branch). Geldt voor een heel scherm (`MyCarsUiState.Empty`) en een blok (`LoadState.Empty` op Home). Eén object (CarDetail, EditCar, CarCost) is nooit leeg: niet gevonden = 404 → `Error`.
- `Error` krijgt een `StringResource`, geen `String`: geen hardcoded tekst, werkt in NL en EN (projectkeuze; `CLAUDE.md`). Slides les 11 dia 17 gebruiken `exception.message`; dat doen wij niet.
- Het scherm kiest met `when` (uit `MyCarsScreen.kt`; `LoadingIndicator`/`LoadError` staan in `ui/components/LoadFeedback.kt`, `onRetry` = `viewModel::refresh`):
  ```kotlin
  when (uiState) {
      MyCarsUiState.Loading -> LoadingIndicator(bodyModifier)
      is MyCarsUiState.Error -> LoadError(uiState.message, onRetry, bodyModifier)
      MyCarsUiState.Empty -> NoCars(onAddCarClick, bodyModifier)      // EmptyText + [Auto toevoegen]
      is MyCarsUiState.Success -> MyCarsList(uiState.cars, …)
  }
  ```
- Titel van de `ScreenScaffold` hangt van de data af (CarDetail): in Loading/Error een vaste tekst (`detail_car`).

### Formulier → data class met `status`
Login, registreren, auto toevoegen, reserveren: één `data class` met de velden en een `SubmitStatus` (projectkeuze; slides les 10 dia 9 `GameUiState`, dia 20 `OrderUiState`):
```kotlin
data class LoginUiState(
    val form: LoginForm = LoginForm(),          // alleen invoer, ui/models/AccountForm.kt
    val status: SubmitStatus = SubmitStatus.Idle
) { val canSubmit: Boolean get() = form.isComplete && status != SubmitStatus.Loading }
```
- Het formulier is een eigen `data class` in `ui/models/` (`CarForm.kt`, `AccountForm.kt`), met `errors()`/`isComplete` in `CarFormValidation.kt` en de mapping naar een request in `CarMappers.kt` (`components.md` *Veldfouten*). De ViewModel heeft één `onFormChange(form)`; het scherm roept hem aan met `form.copy(veld = …)`. Meer formulieren op één scherm (dialogen van Account): één `on<Formulier>FormChange` per formulier.
- Wachtwoord tonen/verbergen is visuele state: `PasswordField` houdt die zelf bij (`rememberSaveable`), niet in de UiState.
`SubmitStatus` + `submit()` staan in `ui/viewmodels/SubmitStatus.kt`; voor elke actie (inloggen, opslaan, verwijderen, importeren), ook op een laadscherm (bv. `deleteStatus` in `Success`):
```kotlin
sealed interface SubmitStatus {
    data object Idle : SubmitStatus
    data object Loading : SubmitStatus
    data object Success : SubmitStatus
    data class Error(val message: StringResource) : SubmitStatus
}

fun onSave() {
    uiState.update { it.copy(status = SubmitStatus.Loading) }
    viewModelScope.launch {
        val status = submit(409 to Res.string.car_error_plate_exists) {
            carRepository.updateCar(carId, form.toCarChangeRequest())
        }
        uiState.update { it.copy(status = status) }
    }
}
```
- **Naam van het statusveld:** `status` voor de ene verzendactie van een formulier (inloggen, opslaan, reserveren; ook in `Success` van een laad-dan-formulier-scherm). Elke andere actie krijgt `<actie>Status`, genoemd naar de actie: `deleteStatus` (MyCars), `finishStatus` en `routeStatus` (ActiveRide), `locationStatus` (EditCar, locatie instellen). Delen meer acties één status en één foutdialoog (MyReservations: annuleren, rit starten, route), dan `actionStatus` met `busyReservationId` (projectkeuze).
- **Lege staat heet altijd `Empty`** (ook `ActiveRideUiState.Empty`: geen lopende rit); UI-modellen voor één ding heten `<X>Detail` (enkelvoud: `CarDetail`, `RentalTermsDetail`, `ActiveRideDetail`).
- `submit(vararg status to tekst) { }` geeft `Success`, of `Error(errorMessage(e, …))`: dezelfde fouttekst als `Loader.load()` (één fouttype: `StringResource`; generiek + featurespecifiek, zie `api.md` sectie 3).
- Veld wijzigen → `status = it.status.clearedError()` (oude foutmelding weg). Tonen: `SubmitFeedback(status)` (spinner of fouttekst).

**Eenmalig gevolg (navigeren na succes), één patroon** (projectkeuze; `koin.md` stap 6): het scherm reageert in `LaunchedEffect` op de trigger en zet hem terug met `onNavigated()`, zodat het na rotatie/recompositie niet opnieuw afgaat. Geen `Channel`/`SharedFlow` voor events en geen losse `saved: Boolean`.
- Zonder resultaat (inloggen, opslaan): trigger = `status == SubmitStatus.Success`; `onNavigated()` zet `status = Idle` (`koin.md` stap 6).
- Met resultaat dat de navigatie nodig heeft (id van de nieuwe auto): trigger = **het resultaat zelf**, een nullable veld in de UiState, gezet in het `submit`-blok. `onNavigated()` zet het terug op `null`. Niet `status == Success` + `createdCarId!!`: dan moeten twee velden samen kloppen en verbergt `!!` dat.
```kotlin
// ViewModel
val status = submit(409 to Res.string.car_error_plate_exists) {
    val car = carRepository.importCar(form.toCarImportRequest())
    uiState.update { it.copy(createdCarId = car.id) }
}
fun onNavigated() { uiState.update { it.copy(createdCarId = null, status = SubmitStatus.Idle) } }

// Screen
LaunchedEffect(uiState.createdCarId) {
    uiState.createdCarId?.let { carId ->
        onCarCreated(carId)
        viewModel.onNavigated()
    }
}
```

**Actie op een laadscherm** (bv. verwijderen op MyCars): de status zit in `Success` (`deleteStatus`), niet in een losse property, want zonder `Success` is er niets om te verwijderen. Toegepast in `MyCarsViewModel`:
- `onDeleteCar(id)`: alleen in `Success` en niet als hij al `Loading` is; `submit(409 to …)` en het resultaat in `deleteStatus`. De dialoog toont `SubmitFeedback(deleteStatus)`.
- Gelukt → de ViewModel haalt de auto lokaal uit `Success.cars` (in het `submit`-blok; laatste auto weg → `Empty`, het scherm sluit dan ook dialoog en sheet), geen `refresh()`: geen spinner, de scrollpositie blijft, en een mislukte herlaadrequest maakt van een gelukte verwijdering geen foutscherm.
- Het scherm sluit dialoog en sheet bij `Success` (`LaunchedEffect(deleteStatus)`) en zet de status terug met `onDeleted()` (zoals `onNavigated()`).
- Dialoog openen → `onDeleteDialogOpened()` (`clearedError()`). Niet bij annuleren: een request die na annuleren nog mislukt, zou zijn fout anders in de opnieuw geopende dialoog zetten. Tijdens `Loading` staan de knoppen van de dialoog uit.

### Scherm dat eerst laadt en daarna een formulier is → sealed interface met het formulier in `Success`
Bv. auto bewerken: eerst de auto ophalen, dan pas velden tonen (projectkeuze):
```kotlin
sealed interface EditCarUiState {
    data object Loading : EditCarUiState
    data class Success(
        val form: CarDetailsForm,          // alleen invoer van de gebruiker
        val original: Car,                 // zoals geladen: voor toCarChangeRequest en canSave
        val photoCount: Int = 0,           // serverdata naast het formulier
        val location: LocationResponse? = null,
        val status: SubmitStatus = SubmitStatus.Idle
    ) : EditCarUiState {
        val errors: CarDetailsErrors = form.errors(original)   // per veld, components.md *Veldfouten*
        val canSave: Boolean get() = errors.none && form.hasChanges(original) && status != SubmitStatus.Loading
    }
    data class Error(val message: StringResource) : EditCarUiState
}
```
- Wanneer: het formulier kan pas getoond worden na een request (bestaande gegevens bewerken). Begint het formulier leeg, dan de `data class` hierboven. Toegepast in `EditCarViewModel`.
- Velden wijzigen alleen in `Success`, **één schrijfwijze in alle ViewModels**: `uiState.update { if (it is EditCarUiState.Success) it.copy(form = …) else it }`. Geen eigen helper (`updateSuccess`) per ViewModel: het patroon is kort, zichtbaar en hetzelfde overal (projectkeuze).
- Knop alleen aan als het formulier te versturen is (`canSave`/`canSubmit` als property op de UiState, zoals `LoginUiState.canSubmit`); de ViewModel controleert hem ook vóór `submit`. Bij bewerken ook: minstens één wijziging (`hasChanges`), anders stuurt [Opslaan] een PATCH met alleen `null` en navigeert hij weg alsof er iets is opgeslagen. Het scherm navigeert op `(uiState as? Success)?.status == SubmitStatus.Success`.
- `Error` is de laadfout; een fout bij opslaan zit in `status`.

### Scherm met blokken die los laden → data class met een `LoadState<T>` per blok
Bv. kosten (S13): de auto, de TCO en de verbruikskosten laden elk apart, zodat een trage of mislukte berekening (Gemini, 502) de rest niet verbergt (projectkeuze). Toegepast in `CarCostViewModel` en `HomeViewModel` (invoer + één resultaatblok):
```kotlin
data class CarCostUiState(
    val annualKm: String,                              // invoer, uit SavedStateHandle
    val distanceKm: String,
    val car: LoadState<CarDetail> = LoadState.Loading,
    val tco: LoadState<TcoDetail>? = null,             // null = nog niet berekend
    val fuelCost: LoadState<FuelCostDetail>? = null
) { val canCalculateTco: Boolean get() = annualKm.toKmOrNull() != null }

private val tcoLoader = Loader(viewModelScope)

fun onCalculateTco() {
    val annualKm = uiState.value.annualKm.toKmOrNull() ?: return
    uiState.update { it.copy(tco = LoadState.Loading) }
    tcoLoader.load({ message -> uiState.update { it.copy(tco = LoadState.Error(message)) } }, *ESTIMATE_ERRORS) {   // 422 en 502
        val tco = carRepository.getTco(carId, annualKm).toTcoDetail()
        uiState.update { it.copy(tco = LoadState.Success(tco)) }
    }
}

fun onAnnualKmChange(annualKm: String) {
    savedStateHandle[ANNUAL_KM] = annualKm
    tcoLoader.cancel()
    uiState.update { it.copy(annualKm = annualKm, tco = null) }
}
```
- `LoadState` (`Loading`/`Success(value)`/`Empty`/`Error(StringResource)`; `Empty` alleen voor een lijst) staat in `ui/viewmodels/LoadState.kt`. Elk blok heeft zijn eigen `Loader` (sectie 4), dus opnieuw berekenen annuleert alleen de vorige request van dat blok.
- Hangen de blokken van het hoofdblok af, dan starten ze pas in het `load`-blok ná het gelukte hoofdblok: `CarCostViewModel.refresh()` laadt de auto en roept daarna `onCalculateTco()`/`onCalculateFuelCost()` aan. Bij een laadfout geen berekening.
- Een resultaat hoort bij de invoer waarmee het berekend is: invoer wijzigen zet het blok op `null` en roept `loader.cancel()` aan, zodat een lopend antwoord niet meer verschijnt.
- Scherm: het hoofdblok (hier de auto) met `LoadingIndicator`/`LoadError`; elk ander blok met `LoadStateContent(state) { … }` (`ui/components/LoadFeedback.kt`: kleine spinner of fouttekst op de plek van het resultaat).
- Ongeldige invoer gaat niet naar de server: knop uit via `canX` op de UiState (zoals `canSave`), de ViewModel controleert hem ook.
- Niet gebruiken als het scherm pas iets kan tonen na één request: dan de sealed interface hierboven.
- Lijst als blok (Home): `LoadState<List<…>>`; leeg (ook na filteren op de zoekterm) = `LoadState.Empty` (sectie 1). Begint het zoeken al in `init`, dan betekent `Empty` altijd "geen resultaten", nooit "nog niet gezocht".
- Filteren in de app (zoekterm op Home, de server kent geen tekstzoeken): in de ViewModel bij invoer en bij een nieuw resultaat, niet in de composable (die filtert anders bij elke recompositie). Het ongefilterde resultaat staat in een private property.

## 2. Declaratie: read-only naar buiten, `field` erbinnen
Publiek alleen lezen, privé schrijven (slides les 9 dia 14: explicit backing field; slides les 10 dia 4–5; docent unscramble-ktc, `voorbeelden.md`):
```kotlin
val uiState: StateFlow<LoginUiState>
    field = MutableStateFlow(LoginUiState())

val uiState: StateFlow<MyCarsUiState>
    field = MutableStateFlow<MyCarsUiState>(MyCarsUiState.Loading)
```
- In de ViewModel: `uiState.update { it.copy(…) }` of `uiState.value = MyCarsUiState.Success(…)` (het `field` is de `MutableStateFlow`). Buiten de ViewModel is het een `StateFlow`: alleen lezen.
- **Sealed: type-argument verplicht.** Zonder `<MyCarsUiState>` is het field `MutableStateFlow<MyCarsUiState.Loading>`; `uiState.value = Success(…)` geeft dan *Assignment type mismatch*. Bij een `data class` is het niet nodig.
- Geen `_uiState` + `asStateFlow()` meer: dat is de oude vorm (slides les 10 dia 9/20, les 11 dia 17); `field` doet hetzelfde met één property (slides les 9 dia 14; unscramble-ktc).
- Scherm: `val uiState by viewModel.uiState.collectAsStateWithLifecycle()` (slides les 10 dia 6).

## 3. ViewModel i.p.v. `remember`
- Data en ingevulde velden staan in de ViewModel, niet in `remember`/`rememberSaveable` van het scherm (Dave Leeds; slides les 11 dia 8: `remember { TaskApi() }` + `mutableStateOf` is "nog niet de juiste architectuur").
- `rememberSaveable` in het scherm alleen voor puur visuele state: dialoog open, uitgeklapte sectie, gekozen tab, foto-index, wachtwoord zichtbaar (in `PasswordField`) (projectkeuze).
- Geen Compose-state (`mutableStateOf`) in de ViewModel, alleen `StateFlow` (slides les 10 dia 7; `koin.md` don't 8).
- De ViewModel zet geen tekst om: geen `getString`/`stringResource`. Teksten blijven `StringResource` in de UiState en het scherm zet ze om, zodat ze meewisselen met de taal (slides les 10 dia 7: ViewModel vrij van Compose; projectkeuze). Heeft de ViewModel een taalafhankelijke waarde nodig, dan geeft het scherm die mee via `parametersOf`. Toegepast: het decimaalteken voor het formulier van `EditCarViewModel` (`koin.md` stap 5).
- ViewModels halen data uit een **repository** (`api/`, `api.md`), nooit uit `sample/`. Voorbeelddata (`shared/src/sample/`, `components.md`) is voor previews; een ViewModel gebruikt hem alleen zolang zijn feature nog niet is omgezet (`// TODO backend`).
- Omgezet naar de server (voorbeeld voor de rest): `CarDetailViewModel` (Loading/Success/Error), `MyCarsViewModel` (met `deleteStatus`), `AddCarViewModel` (formulier + `submit`) en `EditCarViewModel` (eerst laden, dan formulier, met `SavedStateHandle`) en `CarCostViewModel` (blokken met elk een `LoadState`). `HomeViewModel` (invoer + resultaat als `LoadState`, zoekterm gefilterd in de ViewModel). Ook omgezet: `ReservationViewModel` (eerst laden, dan formulier), `MyReservationsViewModel` (acties met `busyReservationId`/`actionStatus`), `ActiveRideViewModel` en `RideHistoryViewModel`; allemaal met `Loader` en `submit()` (sectie 4).

## 4. Netwerkrequests
VM zet `Loading` → repository in `viewModelScope.launch` → `Success`/`Error` (Dave Leeds; slides les 11 dia 16–17, 30). De ViewModel zet zelf `Loading` en `Success`, zoals dia 17; het starten, de try/catch, de fouttekst en het annuleren van de vorige request doet een `Loader` (projectkeuze):
```kotlin
class MyCarsViewModel(private val carRepository: CarRepository) : ViewModel() {
    val uiState: StateFlow<MyCarsUiState>
        field = MutableStateFlow<MyCarsUiState>(MyCarsUiState.Loading)

    private val loader = Loader(viewModelScope)

    init { refresh() }

    fun refresh() {
        uiState.value = MyCarsUiState.Loading
        loader.load({ message -> uiState.value = MyCarsUiState.Error(message) }) {
            val cars = carRepository.getMyCars().map { it.toMyCarItem() }
            uiState.value = MyCarsUiState.Success(cars)
        }
    }
}
```
`Loader` staat in `ui/viewmodels/Loader.kt` (KDoc met voorbeeld):
- `Loader(viewModelScope)` heeft `load(onError, vararg status to tekst) { request }` en `cancel()` (lopende request stoppen, bv. als de invoer wijzigt). `load` annuleert eerst de vorige request van díe loader, voert `request` uit in de scope en geeft bij een fout `errorMessage(e, …)` aan `onError`. Featurespecifiek: `loader.load({ … }, 404 to Res.string.car_detail_error_not_found) { … }`.
- Waarom annuleren in de `Loader`: retry, verversen na verwijderen en opnieuw zoeken kunnen starten terwijl de vorige request nog loopt; een oud antwoord mag dan geen nieuw overschrijven. In de helper kan geen ViewModel het vergeten en houdt geen ViewModel zelf een `Job` bij (projectkeuze; slides les 11 dia 27: een `Job` is een cancelbare unit of work).
- Eén `Loader` per ding dat los laadt: `loader` voor het hele scherm, of één per blok (`carLoader`/`tcoLoader`/`fuelCostLoader` in `CarCostViewModel`, `searchLoader` in `HomeViewModel`).
- **Declareer elke `Loader` boven `init { refresh() }`.** Kotlin voert properties en `init` op volgorde uit; staat de loader eronder, dan is hij in `refresh()` nog `null` (crash bij het maken van de ViewModel).
- `refresh()` geeft `Unit` en is ook de retry van het scherm (`onRetry = viewModel::refresh`).
- `CancellationException` gooit de `Loader` altijd opnieuw; daarna `catch (e: Exception)`. Netwerkfouten herkennen met `kotlinx.io.IOException`, nooit `java.io`.

Naast `LoadState` staan in `ui/viewmodels/LoadState.kt` twee helpers:
- `attemptOrNull { block }`: resultaat of `null`, voor gegevens die alleen mooi zijn om te hebben. `CancellationException` gaat door.
- `CarRepository.carsById(ids)`: haalt de unieke auto's tegelijk op (`async`); een auto die niet laadt valt weg (via `attemptOrNull`) en het scherm toont `car_unknown`. Voor de autonaam bij reserveringen en ritten (MyReservations, RideHistory): die endpoints geven alleen een `carId`.

Meerdere requests voor één scherm (auto + voorwaarden): tegelijk met `coroutineScope { async { … } }` binnen het `load`-blok; faalt er één, dan gooit `coroutineScope` die fout en gaat die naar `onError` (`CarDetailViewModel`). Liever niet per item van een lijst: dan geeft het lijstendpoint de extra data mee (`api.md` sectie 4). Uitzondering: `carsById` (hierboven), één request per unieke auto en alleen voor de auto's die getoond worden.

`uiState` binnen de klasse doorgeven werkt: daar is het de `MutableStateFlow` uit `field`.

### Verversen na een wijziging op een ander scherm
Een ViewModel verderop in een stack (of in een andere tab) leeft door en laadt niet vanzelf opnieuw: na auto toevoegen/bewerken/verwijderen toonde MyCars oude data. Daarom (projectkeuze):
- `CarRepository.carChanges` (`SharedFlow<Int>`, het auto-id) gaat af na elke gelukte schrijfactie op een auto (`importCar`, `updateCar`, `updateLocation`, `deleteCar`). Nieuwe schrijffunctie op auto-data (bv. voorwaarden opslaan, foto's) → ook `carChanges.emit(carId)`.
- Zo ook `ReservationRepository.reservationChanges` (na `createReservation`/`cancelReservation`) en `RideRepository.rideChanges` (na `startRide` en na `finishRide`; `finishRide` ook als hij mislukt, want een 409 of verloren antwoord kan de rit toch hebben afgerond).
- Elke ViewModel die auto-data toont, luistert in `init`, ná `refresh()`:
  ```kotlin
  init {
      refresh()
      viewModelScope.launch { carRepository.carChanges.collect { refresh() } }            // HomeViewModel
      // CarDetailViewModel: carRepository.carChanges.filter { it == carId }.collect { refresh() }
  }
  ```
- Gewoon `refresh()`: het scherm is niet zichtbaar als de wijziging gebeurt (die doe je op een ander scherm), dus er is geen spinner in beeld. Uitzondering: een scherm dat zelf wijzigt en zichtbaar blijft (MyCars verwijdert) werkt zijn state lokaal bij en herlaadt zonder `Loading` (`reload()` in `MyCarsViewModel` en `MyReservationsViewModel`: de lijst blijft staan, een fout alleen als er nog geen lijst is). `MyReservationsViewModel` herlaadt zo ook tijdens een eigen actie: de flows gaan pas af als de server geslaagd is, en `reload()` laat `busyReservationId`/`actionStatus` staan. Een mislukte actie (`runAction`) roept zelf `reload()` aan: de server kan dan afwijken van de lijst (409, 404, verloren antwoord), en de foutdialoog blijft.
- Toegepast: `MyCarsViewModel`, `CarDetailViewModel`, `HomeViewModel`; `MyReservationsViewModel` (`reservationChanges`, `rideChanges`, `carChanges`), `RideHistoryViewModel` (`rideChanges`, `carChanges`) en `ActiveRideViewModel` (`carChanges`, niet tijdens het afronden of met een resultaat: `refresh()` zet `Loading` en dan verschijnt S07b niet). Een formulier (`EditCarViewModel`) luistert niet: het zou de invoer van de gebruiker overschrijven.
- Waarom niet herladen bij terugkomen (lifecycle-resume in het scherm): dat laadt ook na elke tabwissel of terugkeer uit de achtergrond, met een spinner op het moment dat de gebruiker kijkt, en hangt af van hoe Nav3 de lifecycle per entry doorgeeft (bij ons met een stack per tab). Het signaal laadt alleen als er echt iets veranderd is, platformonafhankelijk. Geen replay: bij het openen laadt `init` al, dus niet dubbel. Na process death maakt Koin de ViewModels opnieuw en laden ze in `init`.

- Fouttekst: `errorMessage()` in `ui/viewmodels/ErrorMessage.kt`, dezelfde als bij `submit()`. Tabel met generieke teksten en hoe je een eigen tekst per status toevoegt: `api.md` sectie 3.
- De `HttpClient` gooit bij elke niet-2xx-status (`expectSuccess = true`); de repository vangt niets, `Loader.load()`/`submit()` vangen (projectkeuze, slides-p2 les 11 *Aanvulling*).
- Geen `ApiOperation`/`safeApiCall` (slides les 11 dia 14): projectkeuze les 11 *Aanvulling*.
- Acties (opslaan, verwijderen) gaan via `submit()` (sectie 1), niet via een `Loader`. Een actie wordt zelf niet geannuleerd; wel annuleert hij de lopende load van zijn scherm, want dat antwoord is na de actie verouderd (`loader.cancel()` in `MyReservationsViewModel.runAction` en `ActiveRideViewModel.onConfirmFinish`). Dubbel versturen voorkomt `status != SubmitStatus.Loading` in `canSubmit`/`canSave`.
- Verlopen token (401 op een request met het huidige token) en timeouts handelt de `HttpClient` af (`api.md` sectie 1); de ViewModel doet daar niets voor.
- **Focus is Android. Vóór iOS-werk: AI legt de foutafhandeling (welke exceptions Ktor/Darwin gooit) eerst opnieuw voor aan de gebruiker; niet zelf aanpassen.** (`//check` in `ErrorMessage.kt`.)

## 5. ViewModel per scherm; gedeeld alleen bij één onopgeslagen object
- Standaard: één ViewModel per scherm, via `koinViewModel()` aan de Nav3-entry gekoppeld (`rememberViewModelStoreNavEntryDecorator()` in `App.kt`; slides les 10 notities dia 12; `koin.md`).
- Gedeelde ViewModel **alleen** als meerdere schermen samen één nog-niet-opgeslagen object invullen dat pas aan het eind naar de server gaat (Dave Leeds "one per flow"; projectkeuze). Gaat er per stap al iets naar de server, dan niet: zoals `MyCars` → `CarCost` (de auto is al opgeslagen, `CarCost` krijgt de `carId`).
- Nog niet toegepast. Nodig? Recept *sharedviewmodel* uit nav3-recipes (`voorbeelden.md` → terrakok nav3-recipes, `SharedViewModelStoreNavEntryDecorator.kt` @ `3348056`): vervangt `rememberViewModelStoreNavEntryDecorator()` in `App.kt`, het scherm krijgt de ViewModel via `koinViewModel(viewModelStoreOwner = LocalSharedViewModelStoreOwner.current)`. Eerst voorleggen aan de gebruiker.

## 6. `SavedStateHandle`
`SavedStateHandle` ≈ `rememberSaveable` voor de ViewModel: waarden overleven dat het OS de app afsluit (Dave Leeds).
- Wat erin: alle invoer van de gebruiker (velden, filters, zoekterm) en resultaten van acties die al gedaan zijn. De laatst verstuurde zoekopdracht *met filters* staat niet in de handle maar in Room (per toestel, `room.md`); zoeken zonder filters slaat niets op en laat de vorige staan. De filters van de getoonde resultaten (`searchedFilters`, ook voor `refresh()` en het filterbolletje) staan wél in de handle. **Nooit** wachtwoorden, tokens of `status` (projectkeuze).
- Niet erin: data van de server: die laadt de ViewModel opnieuw in `init` (Home: `lastSearch` met `first()` uit Room lezen en opnieuw zoeken met `searchedFilters` uit de handle, of anders `lastSearch`). Een formulier-model bevat dus alleen invoervelden; serverdata die het scherm ernaast toont (foto's, locatie, het origineel) staat in `Success`, niet in het formulier (projectkeuze).
- Bewerken van geladen data (`EditCarViewModel`): de handle wordt pas geschreven bij de eerste wijziging. Bij herstel laadt de ViewModel altijd eerst van de server en neemt dan het opgeslagen formulier in plaats van het geladen formulier (`savedStateHandle.getJson(FORM) ?: car.toCarDetailsForm(…)`): de invoer van de gebruiker wint, het origineel komt vers van de server. Puur visuele state (dialoog open, foto-index, uitgeklapte filters, gekozen auto in de sheet) blijft `rememberSaveable` in het scherm.
- Geen extra dependency: `koin-compose-viewmodel` 4.2.2 → `koin-core-viewmodel` → `lifecycle-viewmodel-savedstate` (api).
- Koin levert hem zelf: zet `SavedStateHandle` als constructor-parameter en registreer met `viewModelOf(::X)`, ook samen met een `Int` uit `parametersOf(carId)` (`EditCarViewModel(carId: Int, carRepository: CarRepository, savedStateHandle: SavedStateHandle)`). Alleen via `koinViewModel()` en alleen in de constructor gebruiken.
- Gekozen schrijfwijze (toegepast in `HomeViewModel`, `AddCarViewModel`, `CarCostViewModel`; `EditCarViewModel` en `RentalTermsViewModel` lezen hem in het `load`-blok, zie hierboven): `uiState` wordt bij het maken gevuld uit de handle; elk event schrijft eerst de handle en daarna `uiState.update`:
  ```kotlin
  class CarCostViewModel(carId: Int, carRepository: CarRepository, private val savedStateHandle: SavedStateHandle) : ViewModel() {
      val uiState: StateFlow<CarCostUiState>
          field = MutableStateFlow(CarCostUiState(annualKm = savedStateHandle[ANNUAL_KM] ?: "15000", …))

      fun onAnnualKmChange(annualKm: String) {
          savedStateHandle[ANNUAL_KM] = annualKm
          uiState.update { it.copy(annualKm = annualKm) }
      }
  }
  ```
- Types: String, Int, Boolean, … direct; een `@Serializable` formulier als JSON-string met `getJson`/`setJson` uit `ui/viewmodels/SavedStateJson.kt`.

### Kaart en GPS (Home)
Bron: slides-p2 les 13 (AIP dia 6–20, 24–27) en `informatie/voorbeelden.md` → *Kaart en locatie* (stap 3–5); toegepast in `HomeScreen` + `ui/components/CarMap.kt`.
- De ViewModel kent MapLibre niet. Het scherm maakt `rememberLocationState()` en geeft alleen getallen door: `LaunchedEffect(position) { viewModel.onLocationChange(lat, lon) }`. `rememberLocationState` vraagt nooit zelf toestemming, leest alleen met toestemming en alleen zolang het scherm zichtbaar is.
- `HomeViewModel` zoekt met een vaste terugvallocatie (Breda) tot de eerste GPS-positie; daarna opnieuw zoeken zonder `Loading` (lijst/kaart blijft staan), en alleen na > 200 m verplaatsing; met een afstandsfilter na > 50 m (de server filtert op de meegestuurde positie; niet bij elke positie: die komt ongeveer elke seconde en elke nieuwe zoekopdracht breekt de vorige af). Loopt er nog een zoekopdracht, dan negeert hij nieuwe GPS-posities tot het antwoord er is (anders komt bij traag netwerk en GPS-ruis nooit een resultaat); zoeken door de gebruiker breekt wel af.
- Toestemming (AIP dia 25; developer.android.com/training/permissions/requesting): beslislogica in `decideLocationAction()` (`ui/models/LocationAccess.kt`), zonder MapLibre-types; het scherm zet `LocationPermission` om (`canRequest == false` → geblokkeerd, `shouldShowRationale` → uitleg nodig, anders "kan vragen", ook bij `canRequest == null`).
  - [Kaart]: toegestaan → kaart met stip; anders eenmalig de uitleg S01a, daarna nooit meer vanzelf (geen zeuren). [Doorgaan] → systeemvraag; [Niet nu]/wegtikken/weigeren → kaart met de vaste locatie, geen stip.
  - [Mijn locatie] (zelf gevraagd): toegestaan → centreren (zonder positie of met GPS uit: `retry()`); geblokkeerd → S01b met [Instellingen] (`rememberSystemSettingsLauncher().openApplicationSettings()`); uitleg nooit gezien of Android adviseert hem → S01a, dan vragen; anders direct `requestPermission()`.
  - Eerst vragen, dan het antwoord lezen: het scherm onthoudt (`rememberSaveable`) dat het op een antwoord wacht. Wordt de permissie daarna geblokkeerd (`NotGranted(canRequest = false)`: het systeem vroeg niet of vraagt niet meer), dan S01b; toegestaan → dialogen dicht; eerste weigering (rationale) → niets extra.
  - Onthouden in `AppSettingsRepository` (ook na herstart, via `HomeViewModel.onLocationRationaleAnswered()`): alleen `locationRationaleHandled`. Bewust géén "al eens gevraagd"-vlag: die veroudert (verlopen "Alleen deze keer", automatisch intrekken door Android, systeemvraag weggetikt) en toont dan S01b terwijl het systeem nog wel zou vragen. MapLibre 0.21.0 houdt een weigering daarom ook alleen in het geheugen bij (commentaar in `AndroidLocationPermissionRequester`).
  - Terug uit de instellingen pakt MapLibre zelf op (leest de permissie opnieuw bij resume). GPS uit (`status` Unavailable): korte melding op de kaart.
- Lijst en kaart tonen hetzelfde `uiState.cars` (geen extra request); [Kaart]/[Lijst] is visuele state (`rememberSaveable`).
- Op de kaart blijft `CarMap` staan tijdens opnieuw zoeken (kleine spinner erover) en bij geen resultaten (tekst erboven, kaart leeg); alleen bij een fout wijkt hij voor `LoadError`. Zo laden de tegels niet opnieuw en springt de camera niet terug. De filters nemen op de kaart hoogstens de helft van de hoogte in (scrollbaar, voor landscape) en klappen dicht na [Zoeken].
- `CarMap` is stateless (auto's, eigen positie, `locationUnavailable`, `onCarClick`, `onMyLocationClick`: alleen aangeroepen zonder positie of bij `locationUnavailable`, anders centreert hij zelf); in een `@Preview` tekent hij een grijs vlak (MapLibre heeft geen preview-renderer). Camera past zich alleen aan bij andere auto's of de eerste eigen positie, niet bij elke recompositie.

## 7. Don'ts
1. Geen `MutableStateFlow` publiek; geen `_uiState` + `asStateFlow()`.
2. Geen `field = MutableStateFlow(Loading)` zonder type-argument bij een sealed UiState.
3. Geen `String` met tekst in `Error`; altijd `StringResource`.
4. Geen data of formuliervelden in `remember`/`rememberSaveable`; die horen in de ViewModel.
5. Geen netwerkcall vanuit een composable (`LaunchedEffect { repository… }`, `rememberCoroutineScope`); altijd via de ViewModel.
6. Geen eigen try/catch, `Job`/`cancel()` (wel `loader.cancel()`) of `when (status)` in de ViewModel en geen `ApiOperation`-wrapper: gebruik `Loader.load()`/`submit()` met `status to tekst`.
7. Geen `java.io` (wel `kotlinx.io.IOException`); geen `CancellationException` opslokken (eerst opnieuw gooien, dan `catch (e: Exception)`).
8. Geen wachtwoord of token in `SavedStateHandle`.
9. Geen gedeelde ViewModel als er per stap al iets naar de server gaat.
10. Geen `getString`/`stringResource` in de ViewModel; geen `Success(emptyList())` (lege lijst = `Empty`).

## 8. Checklist: nieuw scherm met UiState
- [ ] Laadt data → `sealed interface <Naam>UiState` (Loading, Success, Error(StringResource), en `Empty` als de lijst leeg kan zijn); formulier → `data class` met `status`; eerst laden, dan formulier → `Success(form, status)`.
- [ ] `val uiState: StateFlow<…>` + `field = MutableStateFlow<…>(…)`.
- [ ] Data uit een repository (`api.md`), niet uit `sample/`.
- [ ] Toont auto-data → in `init` luisteren naar `carRepository.carChanges`; reserveringen of ritten → ook `reservationChanges`/`rideChanges` (sectie 4, *Verversen na een wijziging*).
- [ ] Laden met een `Loader` boven `init` en `refresh()` volgens sectie 4; acties met `submit { }`; eigen tekst per status als `409 to Res.string.x`; navigeren na succes via `status == Success` (of het resultaat zelf, zoals `createdCarId`) + `onNavigated()`.
- [ ] Foutteksten: generieke `error_*` bestaan al; alleen featurespecifieke `<feature>_error_*` toevoegen in `values/` én `values-en/`.
- [ ] Scherm: `collectAsStateWithLifecycle()` en `when (uiState)`; alleen visuele state in `rememberSaveable`.
- [ ] Stateless `<Naam>Content` met een `@Preview` per state.
- [ ] ViewModel geregistreerd volgens `koin.md`; deelt hij een flow, dan sectie 5.
