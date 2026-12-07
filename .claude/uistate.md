# UiState en ViewModels in de app

Hoe een scherm in `shared` zijn state krijgt. Koin-registratie en het stappenplan: `koin.md`.

Bronnen (staan achter elke regel):
- **Dave Leeds**: gastles state management in les 11 (eigen slides, niet beschikbaar; punten via de gebruiker): flow-API, ViewModel per flow, ViewModel i.p.v. `remember`, read-only `StateFlow` met `field`, `SavedStateHandle` ≈ `rememberSaveable`, UI-state als sealed type (`MatchUiState`).
- **Slides**: `informatie/slides-p2.md` (les X dia Y).
- **Requirements**: `informatie/requirements-kort.md`.
- **Projectkeuze**: besluit van ons team.

## 1. Drie vormen UiState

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
- `Empty` alleen bij lijsten (requirements: loading/error/empty/success; zit niet in Dave's voorbeeld).
- `Error` krijgt een `StringResource`, geen `String`: geen hardcoded tekst, werkt in NL en EN (projectkeuze; `CLAUDE.md`). Slides les 11 dia 17 gebruiken `exception.message`; dat doen wij niet.
- Het scherm kiest met `when`:
  ```kotlin
  when (val state = uiState) {
      MyCarsUiState.Loading -> LoadingIndicator()
      MyCarsUiState.Empty -> EmptyText()
      is MyCarsUiState.Error -> ErrorText(stringResource(state.message), onRetry = onRetry)
      is MyCarsUiState.Success -> CarList(state.cars)
  }
  ```

### Formulier → data class met `status`
Login, registreren, auto toevoegen, reserveren: één `data class` met de velden en een `SubmitStatus` (projectkeuze; slides les 10 dia 9 `GameUiState`, dia 20 `OrderUiState`):
```kotlin
data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val passwordVisible: Boolean = false,
    val status: SubmitStatus = SubmitStatus.Idle
)
```
`SubmitStatus` + `submit { }` staan in `ui/viewmodels/SubmitStatus.kt`. Navigeren na succes: `koin.md` stap 6.

### Scherm dat eerst laadt en daarna een formulier is → sealed interface met het formulier in `Success`
Bv. auto bewerken: eerst de auto ophalen, dan pas velden tonen (projectkeuze):
```kotlin
sealed interface EditCarUiState {
    data object Loading : EditCarUiState
    data class Success(val form: CarDetailsForm, val status: SubmitStatus = SubmitStatus.Idle) : EditCarUiState
    data class Error(val message: StringResource) : EditCarUiState
}
```
- Wanneer: het formulier kan pas getoond worden na een request (bestaande gegevens bewerken). Begint het formulier leeg, dan de `data class` hierboven.
- Velden wijzigen alleen in `Success`: `uiState.update { if (it is EditCarUiState.Success) it.copy(form = …) else it }`.
- `Error` is de laadfout; een fout bij opslaan zit in `status`.

## 2. Declaratie: read-only naar buiten, `field` erbinnen
Publiek alleen lezen, privé schrijven (Dave Leeds; slides les 10 dia 4–5; docent unscramble-ktc, `voorbeelden.md`):
```kotlin
val uiState: StateFlow<LoginUiState>
    field = MutableStateFlow(LoginUiState())

val uiState: StateFlow<MyCarsUiState>
    field = MutableStateFlow<MyCarsUiState>(MyCarsUiState.Loading)
```
- In de ViewModel: `uiState.update { it.copy(…) }` of `uiState.value = MyCarsUiState.Success(…)` (het `field` is de `MutableStateFlow`). Buiten de ViewModel is het een `StateFlow`: alleen lezen.
- **Sealed: type-argument verplicht.** Zonder `<MyCarsUiState>` is het field `MutableStateFlow<MyCarsUiState.Loading>`; `uiState.value = Success(…)` geeft dan *Assignment type mismatch* (getest met de build, 2026-12-02). Bij een `data class` is het niet nodig.
- Geen `_uiState` + `asStateFlow()` meer: dat is de oude vorm (slides les 10 dia 9/20, les 11 dia 17); `field` doet hetzelfde met één property (projectkeuze, volgt Dave Leeds en unscramble-ktc).
- Scherm: `val uiState by viewModel.uiState.collectAsStateWithLifecycle()` (slides les 10 dia 6).

## 3. ViewModel i.p.v. `remember`
- Data en ingevulde velden staan in de ViewModel, niet in `remember`/`rememberSaveable` van het scherm (Dave Leeds; slides les 11 dia 8: `remember { TaskApi() }` + `mutableStateOf` is "nog niet de juiste architectuur").
- `rememberSaveable` in het scherm alleen voor puur visuele state: dialoog open, uitgeklapte sectie, gekozen tab, foto-index (projectkeuze).
- Geen Compose-state (`mutableStateOf`) in de ViewModel, alleen `StateFlow` (slides les 10 dia 7; `koin.md` don't 8).
- Home, CarDetail, MyCars, AddCar/EditCar en CarCost hebben een ViewModel met voorbeelddata (`ui/models/SampleData.kt`, geladen in `init`; nog een `data class`-UiState, de sealed vorm komt met de repository). TODO: Reservation, MyReservations, ActiveRide en RideHistory gebruiken nog rememberSaveable + voorbeelddata; tot ze zijn omgezet zijn ze geen voorbeeld.

## 4. Netwerkrequests
VM zet `Loading` → repository in `viewModelScope.launch` → `Success`/`Empty`/`Error` (Dave Leeds; slides les 11 dia 16–17, 30). Dat doet `load()`, dus één regel per request en geen try/catch in de ViewModel (projectkeuze):
```kotlin
class MyCarsViewModel(private val carRepository: CarRepository) : ViewModel() {
    val uiState: StateFlow<MyCarsUiState>
        field = MutableStateFlow<MyCarsUiState>(MyCarsUiState.Loading)

    init { refresh() }

    fun refresh() = load(uiState, MyCarsUiState.Loading, MyCarsUiState::Error) {
        val cars = carRepository.myCars()
        if (cars.isEmpty()) MyCarsUiState.Empty else MyCarsUiState.Success(cars)
    }
}
```
`uiState` binnen de klasse doorgeven werkt: daar is het de `MutableStateFlow` uit `field` (getest met de build, 2026-12-02).

`load()` en `loadErrorFor()` staan in `ui/viewmodels/LoadState.kt`:
- `load(state, loading, error) { request }` zet `loading`, voert `request` uit in `viewModelScope` en zet het resultaat, of bij een fout `error(loadErrorFor(e))`.
- `CancellationException` wordt altijd opnieuw gegooid; daarna `catch (e: Exception)`. Netwerkfouten herkennen met `kotlinx.io.IOException`, nooit `java.io`.
- `load()` geeft de `Job` terug. Kan een scherm opnieuw laden terwijl een vorige request nog loopt (retry, verversen na wijziging), bewaar de `Job` en doe `job?.cancel()` vóór de volgende `load()`, anders kan een oud antwoord een nieuw overschrijven (projectkeuze).
- `loadErrorFor(e)`:

  | Fout | String-key |
  |---|---|
  | `ApiStatusException` 401 | `load_error_unauthorized` |
  | `ApiStatusException` 404 | `load_error_not_found` |
  | `ApiStatusException` overig | `load_error_server` |
  | `IOException` (kotlinx.io, geen verbinding) | `load_error_network` |
  | andere exception | `load_error_server` |
- De repository gooit `ApiStatusException` bij een niet-2xx-status (`successBody()` in `api/AuthRepository.kt`); `load()` vangt (projectkeuze, slides-p2 les 11 *Aanvulling*).
- Geen `ApiOperation`/`safeApiCall` (slides les 11 dia 14): projectkeuze les 11 *Aanvulling*.
- Formulieren opslaan gaat via `submit { }` (sectie 1), niet via `load()`.
- **Focus is Android. Vóór iOS-werk: AI legt de foutafhandeling (welke exceptions Ktor/Darwin gooit) eerst opnieuw voor aan de gebruiker; niet zelf aanpassen.** (`//check` in `LoadState.kt`.)

## 5. ViewModel per scherm; gedeeld alleen bij één onopgeslagen object
- Standaard: één ViewModel per scherm, via `koinViewModel()` aan de Nav3-entry gekoppeld (`rememberViewModelStoreNavEntryDecorator()` in `App.kt`; slides les 10 notities dia 12; `koin.md`).
- Gedeelde ViewModel **alleen** als meerdere schermen samen één nog-niet-opgeslagen object invullen dat pas aan het eind naar de server gaat (Dave Leeds "one per flow"; projectkeuze).
- Gaat er per stap al iets naar de server, dan niet. Zoals nu `EditCar` → `CarCost`: de auto is al opgeslagen en `CarCost` krijgt de `carId`, dus elk scherm zijn eigen ViewModel.
- TODO: nog niet getest in onze app; bij eerste toepassing samen met de gebruiker testen (vervangt de decorator in App.kt voor alle entries).
- **Hoe (nog niet toegepast):** het recept *sharedviewmodel* uit nav3-recipes (`voorbeelden.md` → terrakok nav3-recipes, `sharedUI/src/commonMain/.../sharedviewmodel/SharedViewModelStoreNavEntryDecorator.kt` @ `3348056`; zelfde code in android/nav3-recipes @ `c6e82ba`). Common code, dus Android + iOS.
  1. Kopieer `SharedViewModelStoreNavEntryDecorator.kt` (±40 regels) naar `shared/src/navigation/`. Hij geeft elke entry zijn eigen `LocalViewModelStoreOwner` en een child-entry daarnaast `LocalSharedViewModelStoreOwner` = de owner van de parent-entry.
  2. In `App.kt` vervangt hij `rememberViewModelStoreNavEntryDecorator()` (niet allebei):
     ```kotlin
     entryDecorators = listOf(
         rememberSaveableStateHolderNavEntryDecorator(),
         rememberSharedViewModelStoreNavEntryDecorator(),
     )
     ```
  3. Parent-entry krijgt een vaste content key (de standaard `"$key:${key::class}"` is `internal`), child-entry verwijst ernaar. **Illustratie:** `Route.AddCarCost`/`AddCarCostScreen` bestaan niet in onze app; alleen om de vorm te tonen.
     ```kotlin
     entry<Route.AddCar>(clazzContentKey = { it.toContentKey() }) {
         AddCarScreen(…)                                   // koinViewModel<AddCarViewModel>()
     }
     entry<Route.AddCarCost>(metadata = SharedViewModelStoreNavEntryDecorator.parent(Route.AddCar.toContentKey())) {
         AddCarCostScreen(…)
     }

     @Composable
     fun AddCarCostScreen(
         …,
         viewModel: AddCarViewModel = koinViewModel(viewModelStoreOwner = LocalSharedViewModelStoreOwner.current)
     )
     ```
     `koinViewModel` heeft een parameter `viewModelStoreOwner` (geverifieerd in de bron van koin-compose-viewmodel 4.2.2). De ViewModel verdwijnt als de parent-entry van de stack gaat.
  - Alternatief: de hele flow als één entry met de stap in de UiState. Simpeler qua navigatie, maar dan moet het scherm "terug" tussen stappen zelf afhandelen.
  - Niet `koinViewModel(viewModelStoreOwner = <owner buiten NavDisplay>)`: die ViewModel leeft dan zo lang als de app en houdt een oud formulier vast.

## 6. `SavedStateHandle`
`SavedStateHandle` ≈ `rememberSaveable` voor de ViewModel: waarden overleven dat het OS de app afsluit (Dave Leeds).
- Wat erin: alle invoer van de gebruiker (velden, filters, zoekterm) en resultaten van acties die al gedaan zijn (bv. de laatst verstuurde zoekopdracht). **Nooit** wachtwoorden, tokens of `status` (projectkeuze).
- Niet erin: data van de server (of nu voorbeelddata): die laadt de ViewModel opnieuw in `init`. Puur visuele state (dialoog open, foto-index, uitgeklapte filters, gekozen auto in de sheet) blijft `rememberSaveable` in het scherm.
- Geen extra dependency: `koin-compose-viewmodel` 4.2.2 → `koin-core-viewmodel` → `lifecycle-viewmodel-savedstate` (api).
- Koin levert hem zelf: zet `SavedStateHandle` als constructor-parameter en registreer met `viewModelOf(::X)`, ook samen met een `Int` uit `parametersOf(carId)` (`EditCarViewModel(carId: Int, savedStateHandle: SavedStateHandle)`). Alleen via `koinViewModel()` en alleen in de constructor gebruiken.
- Gekozen schrijfwijze (toegepast in `HomeViewModel`, `AddCarViewModel`, `EditCarViewModel`, `CarCostViewModel`): `uiState` wordt bij het maken gevuld uit de handle; elk event schrijft eerst de handle en daarna `uiState.update`:
  ```kotlin
  class CarCostViewModel(carId: Int, private val savedStateHandle: SavedStateHandle) : ViewModel() {
      val uiState: StateFlow<CarCostUiState>
          field = MutableStateFlow(CarCostUiState(annualKm = savedStateHandle[ANNUAL_KM] ?: "15000", …))

      fun onAnnualKmChange(annualKm: String) {
          savedStateHandle[ANNUAL_KM] = annualKm
          uiState.update { it.copy(annualKm = annualKm) }
      }
  }
  ```
- Types: String, Int, Boolean, … direct; een `@Serializable` formulier als JSON-string met `getJson`/`setJson` uit `ui/viewmodels/SavedStateJson.kt`.

## 7. Don'ts
1. Geen `MutableStateFlow` publiek; geen `_uiState` + `asStateFlow()`.
2. Geen `field = MutableStateFlow(Loading)` zonder type-argument bij een sealed UiState.
3. Geen `String` met tekst in `Error`; altijd `StringResource`.
4. Geen data of formuliervelden in `remember`/`rememberSaveable`; die horen in de ViewModel.
5. Geen netwerkcall vanuit een composable (`LaunchedEffect { repository… }`, `rememberCoroutineScope`); altijd via de ViewModel.
6. Geen eigen try/catch voor laden en geen `ApiOperation`-wrapper: gebruik `load()`.
7. Geen `java.io` (wel `kotlinx.io.IOException`); geen `CancellationException` opslokken (eerst opnieuw gooien, dan `catch (e: Exception)`).
8. Geen wachtwoord of token in `SavedStateHandle`.
9. Geen gedeelde ViewModel als er per stap al iets naar de server gaat.

## 8. Checklist: nieuw scherm met UiState
- [ ] Laadt data → `sealed interface <Naam>UiState` (Loading, Success, Error(StringResource), Empty bij lijst); formulier → `data class` met `status`; eerst laden, dan formulier → `Success(form, status)`.
- [ ] `val uiState: StateFlow<…>` + `field = MutableStateFlow<…>(…)`.
- [ ] Laden met `load(uiState, <Naam>UiState.Loading, <Naam>UiState::Error) { … }`; opslaan met `submit { }`.
- [ ] Foutteksten: `load_error_*` bestaan al; nieuwe strings in `values/` én `values-en/`.
- [ ] Scherm: `collectAsStateWithLifecycle()` en `when (uiState)`; alleen visuele state in `rememberSaveable`.
- [ ] Stateless `<Naam>Content` met een `@Preview` per state.
- [ ] ViewModel geregistreerd volgens `koin.md`; deelt hij een flow, dan sectie 5.
