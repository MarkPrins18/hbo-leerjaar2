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
- Voorbeelden: de schermen Reservation, MyReservations, ActiveRide en RideHistory hebben een ViewModel en staan in de repo als referentie. TODO: Home, CarDetail, MyCars, CarForm en CarCost gebruiken nog rememberSaveable + voorbeelddata; die omzetten volgens dit document. Tot dan zijn ze geen voorbeeld.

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
- `load(state, loading, error, merge) { request }`: met een `loading`-state wordt die eerst gezet; bij een fout wordt het `error(loadErrorFor(e))`.
- **Stille variant:** `loading = null` laat de oude state staan tijdens het laden én bij een fout (verversen als het scherm terugkomt, zoals `MyReservationsViewModel.reload()`). `merge(current, loaded)` combineert het antwoord met de state van dat moment in één `update`, zodat een lopende actie (busy, foutmelding) niet wordt overschreven. Start een actie, dan de lopende stille load annuleren: het antwoord is verouderd.
- `attempt(map) { block }`: voor acties (annuleren, afronden, aanmaken). Geeft `null` bij succes, anders de gemapte fout (`map(e)`, bv. een enum met `StringResource`); `CancellationException` wordt opnieuw gegooid. Geen kale `runCatching`.
- `attemptOrNull { block }`: resultaat of `null`, voor gegevens die alleen mooi zijn om te hebben (autonaam in S06/S09: lege naam, het scherm toont `car_unknown`). Ook hier gaat `CancellationException` door.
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
         CarFormScreen(…)                                  // koinViewModel<AddCarViewModel>()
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

## 6. `SavedStateHandle` (nog niet toegepast)
`SavedStateHandle` ≈ `rememberSaveable` voor de ViewModel: waarden overleven dat het OS de app afsluit (Dave Leeds).
- Alleen voor lange formulieren (auto toevoegen, reserveren). **Nooit** wachtwoorden of tokens (projectkeuze).
- Geen extra dependency: `koin-compose-viewmodel` 4.2.2 → `koin-core-viewmodel` → `lifecycle-viewmodel-savedstate` (api). Getest: `import androidx.lifecycle.SavedStateHandle` compileert in `shared` (2026-12-02).
- Koin levert hem zelf: zet `SavedStateHandle` als constructor-parameter en registreer gewoon met `viewModelOf(::AddCarViewModel)`. Koin maakt hem uit de `CreationExtras` van de Nav3-entry (`AndroidParametersHolder` in koin-core-viewmodel, common code). Alleen via `koinViewModel()` en alleen in de constructor gebruiken.
- Lezen/schrijven met `getMutableStateFlow` (common API van `SavedStateHandle`):
  ```kotlin
  class AddCarViewModel(
      private val carRepository: CarRepository,
      private val savedStateHandle: SavedStateHandle
  ) : ViewModel() {
      private val licensePlate = savedStateHandle.getMutableStateFlow("licensePlate", "")

      fun onLicensePlateChange(value: String) {
          licensePlate.value = value
      }
  }
  ```
  Combineer die velden met `combine(…).stateIn(viewModelScope, …)` tot de `uiState`, of schrijf bij elke wijziging zowel `uiState` als `savedStateHandle["key"]`. Kies dit bij de eerste toepassing.
- Alleen types die in een `SavedState` passen (String, Int, Boolean, …) of via `savedStateHandle.saved { }` met kotlinx.serialization.

## 7. Don'ts
1. Geen `MutableStateFlow` publiek; geen `_uiState` + `asStateFlow()`.
2. Geen `field = MutableStateFlow(Loading)` zonder type-argument bij een sealed UiState.
3. Geen `String` met tekst in `Error`; altijd `StringResource`.
4. Geen data of formuliervelden in `remember`/`rememberSaveable`; die horen in de ViewModel.
5. Geen netwerkcall vanuit een composable (`LaunchedEffect { repository… }`, `rememberCoroutineScope`); altijd via de ViewModel.
6. Geen eigen try/catch voor laden en geen `ApiOperation`-wrapper: gebruik `load()` (laden) of `attempt` (acties).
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
