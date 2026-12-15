# Lokale opslag met Room in de app

Hoe we Room in `shared` toepassen (Android en iOS). Ingebouwd: de **laatste zoekopdracht** (filters van Home) staat in Room (`shared/src/db/`: `LastSearchEntity`, `LastSearchDao`, `AppDatabase`, `LastSearchRepository`; `dependencies/DatabaseModule.kt`); **thema en taal** staan met multiplatform-settings in `AppSettingsRepository` (sectie 1). De voorbeelden hieronder gebruiken favoriete auto's (nog niet gebouwd); de echte code is de referentie. Nieuwe tabellen of een nieuwe soort opslag: eerst een voorstel aan de gebruiker (`CLAUDE.md`). Koin: `koin.md`; UiState: `uistate.md`; API-repositories: `api.md`.

Bronnen, in volgorde van gezag. Labels zoals in de leeswijzer van `informatie/slides-p2.md`:
- *Uit de slides*: `informatie/slides-p2.md`, les 12 (dia N). **Leidend.**
- *Aanvulling (codelab, ouder)*: codelab *Persist data with Room* (developer.android.com/codelabs/basic-android-kotlin-compose-persisting-data-room). Android-only, `androidx.room` 2.x, geen Koin. Alleen voor voorbeelden die de slides niet geven; afwijkingen in sectie 6.
- *Aanvulling [Extern]*: Android-docs *Set up Room database for KMP* (developer.android.com/kotlin/multiplatform/room), Room-docs (developer.android.com/training/data-storage/room) en de Kotlin Toolchain-docs (de nieuwe naam van Amper, kotlin-toolchain.org: *KSP*, *Configuring Room*, voorbeeld `examples/room-multiplatform` @ `release/0.14`).
- *Projectkeuze*: voorstel van ons team. Nog niet bevestigd waar dat erbij staat.

## 1. Room of key-value?
*Uit de slides* (dia 5, 15, 16):
- **Room**: gestructureerde data (tabellen, rijen, queries) in een private lokale database. Abstractielaag boven SQLite, vergelijkbaar met Exposed op de server; SQL wordt tijdens de build gecontroleerd. Voor KMP: **Room 3.0**. Alternatief: SQLDelight.
- **Key-value**: losse primitieve waarden (`Boolean`, `Int`, `Long`, `Float`, `Double`, `String`) onder een sleutel, zonder schema. Voor KMP: **multiplatform-settings**, alternatief Preferences DataStore.

In deze app:

| Data | Keuze | Bron |
|---|---|---|
| Laatste zoekopdracht (filters, per toestel) | Room: één rij in `last_search` (**gebouwd**) | projectkeuze |
| Reserveringshistorie, favoriete auto's/locaties, cache van serverdata | Room | slides dia 14 |
| Thema en taal (**gebouwd**) | key-value: multiplatform-settings (`-no-arg`), precies als dia 16: `private val settings: Settings = Settings()` in `AppSettingsRepository`, keys als `const val`. `Settings` zit **niet** in Koin | slides dia 16 |
| Andere losse instelling of vlag ("uitleg al gezien") | key-value, zelfde manier | slides dia 5, 16 |
| JWT in `Session` (`//check`, les 12) | key-value, geen Room. Opslaan van een token is een beveiligingskeuze: eerst voorleggen. | projectkeuze |

- Geen Room voor één waarde; geen key-value voor een lijst objecten (geen JSON-lijst in een `String`-key).
- Room is geen eis uit `requirements.md`; de slides noemen het als toepassing voor de proftaak (dia 14).

## 2. Setup (Amper)
*Aanvulling [Extern: Kotlin Toolchain-docs *Configuring Room* en `examples/room-multiplatform` @ release/0.14; Android-docs KMP Room]*. De slides geven geen build-configuratie.

`libs.versions.toml` (versies uit het toolchain-voorbeeld; zo ingebouwd en op Android gebouwd: Room 3.0.3, sqlite-bundled 2.7.1. multiplatform-settings 1.3.0 staat er ook, `multiplatform-settings-no-arg`):
```toml
[versions]
room3 = "3.0.3"
sqlite = "2.7.1"

[libraries]
androidx-room3-runtime = { module = "androidx.room3:room3-runtime", version.ref = "room3" }
androidx-room3-compiler = { module = "androidx.room3:room3-compiler", version.ref = "room3" }
androidx-sqlite-bundled = { module = "androidx.sqlite:sqlite-bundled", version.ref = "sqlite" }
```

`shared/module.yaml` (toevoegen aan wat er al staat):
```yaml
dependencies:
  - $libs.androidx.room3.runtime: exported   # androidApp/iosApp roepen Room.databaseBuilder aan
  - $libs.androidx.sqlite.bundled

settings:
  kotlin:
    serialization: enabled
    ksp:
      processors:
        - $libs.androidx.room3.compiler
```
- Geen Gradle (`ksp(...)`, `kspAndroid`, Room-Gradle-plugin): Amper draait KSP zelf, per platform, voor elk platform uit `product.platforms`.
- Amper ondersteunt alleen KSP2; Room 3 werkt daarmee (toolchain-voorbeeld).
- **Gegenereerde code bestaat alleen per platform**, niet in `src/` (toolchain-docs *KSP*, warning). Room is daarop gebouwd: `AppDatabaseConstructor` is `expect` in `src/`, de `actual` genereert Room per platform. Verwijs in `src/` nooit naar gegenereerde klassen (`AppDatabase_Impl`).
- **Uitzondering op "geen expect/actual in `shared`"** (`CLAUDE.md`): alleen dit ene `expect object`, omdat Room het vereist en de `actual`s zelf genereert. Wij schrijven geen `actual` en geen `src@android`/`src@ios`.
- `-Xexpect-actual-classes` is **niet nodig**: zonder de vlag geeft het `expect object` alleen een Beta-waarschuwing, geen fout (gecontroleerd met de Android-build). iOS is nog niet gebouwd; faalt die op macOS, dan de vlag toevoegen via `settings.kotlin.freeCompilerArgs`.
- Schema-export: wij zetten `exportSchema = false` (slides dia 7, codelab). Willen we het schema wel bewaren (nodig voor `@AutoMigration`), dan per platform een eigen `room.schemaLocation` in `settings@android`/`settings@iosArm64`/`settings@iosSimulatorArm64` → `kotlin.ksp.processorOptions`, anders schrijven de KSP-runs tegelijk naar hetzelfde bestand (toolchain-docs *Configuring Room*).
- **Versie:** dit project draait Amper **0.15.0** (`kotlin_cli_version` in `./kotlin`); het Room-voorbeeld en de Room-pagina zijn van **0.14** (nov 2026), onze Room-setup bouwt op Android ook met 0.15.0. Op Windows bouwt `.\kotlin.bat build` iOS niet, dus iOS-fouten zie je pas op macOS (iOS-deel nog niet geverifieerd).

## 3. Stappenplan
*Uit de slides* (dia 6–7): **Entity → DAO → RoomDatabase (singleton) → repository**; architectuur `ViewModel → Repository → Dao → Room/SQLite`. Room genereert de DAO-implementatie met KSP (notities dia 6).

Mappen (projectkeuze, zo gebouwd): `shared/src/db/` (package `nl.carsharing.app.db`) voor entity, DAO, database en lokale repository (alleen common code); de platformspecifieke builder in `androidApp/src/` en `iosApp/src/`, meegegeven aan `App()` zoals `PlatformSettings` (`appflow.md`); Koin in `dependencies/`. HTTP blijft in `api/`.

### 3.1 Entity
*Uit de slides* (dia 6–7): `@Entity` = tabel, velden = kolommen, instanties = rijen; `@PrimaryKey`, `@ColumnInfo(name = …)`.
```kotlin
@Entity(tableName = "favorite_cars")
data class FavoriteCarEntity(
    @PrimaryKey val carId: Int,
    val name: String,
    @ColumnInfo(name = "price_per_hour") val pricePerHour: Double?
)
```
- Data van de server: **primaire sleutel = het server-id** (`Int`, zoals overal), zonder `autoGenerate`. Alleen lokaal bestaande rijen krijgen `@PrimaryKey(autoGenerate = true) val id: Int = 0` (codelab `Item`).
- Entities staan in `shared/src/db/`, **niet in `contracts`** (die bevat alleen `@Serializable` klassen en kent Room niet, `CLAUDE.md`). Een `contracts`-DTO wordt geen entity; map hem (sectie 3.5).
- Alleen eenvoudige types (`Int`, `Long`, `Double`, `String`, `Boolean`, enum). Voor `Instant` e.d. een `@TypeConverter` of als `Long` (epoch millis) opslaan.

### 3.2 DAO
*Uit de slides* (dia 7, notities dia 6): schrijven met `@Insert` als `suspend`, lezen met `@Query` als `Flow`. *Aanvulling [Extern: Android-docs KMP Room]*: in KMP **moet** elke DAO-functie `suspend` zijn of een `Flow` teruggeven.

Wat wij doen (`LastSearchDao`): `@Insert(onConflict = OnConflictStrategy.REPLACE)` uit de slides, met `REPLACE` omdat de tabel één rij heeft (`id = 0`) die steeds overschreven wordt. Het voorbeeld hieronder (favorieten, nog niet gebouwd) doet hetzelfde:
```kotlin
@Dao
interface FavoriteCarDao {
    @Query("SELECT * FROM favorite_cars ORDER BY name ASC")
    fun getAll(): Flow<List<FavoriteCarEntity>>

    @Query("SELECT * FROM favorite_cars WHERE carId = :carId")
    fun get(carId: Int): Flow<FavoriteCarEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(car: FavoriteCarEntity)

    @Query("DELETE FROM favorite_cars WHERE carId = :carId")
    suspend fun delete(carId: Int)

    @Query("DELETE FROM favorite_cars")
    suspend fun deleteAll()
}
```
- `Flow<X?>` bij één rij: na een delete stuurt Room `null` (slides notities dia 12).
- `@Insert(onConflict = REPLACE)` i.p.v. `IGNORE` (codelab, slides dia 7) als een nieuwere versie de oude moet overschrijven (één rij, of data met een server-id). *Aanvulling [Extern: Room-docs]*: `@Upsert` kan ook (werkt een bestaande rij bij i.p.v. delete + insert); alleen een optie, wij volgen de slides.
- Meerdere schrijfacties die samen moeten slagen (cache vervangen): `@Transaction suspend fun` in de DAO.

### 3.3 RoomDatabase met een builder per platform
*Uit de slides* (dia 6–7): `@Database(entities = […], version = 1, exportSchema = false)` en `abstract class … : RoomDatabase()` met een functie per DAO. *Aanvulling [Extern: Android-docs KMP Room; toolchain-voorbeeld]*: in KMP komen daar `@ConstructedBy` en een platformspecifieke builder bij.

`shared/src/db/AppDatabase.kt` (common):
```kotlin
@Database(entities = [FavoriteCarEntity::class], version = 1, exportSchema = false)
@ConstructedBy(AppDatabaseConstructor::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun favoriteCarDao(): FavoriteCarDao
}

// Room generates the actual per platform
@Suppress("KotlinNoActualForExpect")
expect object AppDatabaseConstructor : RoomDatabaseConstructor<AppDatabase> {
    override fun initialize(): AppDatabase
}

const val DATABASE_NAME = "carsharing.db"

fun createDatabase(builder: RoomDatabase.Builder<AppDatabase>): AppDatabase =
    builder.setDriver(BundledSQLiteDriver()).build()
```

`androidApp/src/AndroidDatabase.kt`:
```kotlin
fun androidDatabaseBuilder(context: Context): RoomDatabase.Builder<AppDatabase> {
    val appContext = context.applicationContext
    return Room.databaseBuilder<AppDatabase>(context = appContext, name = appContext.getDatabasePath(DATABASE_NAME).absolutePath)
}
```
`MainActivity.kt`: `setContent { App(AndroidPlatformSettings, androidDatabaseBuilder(this)) }`.

`iosApp/src/IosDatabase.kt`:
```kotlin
fun iosDatabaseBuilder(): RoomDatabase.Builder<AppDatabase> =
    Room.databaseBuilder<AppDatabase>(name = documentDirectory() + "/$DATABASE_NAME")

@OptIn(ExperimentalForeignApi::class)
private fun documentDirectory(): String {
    val directory = NSFileManager.defaultManager.URLForDirectory(
        directory = NSDocumentDirectory,
        inDomain = NSUserDomainMask,
        appropriateForURL = null,
        create = false,
        error = null,
    )
    return requireNotNull(directory?.path)
}
```
`main.kt`: `ComposeUIViewController { App(IosPlatformSettings, iosDatabaseBuilder()) }`.

- Alleen de builder is platformspecifiek (bestandspad; Android heeft een `Context` nodig). De rest (driver, `build()`) staat één keer in `shared/src/` (Android-docs KMP Room).
- `BundledSQLiteDriver`: dezelfde SQLite op Android en iOS, geen linker-optie nodig (de iOS-`NativeSQLiteDriver` vraagt `-lsqlite3`). Geen `setQueryCoroutineContext`: zonder context gebruikt Room al `Dispatchers.IO` (Android-docs KMP Room).
- Waarom een parameter van `App()` (projectkeuze, voorstel): `shared` heeft alleen common code (`CLAUDE.md`), en Koin start in `App()` zonder `koin-android` (`koin.md`), dus er is geen `androidContext()`. De startmodule heeft de `Context` al en geeft de builder mee, zoals `PlatformSettings` (`appflow.md`). Een aparte parameter en geen member van `PlatformSettings`: `AndroidPlatformSettings` is een `object` zonder `Context`. `App()` geeft de builder alleen door aan `databaseModule` (sectie 3.4), nergens anders.
- Een `Builder` maken is goedkoop; de database wordt pas in de Koin-`single` gebouwd, één keer.
- Schema gewijzigd (entity, kolom)? `version` ophogen (codelab). Zolang er geen echte gebruikers zijn mag de builder `fallbackToDestructiveMigration(…)` krijgen (alle lokale data weg); controleer de parameter (`dropAllTables`) bij invoeren, niet gecontroleerd voor Room 3.

### 3.4 Database als Koin-`single`
*Uit de slides*: de database is een singleton (dia 6, 8–9); de slides doen dat met double-checked locking (dia 8) of `by lazy` in een `AppContainer` (dia 9, 32). *Aanvulling [Projectregel]* (slides-p2 les 12): wij gebruiken Koin, dus `single { }` in een module in `dependencies/`, geen `AppContainer`, `companion object`, `@Volatile` of `synchronized`.

`dependencies/DatabaseModule.kt`:
```kotlin
fun databaseModule(builder: RoomDatabase.Builder<AppDatabase>) = module {
    single { createDatabase(builder) }
    single { get<AppDatabase>().favoriteCarDao() }
}
```
`App.kt`:
```kotlin
@Composable
fun App(platform: PlatformSettings, databaseBuilder: RoomDatabase.Builder<AppDatabase>) {
    KoinApplication(configuration = koinConfiguration { modules(appModules + databaseModule(databaseBuilder)) }) {
        AppContent()
    }
}
```
- `single { }` en niet `singleOf`: `createDatabase` en de DAO-getter zijn geen constructors (zelfde uitzondering als `createApiClient`, `koin.md`).
- De database en DAO's alleen in `databaseModule`, zoals `HttpClient` alleen in `coreModule`. Een feature-module registreert de lokale repository met `singleOf(::FavoriteCarRepository)`; de DAO komt op type.
- Een nieuwe DAO = één regel `single { get<AppDatabase>().xDao() }` erbij.

### 3.5 Repository
*Uit de slides* (notities dia 6): de repository is een architectuurpatroon, geen onderdeel van Room; ViewModels komen alleen via de repository bij de data; de repository geeft de `Flow` van de DAO door (notities dia 10).

`src/db/FavoriteCarRepository.kt`:
```kotlin
class FavoriteCarRepository(private val dao: FavoriteCarDao) {
    fun favorites(): Flow<List<FavoriteCarEntity>> = dao.getAll()
    fun favorite(carId: Int): Flow<FavoriteCarEntity?> = dao.get(carId)
    suspend fun add(car: FavoriteCarEntity) = dao.insert(car)
    suspend fun remove(carId: Int) = dao.delete(carId)
    suspend fun clear() = dao.deleteAll()
}
```
- Gewone klasse, geen interface, alleen de DAO in de constructor (projectkeuze, zoals `api.md`). *[Let op: bronnen verschillen]* De slides (notities dia 6) en de codelab gebruiken `interface ItemsRepository` + `OfflineItemsRepository`. Wij volgen `api.md`: één implementatie, dus geen interface.
- Geeft entities terug. Mapping entity ↔ UI-model als extension in `ui/models/` (bv. `FavoriteCarEntity.toFavoriteCarItem()`, `CarDetail.toFavoriteCarEntity()`), zoals DTO-mappers (`api.md` sectie 2).
- Geen try/catch: een fout is een exception, net als bij de API-repositories.

### 3.6 ViewModel en UiState
*Uit de slides* (dia 10–13): Room-`Flow` → `map` → `stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initialValue)`; scherm met `collectAsStateWithLifecycle()`. Twee patronen (dia 13):

| | Live tonen | Bewerken (werkkopie) |
|---|---|---|
| Operator | `stateIn(…)` | `first()` in `init` |
| Eigenaar van de state | Room | ViewModel |
| Declaratie | `val uiState = flow.stateIn(…)` | `field = MutableStateFlow(…)` (`uistate.md` sectie 2) |

**Live tonen** (lijst uit Room; sealed UiState zoals `uistate.md` sectie 1):
```kotlin
sealed interface FavoritesUiState {
    data object Loading : FavoritesUiState
    data class Success(val cars: List<FavoriteCarItem>) : FavoritesUiState
    data object Empty : FavoritesUiState
}

class FavoritesViewModel(private val favoriteCarRepository: FavoriteCarRepository) : ViewModel() {
    val uiState: StateFlow<FavoritesUiState> = favoriteCarRepository.favorites()
        .map { cars -> if (cars.isEmpty()) FavoritesUiState.Empty else FavoritesUiState.Success(cars.map { it.toFavoriteCarItem() }) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(TIMEOUT_MILLIS),
            initialValue = FavoritesUiState.Loading
        )

    fun onRemove(carId: Int) {
        viewModelScope.launch { favoriteCarRepository.remove(carId) }
    }

    companion object {
        private const val TIMEOUT_MILLIS = 5_000L
    }
}
```
- Hier **geen** `field = MutableStateFlow` en geen `Loader`: Room is de eigenaar en stuurt na elke schrijfactie zelf een nieuwe lijst (dia 10, 13). `onRemove` hoeft de state dus niet bij te werken. Dit is de enige uitzondering op `uistate.md` sectie 2.
- `Empty` voor een lege lijst, nooit `Success(emptyList())` (`uistate.md`). Geen `Error`: een lokale query faalt alleen bij een bug.
- `WhileSubscribed(5_000)`: een rotatie herstart de query niet, op de achtergrond stopt hij (dia 12; gastles dia 74).
- Eén waarde naast een UiState van de server (bv. een favorietknop op CarDetail): `val isFavorite: StateFlow<Boolean> = repo.favorite(carId).map { it != null }.stateIn(…, false)` als tweede property, en `submit { }` als de actie status moet tonen (`uistate.md` sectie 1).

**Bewerken** (werkkopie, dia 13): eenmalig lezen met `first()`, daarna is de ViewModel eigenaar:
```kotlin
init {
    viewModelScope.launch {
        val entity = repository.item(id).filterNotNull().first()
        uiState.value = EditUiState.Success(form = entity.toForm())
    }
}
```
Opslaan gaat via `submit { repository.update(…) }` (`uistate.md` sectie 1).

### 3.7 Registreren en scherm
Zoals `koin.md` stap 3–5: `singleOf(::FavoriteCarRepository)` en `viewModelOf(::FavoritesViewModel)` in `dependencies/<Feature>Module.kt`, module in `appModules`; scherm met `koinViewModel()` en `collectAsStateWithLifecycle()`, stateless `<Naam>Content` met `@Preview` per state.

## 4. Room naast de API (`shared/src/api/`)
De server blijft de bron van waarheid; Room bewaart wat de gebruiker op dit toestel nodig heeft. Use cases uit de slides (dia 14):

| Use case | Rol van Room | Patroon |
|---|---|---|
| Favoriete auto's/locaties | Alleen lokaal (de server kent geen favorieten) | Sectie 3: Room is de enige bron |
| Reserveringshistorie / ritten | Cache van `GET`-data | Room tonen, API verversen (hieronder) |
| Data caching in het algemeen | Cache van een lijst of detail | idem |

**Cache: Room tonen, API verversen** (projectkeuze, voorstel):
```kotlin
class RideHistoryViewModel(
    private val reservationRepository: ReservationRepository,   // api/
    private val rideCache: RideCacheRepository                    // db/
) : ViewModel() {
    val uiState: StateFlow<RideHistoryUiState> = rideCache.rides()
        .map { … }   // Empty / Success
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RideHistoryUiState.Loading)

    val refreshStatus: StateFlow<SubmitStatus>
        field = MutableStateFlow<SubmitStatus>(SubmitStatus.Idle)

    init { refresh() }

    fun refresh() {
        viewModelScope.launch {
            refreshStatus.value = SubmitStatus.Loading
            refreshStatus.value = submit {
                rideCache.replaceAll(reservationRepository.rideHistory().map { it.toRideEntity() })
            }
        }
    }
}
```
- Het scherm toont altijd wat in Room staat; een mislukte verversing toont een fouttekst (`SubmitFeedback(refreshStatus)`), maar de oude lijst blijft staan.
- `replaceAll` = `@Transaction` in de DAO (delete + insert), zodat de lijst nooit half leeg is.
- De API-repository verandert niet: alleen `HttpClient`, geeft DTO's (`api.md`). De lokale repository kent geen `HttpClient`.
- **Gebruikersdata wissen bij uitloggen**: de database is per toestel, niet per gebruiker. Bij `logout` (en een 401 die `Session` wist) moet elke cache met gebruikersdata leeg (`clear()` per lokale repository). Favorieten: wissen of per `userId` opslaan, zie open punten.
- Alleen cachen wat een scherm opnieuw toont. De laatste zoek*opdracht* (filters) staat wél in Room, alleen als er minstens één filter is (zoeken zonder filters laat de vorige rij staan) (per toestel, blijft staan bij uitloggen: geen gebruikersdata); de zoek*resultaten* niet: die laadt `HomeViewModel` opnieuw van de server (filters, tijden, locatie wisselen steeds, beschikbaarheid verandert snel).

## 5. Afwijkingen van de codelab
*Aanvulling (codelab, ouder)*. Gebruikt voor: de `ItemDao` met `suspend`-schrijven en `Flow`-lezen, `@PrimaryKey(autoGenerate = true)`, `version` ophogen bij een schemawijziging, `fallbackToDestructiveMigration`, `exportSchema = false`, de repository die de DAO doorgeeft. Wat wij anders doen:

| Codelab | Wij | Waarom |
|---|---|---|
| `androidx.room:room-runtime`/`room-ktx` 2.x, `import androidx.room.*` | `androidx.room3:room3-runtime` 3.x, `import androidx.room3.*` | Slides: Room 3.0 voor KMP (dia 5, 7) |
| `ksp("androidx.room:room-compiler")` in Gradle (oudere versies: `kapt`) | `settings.kotlin.ksp.processors` in `shared/module.yaml` | Amper, geen Gradle; Amper kent alleen KSP2 |
| `Room.databaseBuilder(context, InventoryDatabase::class.java, "item_database")` | `Room.databaseBuilder<AppDatabase>(…)` per platform + `@ConstructedBy` + `setDriver(BundledSQLiteDriver())` | KMP; `::class.java` is Java (`CLAUDE.md`: geen `java.*`) |
| `companion object` met `@Volatile` + `synchronized` (ook slides dia 8) | Koin `single { }` | Projectregel les 12; `synchronized` bestaat niet in common |
| `AppContainer`/`AppDataContainer` met `by lazy`, `InventoryApplication`, `AppViewModelProvider.Factory` | Koin-modules in `dependencies/` + `koinViewModel()` | `koin.md` |
| `interface ItemsRepository` + `OfflineItemsRepository` | Eén klasse zonder interface | `api.md` |
| `saveItem()` als `suspend` in de ViewModel, aangeroepen met `rememberCoroutineScope` in het scherm | De ViewModel start zelf (`viewModelScope.launch`/`submit`) | `uistate.md` don't 5 |
| `@Insert(onConflict = IGNORE)` | `@Insert(onConflict = REPLACE)` (`LastSearchDao`); `@Upsert` alleen als optie | Eén rij of een nieuwere serverversie moet de oude vervangen; `@Insert` zoals de slides |
| Database Inspector in Android Studio | Werkt volgens de codelab alleen met de SQLite van Android, niet met een gebundelde SQLite zoals `BundledSQLiteDriver` | Inspecteren: tijdelijk `AndroidSQLiteDriver` op Android (niet gecontroleerd) |
| Alleen Android | Ook iOS (builder in `iosApp/src`, `NSDocumentDirectory`) | KMP |

## 6. Don'ts
1. Geen Room voor één instelling of het token; geen key-value voor lijsten (sectie 1).
2. Geen Room-annotaties of Room-dependency in `contracts`; een DTO is geen entity.
3. Geen blokkerende DAO-functies: alles `suspend` of `Flow`.
4. Geen database bouwen buiten `databaseModule`: geen `companion object`/`getDatabase()`, `AppContainer`, `by lazy` of tweede `createDatabase`.
5. Geen verwijzing naar door Room gegenereerde klassen in `src/`.
6. Geen `Loader` en geen handmatige `uiState.update` na een schrijfactie op een scherm dat Room live toont: Room stuurt de nieuwe waarde zelf.
7. Geen DAO in een ViewModel; altijd via een repository. Geen DAO of database in een composable (`koinInject<AppDatabase>()`).
8. Geen `HttpClient` in een lokale repository en geen DAO in een API-repository.
9. Gebruikersdata in Room niet laten staan na uitloggen.
10. Geen `java.*` (`File`, `::class.java`): paden via `Context.getDatabasePath` (Android) en `NSFileManager` (iOS).
