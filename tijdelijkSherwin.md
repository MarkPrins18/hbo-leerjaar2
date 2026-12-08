# Tijdelijk: afstemming `Sherwin_UI_viewmodels` ↔ `feature/car-viewmodels`

Stand van 2026-12-08. Tijdelijk bestand: weghalen zodra beide branches in `main` zitten.

## Volgorde
1. `feature/car-viewmodels` (David) gaat eerst naar `main`.
2. Daarna merge je `main` in `Sherwin_UI_viewmodels` en pas je je code aan volgens de tabel hieronder.

Beide branches vertrekken van dezelfde `main` (`302be9d`) en lossen hetzelfde probleem (laden, fouten, lege lijsten) elk anders op. Zonder afspraak compileert je branch na de merge niet.

## Wat al gelijk is
- ViewModels met `field = MutableStateFlow(...)` (les 9 dia 14), geen `_uiState`/`asStateFlow()`.
- Een sealed UiState per scherm met `Loading`/`Empty`/`Error`/`Success` (eis: `requirements.md:115`).
- Foutteksten als `StringResource` (NL/EN).
- `EmptyText.kt`: jouw bestand is letterlijk overgenomen in `feature/car-viewmodels`.

## Wat je moet omzetten

| Bij jou | Wordt (na merge van `main`) |
|---|---|
| `load(state, loading, error, merge) { }` in `LoadState.kt` | `Loader(viewModelScope)`: één per blok, `loader.load({ message -> … }, 404 to Res.string.x) { … }`. Annuleert de vorige request zelf, dus geen `loadJob?.cancel()` meer. Stoppen zonder nieuwe request: `loader.cancel()`. |
| `LoadState.kt` met helpers | `LoadState.kt` is nu het type `LoadState<T>` (`Loading`/`Empty`/`Success`/`Error`) voor schermen met blokken die los laden. |
| `loadErrorFor(e)` | `errorMessage(e, *messages)` in `ui/viewmodels/ErrorMessage.kt`; feature-specifieke codes als `409 to Res.string.x`. |
| `attempt(map) { }` + enum per feature (`MyReservationsError`, …) | `submit(409 to Res.string.x) { … }` geeft een `SubmitStatus` (`Idle`/`Loading`/`Success`/`Error(StringResource)`). |
| `attemptOrNull { }` | Geen tegenhanger. Bespreken: lokaal houden of oplossen met een nullable repository-functie (zoals `CarRepository.rentalTerms()`). |
| `ApiStatusException` + `successBody()` | `expectSuccess = true` in `ApiClient.kt`: repositories doen gewoon `.body()`; fouten komen als Ktor `ResponseException` en `errorMessage()` vertaalt ze. 401 met het huidige token wist de sessie. |
| `CarRepository.getRentalTerms(): RentalTerms` | `CarRepository.rentalTerms(): RentalTerms?` (`null` bij 404). `ReservationViewModel` omzetten. |
| `CarModule.kt` met alleen `singleOf(::CarRepository)` | Die van `feature/car-viewmodels` (plus de car-ViewModels). |
| `AppModules.kt` | `listOf(coreModule, authModule, carModule, reservationModule, rideModule)` |
| `ui/components/LoadingIndicator.kt` | Weghalen: `LoadingIndicator` staat al in `LoadFeedback.kt` (anders dubbele definitie, compilefout). |
| `ErrorView(message: String, onRetry)` | `LoadError(message: StringResource, onRetry)` in `LoadFeedback.kt`. |
| `ErrorText(message: String)` | Kijken of `SubmitFeedback` (`ui/components/SubmitFeedback.kt`) volstaat; anders samen één component kiezen. |
| `SecondaryButton(enabled)` | Die van `feature/car-viewmodels` (heeft ook kleuren voor uitgeschakeld). |
| `SubmitStatus.Error(AuthError)` (stand `main`) | `SubmitStatus.Error(StringResource)`; Login/Register zijn al omgezet. |

## Bestanden met een conflict bij de merge
- `.claude/uistate.md`: neem die van `feature/car-viewmodels` als basis en voeg jouw punten (stille reload met `merge`) toe als ze nog nodig zijn. MyCars ververst bijvoorbeeld via het `carChanges`-signaal zonder spinner.
- `shared/composeResources/values/strings.xml` en `values-en/strings.xml`: beide kanten houden.
- `shared/src/App.kt`: beide routes houden.
- `ApiClient.kt`, `AuthRepository.kt`, `CarRepository.kt`, `AppModules.kt`, `CarModule.kt`, `SecondaryButton.kt`, `LoadState.kt`: zie tabel.
- `gradle/libs.versions.toml`: alleen een newline, triviaal.

## Om samen te beslissen
- `attemptOrNull` (zie tabel).
- `ErrorText` tegenover `SubmitFeedback`.
- Jouw losse velden `busyReservationId`/`actionError` in `Success` tegenover een `SubmitStatus`-veld zoals `MyCarsUiState.Success.deleteStatus`.

## Lees eerst
`.claude/uistate.md` (state, `Loader`, `SubmitStatus`, Empty) en `.claude/api.md` (repositories, `expectSuccess`, foutcodes).
