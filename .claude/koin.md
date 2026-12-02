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
fun App() {
    KoinApplication(configuration = koinConfiguration { modules(appModules) }) {
        AppContent()
    }
}
```

### Map `shared/src/dependencies/` (package `nl.carsharing.app.dependencies`)
Alle Koin-registratie staat hier, per feature één bestand:

| Bestand | Inhoud |
|---|---|
| `AppModules.kt` | `coreModule` (`HttpClient`, `Session`) en `val appModules = listOf(coreModule, authModule, …)` |
| `AuthModule.kt` | `authModule`: `AuthRepository` + `LoginViewModel` + `RegisterViewModel` |
| `<Feature>Module.kt` | `<feature>Module`: repository + ViewModels van die feature |

### Registreren: ViewModel → `viewModelOf`, al het andere → `singleOf`
- `viewModelOf(::XxxViewModel)`: altijd voor een ViewModel. Koin koppelt hem aan de ViewModelStore van de Nav3-entry.
- `singleOf(::Xxx)`: één instantie voor de hele app (repositories, `Session`).
- `singleOf`/`viewModelOf` vullen elke constructor-parameter op type in: uit de geregistreerde definities, of uit `parametersOf(...)` van `koinViewModel { }`.
- Uitzondering: `single { createApiClient(get()) }`. `createApiClient` is een functie met een default-parameter (`baseUrl`); de constructor-DSL vult elke parameter in en kent geen defaults.

### Stappenplan: nieuwe feature/scherm met ViewModel
1. **Repository** in `api/<Feature>Repository.kt`: `class <Feature>Repository(private val client: HttpClient)` met `suspend`-functies. Geen interface; geen `Session` nodig, want de `HttpClient` stuurt het token zelf mee.
2. **ViewModel** in `ui/viewmodels/<Naam>ViewModel.kt`, dependencies alleen via de constructor (slides-p2 *ViewModel in Compose*, dia 4–7). `UiState`-regel:
   - Formulier-scherm (login, auto toevoegen): `data class <Naam>UiState(…)`.
   - Scherm dat data laadt (eis `requirements-kort.md`: loading/error/empty/success):
     ```kotlin
     sealed interface <Naam>UiState {
         data object Loading : <Naam>UiState
         data class Error(val message: StringResource) : <Naam>UiState
         data object Empty : <Naam>UiState
         data class Success(val cars: List<CarListItem>) : <Naam>UiState
     }
     ```
   - State altijd zo, werk in `viewModelScope.launch`:
     ```kotlin
     private val _uiState = MutableStateFlow<<Naam>UiState>(<Naam>UiState.Loading)
     val uiState: StateFlow<<Naam>UiState> = _uiState.asStateFlow()
     ```
     Zonder het type tussen `<>` wordt de flow `MutableStateFlow<Loading>` en kun je later geen `Success`/`Error` toewijzen. Bij een formulier (`data class`) is het type niet nodig.
   - Foutmeldingen:
     - Formulieren (login/registreren): gebruik `submit { }` / `authErrorFor(status)` / `AuthError` uit `ui/viewmodels/SubmitStatus.kt`.
     - Laadschermen: zet een eigen melding in `UiState.Error`; een algemene foutmelding-helper maken we bij het eerste laadscherm.
3. **Registreren** in `dependencies/<Feature>Module.kt`:
   ```kotlin
   val carModule = module {
       singleOf(::CarRepository)
       viewModelOf(::MyCarsViewModel)
       viewModelOf(::CarDetailViewModel)   // class CarDetailViewModel(repository: CarRepository, carId: Int)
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

val appModules = listOf(coreModule, authModule)
```
- `Session` (`api/Session.kt`) is een `StateFlow<String?>` met de JWT. Het token staat alleen in geheugen (`//check`, les 12 data persistence); bewust, opslaan komt later.
- Token via de client (`api/ApiClient.kt`): `defaultRequest` draait bij elke request, dus elke request krijgt het actuele token.
  ```kotlin
  fun createApiClient(session: Session, baseUrl: String = DEFAULT_BASE_URL): HttpClient = HttpClient {
      install(ContentNegotiation) { json(DefaultJson) }
      defaultRequest {
          url(baseUrl.trimEnd('/') + "/")
          session.token.value?.let { bearerAuth(it) }
      }
  }
  ```

**Repository** (`api/AuthRepository.kt`): gewone klasse, krijgt de `HttpClient` via de constructor.
```kotlin
class AuthRepository(private val client: HttpClient) {
    suspend fun login(email: String, password: String): String   // JWT
    suspend fun register(email: String, password: String): UserResponse
}
```
Niet-2xx → `ApiStatusException(status)`.

**ViewModel** (`ui/viewmodels/LoginViewModel.kt`): formulier, dus `data class LoginUiState(email, password, passwordVisible, status: SubmitStatus)`.
```kotlin
class LoginViewModel(
    private val authRepository: AuthRepository,
    private val session: Session
) : ViewModel() {
    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun onLogin() { /* viewModelScope.launch { submit { session.save(authRepository.login(…)) } } */ }
    fun onNavigated() { _uiState.update { it.copy(status = SubmitStatus.Idle) } }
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
8. Geen Compose-state (`mutableStateOf`, `@Composable`) in een ViewModel; state als `StateFlow`.
