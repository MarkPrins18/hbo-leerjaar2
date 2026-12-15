# App-flow (Android + iOS)

Zoveel mogelijk zit in `shared`, zodat Android en iOS het delen. `androidApp` en `iosApp` bevatten alleen wat het platform verplicht. `shared` heeft alleen common code (geen `src@android`/`src@ios`, geen expect/actual): wat alleen per platform kan, implementeert de startmodule via het interface `PlatformSettings` en geeft het mee aan `App()`.

## Waar staat wat?

| Ik zoek… | Bestand |
|---|---|
| een scherm | `shared/src/ui/screens/<Naam>Screen.kt` |
| Account-scherm (S08) met zijn dialogen | `shared/src/ui/screens/AccountScreen.kt` |
| onderdelen die schermen delen (knoppen, velden, titelbalk, bottom bar) | `shared/src/ui/components/` |
| de tabs van de bottom bar | `shared/src/ui/components/BottomNavigationBar.kt` (`NavigationTab`) |
| iconen | `shared/src/ui/icons/` (`AppIcons.<Naam>`) |
| routes (welke schermen er zijn + argumenten) | `shared/src/navigation/Routes.kt` |
| welk scherm bij welke route hoort, back stacks, tab wisselen | `shared/src/App.kt` (`NavDisplay`); uitleg in `.claude/nav3.md` |
| kleuren (licht en donker) | `shared/src/ui/theme/Theme.kt` (`CarSharingPalette`, `AppColors`) |
| licht/donker kiezen | `shared/src/App.kt` (`AppContent`, via `ThemeMode`) |
| thema- en taalkeuze van de gebruiker | `shared/src/data/AppSettingsRepository.kt` (`ThemeMode`, `AppLanguage`) |
| app-taal en statusbalk-icoontjes: interface | `shared/src/ui/util/PlatformSettings.kt` (`ProvideLanguage`, `SystemBarsEffect`) |
| app-taal en statusbalk-icoontjes: per platform | `androidApp/src/AndroidPlatformSettings.kt`, `iosApp/src/IosPlatformSettings.kt` |
| lettertypen | `shared/src/ui/theme/Type.kt` |
| randdiktes en blok-stijl (`Modifier.block`) | `shared/src/ui/theme/Border.kt` |
| kleurenonderzoek (alleen previews) | `shared/src/ui/theme/Palettes.kt`, `PalettePreview.kt`, `TealStylingPreview.kt` |
| tekst in een scherm (Nederlands) | `shared/composeResources/values/strings.xml` |
| tekst in een scherm (Engels) | `shared/composeResources/values-en/strings.xml` |
| plaatje in een scherm | `shared/composeResources/drawable/` (map aanmaken bij het eerste plaatje) |
| verbinding met de server | `shared/src/api/ApiClient.kt` |
| libraries van de gedeelde code | `shared/module.yaml` |
| naam onder het app-icoon (Android) | `androidApp/res/values/strings.xml` |
| app-icoon (Android) | `androidApp/res/mipmap-anydpi-v26/` + `androidApp/res/drawable/` |
| app-icoon (iOS) | nog niet aanwezig |
| startpunt Android | `androidApp/src/MainActivity.kt` |
| startpunt iOS | `iosApp/src/iosApp.swift` → `ContentView.swift` → `main.kt` |
| http naar de lokale server toestaan (Android) | `androidApp/res/xml/network_security_config.xml` |

## Mappen in één oogopslag

```
shared/                          ← ALLES wat Android en iOS delen
├── module.yaml                  libraries + resources aanzetten
├── src/
│   ├── App.kt                   root: Koin, AppContent (thema + taal) en AppNavigation (Scaffold + NavDisplay, back stack per tab)
│   ├── api/ApiClient.kt         Ktor-client naar de server
│   ├── data/                    AppSettingsRepository (thema + taal, opgeslagen met multiplatform-settings)
│   ├── db/                      Room: AppDatabase, LastSearch (entity, DAO, repository)
│   ├── navigation/Routes.kt     routes (NavKeys) + SavedStateConfiguration
│   └── ui/
│       ├── components/          gedeelde onderdelen (ScreenScaffold, BottomNavigationBar, knoppen, …)
│       ├── icons/               AppIcons
│       ├── screens/             één bestand per scherm (HomeScreen.kt, …, AccountScreen.kt)
│       ├── theme/               Theme.kt, Type.kt, Border.kt (+ Palettes/previews)
│       └── util/                o.a. PlatformSettings.kt (interface; implementaties in androidApp/iosApp)
└── composeResources/
    ├── values/strings.xml       teksten NL (standaard)
    ├── values-en/strings.xml    teksten EN
    └── drawable/                plaatjes (nog aan te maken)

androidApp/                      ← alleen wat Android verplicht
├── module.yaml                  applicationId, minSdk
├── src/
│   ├── AndroidManifest.xml      start-activity, icoon, naam, thema, internet
│   ├── MainActivity.kt          setContent { App(AndroidPlatformSettings, androidDatabaseBuilder(this)) }
│   ├── AndroidDatabase.kt       Room-builder (pad via Context)
│   └── AndroidPlatformSettings.kt  taal (LocaleList) + statusbalk (WindowCompat)
└── res/
    ├── values/strings.xml       app_name (naam onder het icoon)
    ├── values/themes.xml        venster-thema licht
    ├── values-night/themes.xml  venster-thema donker
    ├── drawable/ + mipmap-anydpi-v26/   app-icoon
    └── xml/network_security_config.xml  http naar localhost / 10.0.2.2

iosApp/                          ← alleen wat iOS verplicht
├── module.yaml
└── src/
    ├── iosApp.swift             @main
    ├── ContentView.swift        Compose in SwiftUI
    ├── main.kt                  ComposeUIViewController { App(IosPlatformSettings, iosDatabaseBuilder()) }
    ├── IosDatabase.kt           Room-builder (pad in NSDocumentDirectory)
    └── IosPlatformSettings.kt   taal (AppleLanguages) + statusbalk (overrideUserInterfaceStyle)
```

## De flow

```
Android                                   iOS
AndroidManifest.xml (LAUNCHER)            iosApp.swift (@main)
        ↓                                         ↓
MainActivity.kt                           ContentView.swift
  setContent {                              MainKt.MainViewController()
    App(AndroidPlatformSettings,
      androidDatabaseBuilder(this)) }
        ↓                                         ↓
        └──────────────┬──────────────────  main.kt
                       ↓                      ComposeUIViewController { App(IosPlatformSettings, iosDatabaseBuilder()) }
              shared/src/App.kt  ←────────────────┘
                       ↓
              KoinApplication              appModules + databaseModule(databaseBuilder)
                       ↓
              AppContent                   ThemeMode/AppLanguage uit AppSettingsRepository
                       ↓                   platform.SystemBarsEffect, platform.ProvideLanguage
              CarSharingTheme              ui/theme/Theme.kt (+ Type.kt)
                       ↓
              AppNavigation → Scaffold
                       ↓
              NavDisplay                   stack: tabStacks[currentTab]
                       ↓                   routes: navigation/Routes.kt
              bovenste route → scherm      bv. Route.Search → HomeScreen (ui/screens/HomeScreen.kt)
               ├─ tekst:   stringResource(Res.string.x)    → composeResources/values*/strings.xml
               └─ plaatje: painterResource(Res.drawable.x) → composeResources/drawable/
```

## Stappen met code

### Android starten
1. `androidApp/src/AndroidManifest.xml`: `<activity android:name=".MainActivity">` met `action.MAIN` + `category.LAUNCHER`. Het venster krijgt `@style/Theme.CarSharing`, `@string/app_name` en `@mipmap/ic_launcher`.
2. `androidApp/module.yaml`: `namespace: nl.carsharing.app`, dus `.MainActivity` = `nl.carsharing.app.MainActivity`.
3. `androidApp/src/MainActivity.kt`: `enableEdgeToEdge()` en daarna `setContent { App(AndroidPlatformSettings, androidDatabaseBuilder(this)) }` (Room-builder uit `AndroidDatabase.kt`, `room.md` sectie 3.3).

### iOS starten
1. `iosApp/src/iosApp.swift`: `@main struct iosApp: App` → `WindowGroup { ContentView() }`.
2. `iosApp/src/ContentView.swift`: `ComposeView().ignoresSafeArea()`, die `MainKt.MainViewController()` aanroept (`MainKt` komt van de bestandsnaam `main.kt`).
3. `iosApp/src/main.kt`: `fun MainViewController() = ComposeUIViewController { App(IosPlatformSettings, iosDatabaseBuilder()) }` (Room-builder uit `IosDatabase.kt`).

### Gedeelde UI
1. `shared/src/App.kt`: `App(platform, databaseBuilder)` → `KoinApplication` met `appModules + databaseModule(databaseBuilder)` → `AppContent` → `platform.ProvideLanguage(taal) { CarSharingTheme(darkTheme) { AppNavigation(…) } }`; `AppNavigation` = `Scaffold { innerPadding -> NavDisplay(…, Modifier.padding(innerPadding)) }`.
2. Thema: `ThemeMode` uit `AppSettingsRepository` (Koin-singleton, begint op de opgeslagen keuze, anders `System`) bepaalt `darkTheme`; bij `System` via `isSystemInDarkTheme()`. `CarSharingTheme` (`ui/theme/Theme.kt`) kiest daarmee de donkere of lichte kleuren van `CarSharingPalette` (lettertypen uit `Type.kt`). `platform.SystemBarsEffect` zet de statusbalk-icoontjes passend bij het app-thema (Android: `WindowCompat`-insetscontroller; iOS: `overrideUserInterfaceStyle`).
3. `NavDisplay` toont het scherm van de bovenste route op de back stack; bij de start is dat `Route.Search` → `HomeScreen` (Zoeken, zonder login). Login komt pas bij [Huren] of tab Ritten/Account.

### Navigatie (Navigation 3)
Zie `.claude/nav3.md`: routes, de stacks (één per tab), login-flow, tab/terug-gedrag en het stappenplan voor een nieuw scherm. Kort:
1. Routes staan in `shared/src/navigation/Routes.kt`; `App.kt` koppelt ze in `entryProvider { entry<Route.X> { … } }` aan een scherm.
2. Navigeren via `navigate(Route.X)` en `goBack` in `App.kt`, niet rechtstreeks op een stack.
3. Schermen kennen de back stack niet: ze krijgen callbacks (`onBack`, `onTabClick`, …). De bottom bar tekent elk scherm zelf via `ScreenScaffold`.
4. Ritten toont `MyReservationsScreen`; Account toont `AccountScreen` (S08) met Jouw auto's, Rittenhistorie en Uitloggen; account verwijderen logt ook uit. Dialogen (gegevens, thema, taal, probleem melden) zijn state in het scherm; thema (S08d) en taal (S08c) gebruiken de generieke `ChoiceDialog<T>` en geven de keuze via callbacks door aan `AppSettingsRepository`.

### Tekst toevoegen
1. Zet de tekst in **beide** bestanden met dezelfde `name`:
   - `shared/composeResources/values/strings.xml`: `<string name="home_welcome">Welkom bij Car Sharing</string>`
   - `shared/composeResources/values-en/strings.xml`: `<string name="home_welcome">Welcome to Car Sharing</string>`
2. Bij het bouwen maakt de toolchain `Res.string.home_welcome` aan, in package `nl.carsharing.app.resources` (ingesteld in `shared/module.yaml`).
3. Gebruik in een scherm: `stringResource(Res.string.home_welcome)`. Imports: `nl.carsharing.app.resources.Res`, `nl.carsharing.app.resources.home_welcome`, `org.jetbrains.compose.resources.stringResource`.

De taal volgt het toestel, tenzij de gebruiker op Account een taal kiest (`AppLanguage` in `AppSettingsRepository`; `null` = toestel). `platform.ProvideLanguage` (interface `ui/util/PlatformSettings.kt`, implementatie in `androidApp`/`iosApp`) zet dan de resource-locale: Android geeft een nieuwe `Configuration`-kopie met `LocaleList` via `LocalConfiguration`, iOS zet `AppleLanguages`. Zonder `key(locale)`, zodat tabs en back stacks blijven. Thema en taal worden opgeslagen met multiplatform-settings (`Settings()` in `AppSettingsRepository`, slides-p2 les 12 dia 16) en blijven na een herstart staan.

### Plaatje toevoegen
1. Zet het bestand in `shared/composeResources/drawable/<naam>.png` (of `.xml`/`.svg`).
2. Gebruik in een scherm: `Image(painterResource(Res.drawable.<naam>), contentDescription = stringResource(Res.string.…))`. Imports: `nl.carsharing.app.resources.Res`, `nl.carsharing.app.resources.<naam>`, `org.jetbrains.compose.resources.painterResource`.

Zet plaatjes voor schermen **niet** in `androidApp/res/drawable`; die map is alleen voor het Android-app-icoon.

## Goed om te weten
- **Waarom staan `app_name` en de thema's in `androidApp`?** Het Android-manifest kan geen Compose-resources lezen. De naam onder het icoon en het venster-thema (vóórdat Compose tekent) moeten daarom uit Android-resources komen. Dat venster-thema volgt altijd het toestel; de echte kleuren van de schermen staan in `shared/src/ui/theme/` en volgen de keuze in de app (`ThemeMode`).
- **App-icoon:** kan niet gedeeld worden. Android gebruikt `res/mipmap` + `res/drawable`; iOS heeft later een `Assets.xcassets/AppIcon.appiconset` in `iosApp` nodig.
- **Server-adres:** `DEFAULT_BASE_URL` (= `LOCAL_BASE_URL`, `http://localhost:8080`) in `shared/src/api/ApiClient.kt`. Werkt op de iOS-simulator direct en op Android-emulator/tablet na `scripts\android-device.bat` (`adb reverse`). Zie `.claude/device-testing.md`.
- **Bouwen:** `./kotlin build` (Windows: `.\kotlin.bat build`). `iosApp` bouwt alleen op macOS.
