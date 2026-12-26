# Koin in de app

Hoe we Koin in `shared` gebruiken: één manier, voor het hele team en voor AI-agents.
Gekozen: **Koin-DSL** (stijl B uit `voorbeelden.md` → *Koin in de app – basis*) met de **constructor-DSL** (`singleOf(::X)`, `viewModelOf(::X)`), geen annotations of compiler plugin. De server gebruikt geen DI-library.

> Bron constructor-DSL: Koin-documentatie (*Constructor DSL*), niet de slides. Waarom: minder handwerk, en een extra constructor-parameter vraagt geen aanpassing van de module.

## 1. Wat is nodig om Koin te gebruiken

### Dependencies
`shared/module.yaml` (versie `koin = "4.2.2"` in `libs.versions.toml`):
```yaml
- $libs.koin.core
- $libs.koin.compose            # KoinApplication
- $libs.koin.compose.viewmodel  # koinViewModel(), viewModelOf
```
Geen `koin-android` (en geen `startKoin`/`Application`-klasse in `androidApp`): Koin start in `App()` en werkt zo op Android én iOS.

### Starten: `KoinApplication` in `App.kt`
```kotlin
@Composable
fun App(platform: PlatformSettings, databaseBuilder: RoomDatabase.Builder<AppDatabase>) {
    KoinApplication(configuration = koinConfiguration { modules(appModules + databaseModule(databaseBuilder)) }) {
        AppContent(platform)
    }
}
```
`databaseModule` is een functie (de Room-builder komt per platform uit `androidApp`/`iosApp`), daarom niet in `appModules` (`room.md` sectie 3.4).

### Map `shared/src/dependencies/` (package `nl.carsharing.app.dependencies`)
Alle Koin-registratie staat hier, per feature één bestand:

| Bestand | Inhoud |
|---|---|
| `AppModules.kt` | `coreModule` (`HttpClient`, `Session`, `AppSettingsRepository`) en `val appModules = listOf(coreModule, authModule, …)` |
| `DatabaseModule.kt` | `databaseModule(builder)`: Room-`AppDatabase` (`single { createDatabase(builder) }`) + DAO's. `Settings` (multiplatform-settings) zit niet in Koin: `AppSettingsRepository` maakt zelf `Settings()` (slides dia 16) |
| `AuthModule.kt` | `authModule`: `AuthRepository` + `LoginViewModel` + `RegisterViewModel` |
| `CarModule.kt` | `carModule`: `CarRepository`, `LastSearchRepository` (Room) + `HomeViewModel`, `CarDetailViewModel`, `MyCarsViewModel`, `AddCarViewModel`, `EditCarViewModel`, `CarCostViewModel` |
| `<Feature>Module.kt` | `<feature>Module`: repository + ViewModels van die feature |

### Registreren: ViewModel → `viewModelOf`, al het andere → `singleOf`
- `viewModelOf(::XxxViewModel)`: altijd voor een ViewModel. Koin koppelt hem aan de ViewModelStore van de Nav3-entry.
- `singleOf(::Xxx)`: één instantie voor de hele app (repositories, `Session`).
- `singleOf`/`viewModelOf` vullen elke constructor-parameter op type in: uit de geregistreerde definities, of uit `parametersOf(...)` van `koinViewModel { }`.
- Uitzondering: `single { createApiClient(get()) }`. `createApiClient` is een functie met een default-parameter (`baseUrl`); de constructor-DSL vult elke parameter in en kent geen defaults.

### Stappenplan: nieuwe feature/scherm met ViewModel
1. **Repository** in `api/<Feature>Repository.kt`: `class <Feature>Repository(private val client: HttpClient)` met `suspend`-functies. Geen interface; geen `Session` nodig, want de `HttpClient` stuurt het token zelf mee. Details: `api.md`.
2. **ViewModel** in `ui/viewmodels/<Naam>ViewModel.kt`, dependencies alleen via de constructor (slides-p2 *ViewModel in Compose*, dia 4–7). `UiState` (vorm, declaratie met `field`, netwerkrequests, foutmeldingen): volg `.claude/uistate.md`.
3. **Registreren** in `dependencies/<Feature>Module.kt`:
   ```kotlin
   val carModule = module {
       singleOf(::CarRepository)
       viewModelOf(::MyCarsViewModel)
       viewModelOf(::CarDetailViewModel)   // class CarDetailViewModel(carId: Int, carRepository: CarRepository)
   }
   ```
4. **Toevoegen** aan `appModules` in `AppModules.kt`.
5. **Scherm** `ui/screens/<Naam>Screen.kt`: ViewModel als laatste default-parameter, `uiState` met `collectAsStateWithLifecycle()`, rendering in een stateless `<Naam>Content`:
   ```kotlin
   @Composable
   fun MyCarsScreen(
       modifier: Modifier = Modifier,
       onBack: () -> Unit = { },
       viewModel: MyCarsViewModel = koinViewModel()
   ) {
       val uiState by viewModel.uiState.collectAsStateWithLifecycle()
       MyCarsContent(uiState = uiState, onBack = onBack, modifier = modifier)
   }
   ```
   - Met route-argument: `viewModel: CarDetailViewModel = koinViewModel { parametersOf(carId) }`. `viewModelOf` vult de `Int`-parameter uit `parametersOf` (op type: twee parameters van hetzelfde type kan niet, dan `viewModel { (a: Int, b: Int) -> … }`).
   - Taalafhankelijke waarde voor de ViewModel (die zet zelf geen tekst om, `uistate.md` sectie 3): als default-parameter vóór `viewModel` en mee in `parametersOf`, zoals `EditCarScreen`:
     ```kotlin
     decimalSeparator: String = stringResource(Res.string.decimal_separator),
     viewModel: EditCarViewModel = koinViewModel { parametersOf(carId, decimalSeparator) }
     ```
   - `<Naam>Content` krijgt alleen waarden en callbacks, geen ViewModel: zo werkt `@Preview` zonder Koin.
6. **Navigeren na succes** (vast patroon): het scherm navigeert en zet daarna de status terug, zodat het na rotatie/recompositie niet opnieuw afgaat.
   ```kotlin
   LaunchedEffect(uiState.status) {
       if (uiState.status == SubmitStatus.Success) {
           onLoggedIn()
           viewModel.onNavigated()   // status → SubmitStatus.Idle
       }
   }
   ```

## 2. Koin bij de login
De hele keten, uit de echte code.

**Core** (`dependencies/AppModules.kt`): één `HttpClient` en één `Session` voor de hele app.
```kotlin
val coreModule = module {
    single { createApiClient(get()) }   // get() = Session
    singleOf(::Session)
}
```
- `appModules` (zelfde bestand) somt alle feature-modules op; zie de code voor de actuele lijst.
- `Session` (`api/Session.kt`) is een `StateFlow<String?>` met de JWT. Het token wordt ook met multiplatform-settings bewaard (`decisions.md`, *Token bewaren op het toestel*); daarom `single { Session() }` en niet `singleOf`.
- De client (`api/ApiClient.kt`, uitleg in `api.md` sectie 1) krijgt `Session`: `defaultRequest` stuurt bij elke request het actuele token mee, en een 401 op dat token wist `Session`. Code niet hierheen kopiëren; lees het bestand.

**Repository** (`api/AuthRepository.kt`): gewone klasse, krijgt de `HttpClient` via de constructor.
```kotlin
class AuthRepository(private val client: HttpClient) {
    suspend fun login(email: String, password: String): String   // JWT
    suspend fun register(email: String, password: String): UserResponse
}
```
Niet-2xx → Ktor-`ResponseException` (`expectSuccess` in de client); de ViewModel krijgt de fouttekst via `submit()`/`Loader.load()` (`api.md`).

**ViewModel** (`ui/viewmodels/LoginViewModel.kt`): formulier, dus `data class LoginUiState(email, password, passwordVisible, status: SubmitStatus)`.
```kotlin
class LoginViewModel(
    private val authRepository: AuthRepository,
    private val session: Session
) : ViewModel() {
    val uiState: StateFlow<LoginUiState>
        field = MutableStateFlow(LoginUiState())

    fun onLogin() { /* viewModelScope.launch { submit(401 to Res.string.auth_error_invalid_credentials, …) { session.save(authRepository.login(…)) } } */ }
    fun onNavigated() { uiState.update { it.copy(status = SubmitStatus.Idle) } }
}
```

**Module** (`dependencies/AuthModule.kt`):
```kotlin
val authModule = module {
    singleOf(::AuthRepository)          // HttpClient
    viewModelOf(::LoginViewModel)       // AuthRepository, Session
    viewModelOf(::RegisterViewModel)
}
```

**Scherm** (`ui/screens/LoginScreen.kt`): stateful `LoginScreen` haalt de ViewModel op en geeft waarden + callbacks door aan de stateless `LoginContent`.
```kotlin
@Composable
fun LoginScreen(
    modifier: Modifier = Modifier,
    onLoggedIn: () -> Unit = { },
    onRegisterClick: () -> Unit = { },
    viewModel: LoginViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(uiState.status) {
        if (uiState.status == SubmitStatus.Success) {
            onLoggedIn()
            viewModel.onNavigated()
        }
    }
    LoginContent(uiState = uiState, onLogin = viewModel::onLogin, /* … */ modifier = modifier)
}
```
- `App.kt` roept alleen `LoginScreen(onLoggedIn = …, onRegisterClick = …)` aan; `RegisterScreen` werkt hetzelfde (`onRegistered`).
- De preview roept `LoginContent` aan met een `LoginUiState`, zonder Koin.

## 3. Don'ts
1. Een ViewModel komt alleen via `koinViewModel()` als laatste default-parameter van het stateful Screen en gaat nooit verder dan dat Screen (niet naar Content, componenten, previews, `entry<…>` in `App.kt`; nooit zelf `XxxViewModel()`/`viewModel { }`/`remember { }`).
2. Alleen constructor-injectie: geen `KoinComponent`, `by inject()`, `get()` buiten een `module { }`.
3. ViewModel → `viewModelOf`, al het andere → `singleOf`/`single`. Geen `factory`.
4. `HttpClient` en `Session` alleen in `coreModule`.
5. Registreren alleen in `dependencies/<Feature>Module.kt` en de module toevoegen aan `appModules` (anders crash pas tijdens runtime: `NoDefinitionFoundException`).
6. Route-argumenten via `parametersOf`, niet via een setter.
7. `collectAsStateWithLifecycle()`, niet `collectAsState()`.
8. Geen Compose-state (`mutableStateOf`, `@Composable`) in een ViewModel; state als `StateFlow`. Ook geen `getString`: een taalafhankelijke waarde komt via `parametersOf` (stap 5).
