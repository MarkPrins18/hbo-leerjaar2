# Slides periode 2 – AI-powered Software Development (AIP)

Samenvatting van de lesslides van periode 2 (Compose-app, module `shared`), als naslag voor "hoe doe je X in Kotlin/Compose" en voor het assessment.
Bron: `OneDrive - Avans Hogeschool\Code & Conquer leerjaar 2\Periode 2\Slides` (`AIP Les 8/9/10/12.pptx`, `FSA Les 11.pptx`, `AIP Les 13 - MapLibre en Location.pptx`, `FSA Les 13 - Maps and Location (GPS sensor).pptx`, incl. sprekersnotities; gastles: `AIP - Les 11 Compose State.pptx`).
Periode 1 (Ktor-API): zie `slides-p1.md`. Codevoorbeelden en demo-repo's: zie `voorbeelden.md`.

**Leeswijzer** (geldt voor elke les die al is ingedeeld met *Uit de slides* / *Uit de gastles* / *Aanvulling*; nu: *Planning & werkwijze P2*, les 8, 9, 10, 11, de gastles van les 11, les 12 en les 13):
- `### Uit de slides` = alleen wat in de pptx van de docent staat. Elk punt eindigt met `(dia N)` (tekst op de dia), `(dia N, afbeelding)` (overgenomen uit een screenshot op de dia) of `(notities dia N)` (sprekersnotities). Les 13 heeft twee decks en zet de decknaam ervoor: `(AIP dia N)` / `(FSA dia N)`. Dit is de lesstof en heeft **voorrang**.
- `### Uit de gastles` = alleen wat in de pptx van een gastspreker staat (nu: Dave Leeds, les 11), met dezelfde dia-verwijzingen. Dit is **niet** de lesstof van de docent: wel bruikbaar (boven een *Aanvulling*), maar bij een conflict gaan de docentslides (*Uit de slides*) voor.
- `### Aanvulling (niet uit de slides)` = geen docentmateriaal. Elk punt begint met een bronlabel:
  - `[Repo: naam @ commit]` – demo-repo; code staat in `voorbeelden.md`.
  - `[Extern: url]` – officiële docs of codelab buiten de slides.
  - `[Projectkeuze]` – besluit van ons team.
  - `[Projectregel]` – regel uit `CLAUDE.md`.
  - `[Let op: bronnen verschillen]` – slides en/of repo's spreken elkaar tegen; de gekozen lijn staat erbij.
  - `[Niet gecontroleerd: bron]` – overgenomen uit een bron die nog niet tegen het origineel is gecontroleerd.
- Gebruik een aanvulling alleen als de slides het onderwerp niet behandelen, of als de aanvulling aantoonbaar een beter resultaat geeft; noem dan de bron.
- Lessen zonder deze indeling zijn nog niet tegen de pptx gecontroleerd: daar kunnen dia-tekst en aanvullingen door elkaar staan.

**Periode 2** – leeruitkomst 2: Android (of KMP) app in Kotlin met Jetpack Compose / Compose Multiplatform die de API uit periode 1 gebruikt. Inleveren uiterlijk zo 17 jan 2027.

## Inhoud
- [Planning & werkwijze P2](#planning--werkwijze-p2)
- [Les 8 – Introductie Compose](#les-8--introductie-compose)
- [Les 9 – Lijsten, state, ViewModel, coroutines, KMP](#les-9--lijsten-state-viewmodel-coroutines-kmp)
- [Les 10 – ViewModel + StateFlow, Navigation 3, KMP-migratie](#les-10--viewmodel--stateflow-navigation-3-kmp-migratie)
- [Les 11 – Ktor Client, data layer, Coil, coroutines](#les-11--ktor-client-data-layer-coil-coroutines)
- [Les 11 – Gastles (Dave Leeds, state management)](#les-11--gastles-dave-leeds-state-management)
- [Les 12 – Data persistence (Room, key-value), design patterns](#les-12--data-persistence-room-key-value-design-patterns)
- [Les 13 – GPS en Maps (MapLibre, Location)](#les-13--gps-en-maps-maplibre-location)

---

## Planning & werkwijze P2

Bron: `AIP Les 8.pptx` (dia 4–6, 45–47), `AIP Les 10.pptx` (dia 2), `FSA Les 11.pptx` (dia 2, alleen onderwerpen les 11–12), `AIP Les 12.pptx` (dia 2) en `AIP Les 13 - MapLibre en Location.pptx` (dia 2, 29), gecontroleerd 2026-11-26; les 11/12 bijgewerkt 2026-12-02 en 2026-12-08, les 13 en vakantie 2026-12-15.

### Uit de slides

| Week | Les |
|---|---|
| 10–12 nov | Les 8 – Introductie Compose |
| 17–19 nov | Les 9 – Lijsten, material design, state & state hoisting |
| 24–26 nov | Les 10 – Navigation-3, app-architectuur, KMP-demo |
| 1–3 dec | Les 11 – Ktor Client, data layer, Coil, coroutines (in de les: gastles Dave Leeds over state management in Compose) |
| 8–10 dec | Les 12 – Data persistence en korte intro design patterns |
| 15–17 dec | Les 13 – GPS en Maps (MapLibre) |
| ma 21 dec, ma 28 dec | Kerstvakantie, daarna onderwijsvrije dagen |
| 5–7 jan | Werken aan project (herkansingen deel 1) |
| 12–14 jan | Afronden; portfolio inleveren uiterlijk **zo 17 jan 2027** |
| 19–28 jan | Assessments deel 2 |

(Meest recente versie: `AIP Les 13 - MapLibre en Location.pptx` dia 2; de vakantieregel komt daaruit, de overige data zijn gelijk. Les 11 en les 12: `AIP Les 12.pptx` dia 2; die bevestigt `FSA Les 11.pptx` dia 2 en de gebruiker (2026-12-02). De rest: Les 10 en Les 12 dia 2; Les 8 dia 5 heeft een oudere versie. Dia 2 van les 11 is wel een planning van een vorig jaar (inleveren 19-01-2025), dus de data daarop gelden niet; zie les 11.)

- Werkwijze: met de basiskennis Kotlin/Ktor uit P1 kun je snel aan onderdelen van de app beginnen. Lesweek 1–5 = basisvaardigheden voor iedereen in de groep: (Les 8 dia 4)
  - Les 1–2 (= les 8–9): Compose UI + state hoisting → losse screen-composables + previews uitwerken.
  - Les 3–4: navigatie, state management met ViewModel, Koin, Coil → navigatie tussen screens + Ktor API koppelen.
  - Les 5–6: (State)Flow en libraries voor data persistence, GPS en Maps, camera → alles om de app af te ronden.
- Na de kerstvakantie is er geen les meer: proftaak afronden, met nog een korte toelichting op de portfolio-oplevering en de assessmentplanning. (AIP Les 13 dia 29)
- Alles wat je leert voor Android met Jetpack Compose is 100% toepasbaar op het Android-deel van een KMP-app; Hyperskill bouwt een KMP-track (hyperskill.org/learn/step/48198). (notities Les 8 dia 5)
- Tooling: Android Studio is gebaseerd op IntelliJ Community en loopt 1–2 versies achter, meestal met een nieuwe AGP per versie; goed alternatief is IntelliJ met Android- en KMP-plugin. (Les 8 dia 6)
- Keuzes die de profgroep zelf maakt na eerst kleinschalig oefenen: Android Studio of IntelliJ, Gradle of Kotlin Toolchain (Amper), KMP-structuur of Android-only. (Les 8 dia 45)
- Leerroute van de docent: (Les 8 dia 46–47)
  - Neem de tijd om Composable, State, Recomposition en State hoisting eigen te maken; gebruik variatie in actuele leermiddelen maar switch niet te snel; werk één concreet voorbeeld goed door.
  - Nuttig: codelab jetpack-compose-basics, hyperskill.org/knowledge-map/2560, hyperskill.org/tracks/66, *Android Basics with Compose* (course + codelabs), MAD Skills-playlist; regelmatig de officiële documentatie lezen (meest actueel).
  - Aanbevolen afwijkingen van de course: type-safe navigatie met **Navigation-3**, **Koin** i.p.v. Hilt voor dependency injection.

### Aanvulling (niet uit de slides)
- [Projectkeuze] Koin alleen in de app (`shared`); de server heeft geen DI-library (dependencies via constructors vanuit `Routing.kt`). Zie `voorbeelden.md` → *Koin in de app – basis*.
- [Let op: bronnen verschillen] De slides nummeren de P2-lessen soms als les 1–6 (Les 8 dia 4, Les 8 dia 36 "huiswerk voor les 2", Les 10 dia 39 "les 4"); in dit bestand heten ze les 8–13.
- [Niet gecontroleerd: P1-slides] Vooruitblik uit P1: coroutines, Flow, sealed `UiState`, design patterns + SOLID (individueel), unit- en UI-testen, ontwikkeldocument van P1 uitbreiden, filmpje met alle use cases.

## Les 8 – Introductie Compose

Bron: `AIP Les 8.pptx` (50 dia's + sprekersnotities), gecontroleerd 2026-11-26. Niet opgenomen: dia 1–2 (inschrijven modules P3); dia 4–6 en 45–47 staan onder *Planning & werkwijze P2*.

### Uit de slides

**Thinking in Compose**
- Hoe de Compose runtime werkt: theakram.com/understanding-jetpack-compose (dia 7); developer.android.com/develop/ui/compose/first (dia 8).
- Levenscyclus van een composable: komt de Composition binnen, recomposeert N keer, verlaat de Composition. (dia 9, afbeelding)

**Composable functions**
- `@Composable` = gewone Kotlin-functie die andere composables kan aanroepen, een deel van de UI beschrijft op basis van input, niets retourneert en stateful of stateless kan zijn. (dia 10)
- Naamgeving **PascalCase** (`DoneButton()`, `RoundIcon()`); retourneert een composable een waarde → camelCase. (dia 10) UI-emitterende composables gedragen zich als constructor voor UI-elementen, vandaar PascalCase. (dia 11)
- Wordt aangeroepen in de compositiefase en emit UI-componenten naar de Compose runtime; die bouwt een UI-tree van UI-nodes, en die tree wordt gerenderd. (dia 11)
- Live templates voor Compose: developer.android.com/develop/ui/compose/tooling/editor-actions. (dia 10)
- Compose 101: (dia 13–17)
  ```kotlin
  @Composable
  fun Greeting(name: String, friendly: Boolean) {
      if (friendly) Text("Hello $name, nice to see you!") else Text("Hello $name.")
  }

  @Composable
  fun Greeting(names: List<String>) {
      Column { for (name in names) Text("Hi $name!") }   // Row = horizontaal (dia 16)
  }
  ```

**Slots** – composable lambda als parameter: (dia 18)
```kotlin
@Composable fun Button(onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) { … }

Button(onClick = {}) { Text("Click me!") }
Button(onClick = {}) { Icon(Icons.Default.Home, contentDescription = "Home") }
```

**Modifiers**
- Volgorde telt: `.background(Color.Magenta).padding(32.dp)` ≠ `.padding(32.dp).background(Color.Magenta)`. (dia 19)
- `size(40.dp)`, `height(6.dp)`, `width(6.dp)`, `fillMaxSize()`, `fillMaxWidth()`, `fillMaxHeight()`, `clip(CircleShape)`, `alpha(0.5f)`, `rotate(90f)`. (dia 20)
- Volgorde van `size` en `padding`: `.border(1.dp, Color.Red).size(32.dp).padding(8.dp).border(1.dp, Color.Blue)` ≠ `.border(…).padding(8.dp).size(32.dp).border(…)`. (dia 25–26) Modifiers passen eerst de constraints aan van links naar rechts en geven daarna de grootte terug van rechts naar links. (notities dia 25–26)
- Modifiers wijzigen grootte, layout, gedrag en uiterlijk, voegen informatie toe (accessibility-labels), verwerken user input en voegen interacties toe (clickable, scrollable, draggable, zoomable). (dia 30)
- Best practice: elke composable accepteert een `modifier`-parameter, de eerste parameter met een default (`modifier: Modifier = Modifier`). (dia 30) De parent bepaalt hoe het kind gemeten wordt, zodat je de composable op verschillende plekken met ander gedrag kunt gebruiken (chrisbanes.me/posts/always-provide-a-modifier). (dia 31) De modifier wordt toegepast op het eerste kind van de functie. (notities dia 31)
- Links: developer.android.com/jetpack/compose/modifiers, blog.protein.tech/jetpack-compose-respect-the-contract-of-modifiers-ecbbe8ce03db. (dia 30)
- Zelfstudie: codelab Unit 1 pathway 3 (image resource, layouts en modifiers). (dia 31)

**Material components** (dia 21)
```kotlin
Button(onClick = { println("Clicked!") }) { Text("Click me!") }
Icon(Icons.Default.Build, contentDescription = "Build")
var checked by remember { mutableStateOf(true) }
Switch(checked, onCheckedChange = { checked = it })
var value by remember { mutableFloatStateOf(0.5f) }
Slider(value, onValueChange = { value = it })
```

**Jetpack Compose vs Compose Multiplatform:** Jetpack Compose (Google) = Android; Compose Multiplatform (JetBrains) = iOS, desktop, web + Android (via Jetpack). "Compose" = beide. (dia 22–23) De scheidslijn is niet statisch: beide groeien naar een grotere gemeenschappelijke kern. (notities dia 23)

**Layouts**
- Basis: `Column` (verticaal), `Row` (horizontaal), `Box` (stapelen), `Lazy(Column/Row/…)`. Geavanceerd: Pager, Flow layouts, Alignment lines, `ConstraintLayout` (voorheen in Android XML Views "de" layout manager). Verfijnde sturing via modifiers. (dia 24) Docs: developer.android.com/jetpack/compose/layouts. (notities dia 24)
- "Must see"-instructie: youtu.be/xc8nAcVvpxY. (dia 27) Zie ook developer.android.com/jetpack/compose/layouts/basics en de `Arrangement`-reference. (notities dia 27)

**Eenheden** (dia 29): **dp** (density-independent pixels) voor alle afmetingen die niet van de tekstgrootte-instelling afhangen; **sp** (scalable pixels) voor tekstgrootte of ruimte die afhangt van schermdichtheid én de tekstgrootte-instelling van de gebruiker. Inleiding Scaffold, Surface, Material theme: hyperskill.org/knowledge-map/1167. (notities dia 28–29)

**State**
- Dice roller: `MutableState` is een value holder; lezen tijdens een composable abonneert de huidige RecomposeScope; schrijven van een andere waarde plant een recomposition, dezelfde waarde niet. (dia 32)
  ```kotlin
  var result by remember { mutableStateOf(1) }
  val imageResource = when (result) { 1 -> R.drawable.dice_1 … else -> R.drawable.dice_6 }
  ```
  Een stateless composable slaat geen eigen state op en toont wat het als argumenten krijgt. (notities dia 32)
- State is een superbelangrijk onderwerp: composables hangen af van `State<T>`-waarden; een wijziging triggert een recomposition. Denk na wanneer je state wilt bewaren: bij een configuration change (rotatie, taalinstelling) of als de app naar de achtergrond gaat → state holder of ViewModel (latere les). (dia 35)
- State hoisting toepassen (codelab *Intro to state in Compose*, stap 10): (dia 33)
  ```kotlin
  @Composable
  fun EditNumberField(value: String, onValueChanged: (String) -> Unit, modifier: Modifier = Modifier) {
      TextField(
          label = { Text(text = stringResource(id = R.string.bill_amount)) },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          value = value,
          onValueChange = onValueChanged,
          modifier = modifier
      )
  }
  ```
- BMI app: weinig design, één scherm zonder navigatie, eenvoudige `Column`, hergebruik van een composable voor lengte en gewicht, icons (Valkyrie plugin), state hoisting, slot API, meertaligheid. (dia 34)
- Herbruikbaar invoerveld met `imeAction = if (isDone) ImeAction.Done else ImeAction.Next` via `keyboardOptions.copy(…)`. (dia 36)
- Hoist UI-state naar de laagste gemeenschappelijke ouder van alle composables die hem lezen en schrijven (developer.android.com/develop/ui/compose/state-hoisting#best-practice). (dia 37)
- **Unidirectional Data Flow (UDF)**: *state goes down, events go up*. Vervang de state-variabele door `value: T` (huidige waarde) + `onValueChange: (T) -> Unit` (event dat een nieuwe waarde vraagt). (dia 38)
  ```kotlin
  @Composable
  fun BmiScreen(modifier: Modifier = Modifier) {
      var lengthInput by remember { mutableStateOf("170") }
      var weightInput by remember { mutableStateOf("60") }
      // …
      EditNumberField(value = lengthInput, onValueChanged = { lengthInput = it }, label = stringResource(R.string.height))
      EditNumberField(value = weightInput, onValueChanged = { weightInput = it }, isDone = true, label = "Weight")
  }
  ```
- Slot API in de BMI app (dia 39):
  ```kotlin
  @Composable
  fun EditNumberField(
      value: String, onValueChanged: (String) -> Unit, label: String, placeholder: String,
      minValue: Double, maxValue: Double, unit: String,
      modifier: Modifier = Modifier,
      imeAction: ImeAction = ImeAction.Next,
      leadingIcon: (@Composable () -> Unit)? = null
  ) { … }

  EditNumberField(…, leadingIcon = {
      Icon(imageVector = AppIcons.Height, contentDescription = stringResource(Res.string.length_icon_content_description))
  })
  ```
- Meertaligheid: strings in `res/values/strings.xml` (Android). (dia 40, afbeelding) In Android Studio als 2e taal voor string resources Dutch kiezen; in de emulator Settings → System & languages → Nederlands. (notities dia 40–41)

**Conventies** (dia 42; proandroiddev.com *Jetpack Compose tips and conventions*)
- Namen: `BmiScreen` (top-level scherm, vaak met state), `BmiHeader` (beschrijvende naam voor een deel), `BmiInputSection`/`BmiResultSection` (logische delen), `MyGridLayout` (herbruikbare stateless layout).
- Parametervolgorde: verplichte params → `modifier` (één) → optionele params → composable trailing lambda.

**Icons** (dia 43)
- Wordt nu afgeraden: `androidx.compose.material.icons.*` (bv. `Icons.filled.Height`, `Icons.filled.MonitorWeight`).
- Beter: **Valkyrie plugin** (SVG → ImageVector; goed voor het converteren van bestaande Android apps en voor KMP/CMP de snelste oplossing bij een kleine set iconen), of Compose Multiplatform resources (default in KMP/CMP-apps).

**Styling** (dia 44): weinig aandacht in de les, komt aan bod in Unit 3 van *Android Basics with Compose*. Herbruikbare stijl via een custom modifier:
```kotlin
fun Modifier.cardStyle() = this
    .fillMaxWidth()
    .padding(16.dp)
    .background(Color.White, shape = RoundedCornerShape(8.dp))
    .shadow(4.dp)
```

**Huiswerk voor les 9:** Android Basics with Compose t/m **Unit 2** (dia 48), o.a. codelab *Calculate a custom tip* (Tip Time). (dia 36)

### Aanvulling (niet uit de slides)
- [Repo: google-developer-training/basic-android-kotlin-compose-training-tip-calculator @ b029b3d] Code van Tip Time (link in notities dia 36); zie `voorbeelden.md` → *tip-calculator* (let op `java.text`).
- [Projectregel] In onze app teksten via `stringResource(Res.string.x)` met `composeResources/values/` (NL) én `values-en/` (EN), nooit `R.string` of hard (`CLAUDE.md`).
- [Projectkeuze] Icons staan als `AppIcons.X` in `shared/src/ui/icons/` (ImageVector, zoals Valkyrie oplevert; dia 43).

## Les 9 – Lijsten, state, ViewModel, coroutines, KMP

Bron: `AIP Les 9.pptx` (34 dia's + sprekersnotities), gecontroleerd 2026-11-26.

### Uit de slides

**Terugblik state**
- Expand/collapse: (dia 3)
  ```kotlin
  var expanded by remember { mutableStateOf(false) }
  Surface(color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(vertical = 4.dp, horizontal = 8.dp)) {
      Row(modifier = Modifier.padding(24.dp)) {
          Column(modifier = Modifier.weight(1f)) {
              Text(text = "Hello, "); Text(text = name)
              Spacer(Modifier.height(20.dp))
              if (expanded) { Text(text = "Today is a great day") }
          }
          ElevatedButton(onClick = { expanded = !expanded }) { Text(if (expanded) "Show less" else "Show more") }
      }
  }
  ```
  Een composable die niet wordt aangeroepen (bv. in een `if` waarvan de voorwaarde false is) zit niet in de Composition. (dia 3)
- Events: `WaterCounter` met `var count by remember { mutableStateOf(0) }` en `Button(onClick = { count++ })`. Vraag: `= remember` vs `by remember`, en `rememberSaveable`? (dia 4) Oefening: hyperskill.org/learn/step/40628. (notities dia 4) Herhaling: hyperskill.org/learn/step/41511 en /41507. (dia 5)

**Workshop codelab *State in Compose*** (developer.android.com/codelabs/jetpack-compose-state) (dia 6)
- Todo-achtige app: CRUD op items, herhaling state + state hoisting, problemen bij configuration changes en de oplossing, lijsten met `Lazy(Column|Row)` en `Lazy(Vertical|Horizontal)Grid` (eenvoudiger dan XML RecyclerView), eerste blik op ViewModel. (dia 6)
- State-driven UI (stap 6): `if (count > 0) { Text("You've had $count glasses.") }` – de Text wordt opgenomen in of weggelaten uit de Composition. (dia 7)
- `remember` vs `rememberSaveable` (stap 7–8): `remember` bewaart de waarde over recompositions; `rememberSaveable` doet hetzelfde maar overleeft ook activity- of process-recreation via saved instance state (bv. bij rotatie). (dia 8)
- State hoisting en UDF (stap 9): composables zonder state heten stateless; state hoisting verplaatst state naar de aanroeper; vervang de state-variabele door `value: T` + `onValueChange: (T) -> Unit`; *state goes down, events go up* = UDF. (dia 9, afbeelding)
- Work with lists (stap 10): `items(list) { task -> … }` geeft een type mismatch (`LazyItemScope.(Int) -> Unit` verwacht) totdat je de extension `LazyListScope.items` importeert. (dia 10, afbeelding)
- LazyColumn met stabiele key: (dia 11)
  ```kotlin
  LazyColumn(state = state, modifier = Modifier.fillMaxSize()) {
      items(items = list, key = { task -> task.id }) { task ->
          WellnessTaskItem(
              taskName = task.label,
              checked = task.checked,
              onCheckedChange = { checked -> onCheckedTask(task, checked) },
              onClose = { onCloseTask(task) }
          )
      }
  }
  ```
- Observable MutableList (stap 11): state gaat omlaag (App → WellnessTasksList → WellnessTaskItem), events gaan omhoog (`onClose` → `onCloseTask`). (dia 12, afbeelding)

**ViewModel** (codelab stap 12)
- Twee soorten logica: UI-logica (hoe tonen: navigatie, snackbars) en business-logica (wat doen: betalen, voorkeuren opslaan); business-logica hoort in de business- of datalaag, nooit in de UI-laag. ViewModels leveren UI-state + toegang tot business-logica en overleven configuration changes (langere levensduur dan de Composition). (dia 13)
- Elke input is een event (taps, tekstwijzigingen, timers); de ViewModel handelt events af en werkt de UI-state bij. (notities dia 13)
- Explicit backing fields zijn stabiel vanaf Kotlin 2.4+; IntelliJ-quickfix *Convert to explicit backing field*: (dia 14, afbeelding)
  ```kotlin
  // voor
  private val _tasks = getWellnessTasks().toMutableStateList()
  val tasks: List<WellnessTask>
      get() = _tasks
  // na
  val tasks: List<WellnessTask>
      field = getWellnessTasks().toMutableStateList()
  ```

**Animaties en coroutines – FAB "scroll to top"** (dia 15–16)
```kotlin
val listState = rememberLazyListState()
val coroutineScope = rememberCoroutineScope()

AnimatedVisibility(
    visible = showButton,
    enter = fadeIn(),
    exit = fadeOut(),
    modifier = Modifier.align(Alignment.BottomCenter)
) {
    FloatingActionButton(onClick = {
        coroutineScope.launch { listState.animateScrollToItem(index = 0) }
    }) { … }
}
```
- Lange taken (internet, lokale opslag, animaties) op de main thread laten de app bevriezen; coroutines houden ze van de main thread met eenvoudige, leesbare code. (dia 15)
- Start nooit een job als side effect van de compositie zelf; voor jobs die door de compositie gestart worden: `LaunchedEffect`. (dia 16)
- Een coroutine start je met een builder (`launch`, `async`); dat zijn extensions op `CoroutineScope`, dus altijd in een scope; de scope beheert de levensduur van de coroutines erin. (notities dia 16)

**Scoping in Compose (lambda with receiver)** (dia 17)
- De content van de meeste Button-types is `@Composable (RowScope.() -> Unit)`; uitzondering is bv. `FloatingActionButton`.
- Icon + tekst in een Button: (notities dia 17)
  ```kotlin
  Button(onClick = onIncrement, modifier = Modifier.padding(top = 8.dp), enabled = count < 10) {
      Icon(Icons.Default.Add, contentDescription = "Add one")
      Spacer(Modifier.width(ButtonDefaults.IconSpacing))
      Text("Add one")
  }
  ```

**KMP 101**
- Targets: Kotlin/JVM (`.class`), Kotlin/Native (`.so`, `.dll`, …), Kotlin/JS (`.js`), Kotlin/Wasm (`.wasm`). (dia 19) Kotlin/JVM op Android: `.kt` → `.class` → D8/R8 → `.dex` → `.apk`/`.aab` → ART. Kotlin/Native compileert via LLVM naar native machinecode zonder VM. (notities dia 19)
- Source sets: `commonMain`, `androidMain`, `iosMain`, `jvmMain`, `webMain`. (dia 20)
- `expect`/`actual`: (dia 21–22)
  ```kotlin
  // commonMain
  expect fun getPlatform(): String
  // jvmMain
  actual fun getPlatform(): String = "Java ${System.getProperty("java.version")}"
  // androidMain
  actual fun getPlatform(): String = "Android ${Build.VERSION.SDK_INT}"
  // iosMain
  actual fun getPlatform(): String = "iOS ${UIDevice.currentDevice.systemVersion}"
  // webMain
  actual fun getPlatform(): String = "Wasm with ${window.navigator.userAgent}"
  ```
- Valkuil: met alleen Android + desktop (JVM) heb je een basis-KMP-structuur (met hot reload), maar sluipen JVM-only libraries ongemerkt in je code: `java.io`/`nio`, `String.format(…)` voor DateTime, Retrofit. Wel KMP (klibs.io): kotlinx-io, kotlinx-datetime, Ktor. (dia 21) Target je alle platformen, dan controleert de compiler het gebruik van KMP-libraries. (dia 22)
- Uitwerking valkuil: zolang er geen niet-JVM target is, valideert de compiler `commonMain` alleen tegen de JVM; voeg je later iOS toe, dan faalt de build op al die plekken. Voorbeelden: (notities dia 21)
  - datum formatteren → kotlinx-datetime `LocalDateTime.format(format: DateTimeFormat<LocalDateTime>)` i.p.v. `String.format()`
  - UUID → `kotlin.uuid.Uuid`
  - bestands-I/O (`java.io.File`, `Paths.get`, `Files.readAllBytes`, …) → kotlinx-io of Okio
- Integratie in apps: gedeelde logica (KMP) met native UI per platform, of ook gedeelde UI (Compose Multiplatform) met eventueel nog platform-specifieke UI/logica. (dia 23–26)
- CMP is een fork (github.com/JetBrains/compose-multiplatform-core): de meeste code staat al in de common source set; JetBrains voegt vooral ondersteuning voor andere platforms toe; Android-artifacts verwijzen altijd naar de originele Jetpack Compose-artifacts. (dia 27) Gepubliceerd door Google (`androidx.compose.*`) en JetBrains (`org.jetbrains.compose.*`, bv. `org.jetbrains.compose.ui:ui` → `androidx.compose.ui:ui` op Android, `ui-uikitarm64`/`ui-desktop`/`ui-wasm-js` op andere platforms). (dia 28–30)
- **expect/actual vs interface** (Hyperskill-topic, hyperskill.org/learn/step/53895): (dia 31)
  - expect/actual: compiler faalt als een `actual` ontbreekt; compile-time, geen indirectie; één `actual` per target; testen vraagt een eigen test-source-set of test per platform. Best voor kleine, stateless platformverschillen (platformnaam, UUID, datum formatteren met een native API).
  - Interface: niets dwingt een implementatie per platform af; runtime; meerdere implementaties (echt, fake, test double); fake direct via de constructor vanuit `commonTest`. Best voor alles wat op een service/dependency lijkt (netwerk, database, analytics, meerdere methods, state, test double nodig).
- Demo: github.com/pjfmast/incident-details-demo-kmp (code: `voorbeelden.md`). (dia 32)

**Huiswerk voor les 10:** Android Basics with Compose **Unit 3** – pathway 1 (Kotlin fundamentals, snel door te lezen na P1), pathway 2 *Build a scrollable list* (kern van Unit 3, belangrijk voor de proftaak), pathway 3 *Build beautiful apps* (material design en animaties; verfraaien kan later). (dia 33)

### Aanvulling (niet uit de slides)
- [Extern: developer.android.com/develop/ui/compose/state] Antwoord op de vraag van dia 4: `val count = remember { mutableStateOf(0) }` → lezen/schrijven via `count.value`; `var count by remember { mutableStateOf(0) }` → property delegate, direct `count` (imports `getValue`/`setValue`).
- [Extern: codelab jetpack-compose-state, stap 11] Een gewone `MutableList` triggert geen recomposition; gebruik `mutableStateListOf()` of `toMutableStateList()`.
- [Projectregel] Alleen Kotlin stdlib, geen `java.*` (`CLAUDE.md`); past bij de valkuil van dia 21. Onze app target Android + iOS, dus de compiler controleert dit.

## Les 10 – ViewModel + StateFlow, Navigation 3, KMP-migratie

Bron: `AIP Les 10.pptx` (40 dia's + sprekersnotities), gecontroleerd 2026-11-26.

### Uit de slides

**ViewModel in Compose**
- Twee soorten logica: UI-logica (hoe tonen: navigatie, snackbars) en business-logica (wat doen: betalen, voorkeuren opslaan); business-logica hoort in de business- of datalaag, nooit in de UI-laag. ViewModels leveren UI-state + toegang tot business-logica en overleven configuration changes (langere levensduur dan de Composition). (dia 3)
- Bij Compose: een ViewModel deelt UI-state tussen composables, is een tussenlaag tussen UI en andere lagen (bv. repository) en overleeft configuration changes. Stelt bloot: **UI-state als `StateFlow`** (observable state holder) + **event handlers** die de state wijzigen. Oud alternatief `LiveData<T>` kom je nog tegen; TL;DR: gebruik StateFlow. (dia 4)
- **StateFlow:** read-only, geeft altijd de laatste waarde (`value`), is de publieke kant van een private `MutableStateFlow`; één single source of truth die alle collectors bijwerkt. (dia 5) Updates zijn conflated: een trage collector ziet alleen de laatste waarde. (notities dia 5)
- Best practice: UI-logica in de ViewModel, niet in composables. (dia 5)
- **Brug naar Compose:** `collectAsStateWithLifecycle()` is aanbevolen (niet meer experimental): (dia 6)
  ```kotlin
  val viewModel: ColorViewModel = viewModel()
  val flowColor by viewModel.color.collectAsStateWithLifecycle()
  ```
- Het ViewModel-patroon wordt ook buiten Compose en in KMP gebruikt: houd de ViewModel vrij van Compose-code (`uiState: StateFlow`) en maak er in de UI Compose-state van met `collectAsStateWithLifecycle()`. (dia 7)
- Unscramble (github.com/pjfmast/Unscramble): (dia 9)
  ```kotlin
  private val _uiState = MutableStateFlow(GameUiState())
  val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()
  var userGuess by mutableStateOf("")
      private set

  data class GameUiState(val currentScrambledWord: String = "", val isGuessedWordWrong: Boolean = false, val score: Int = 0)
  ```
- Best practices ViewModels en composables: developer.android.com/develop/ui/compose/state-hoisting#screen-ui-state. (dia 10)

**Android → CMP: string resources**
- CMP vereist **positionele placeholders**: `<string name="score">Score: %1$d</string>`, `%1$s`. (dia 8) Android's `getString` (Java `String.format`) accepteert ook `%d`/`%s`; de CMP-formatter dwingt positionele indexering af op alle platforms. (notities dia 8)

**Navigation 3**
- Compose-first navigatie met meer controle over de back stack; Navigation 2 wordt snel uitgefaseerd. Let op: bestaande voorbeelden kunnen nog Navigation 2 gebruiken. Officiële docs: developer.android.com/guide/navigation/navigation-3. (dia 11)
- Principe *vaste startbestemming*: developer.android.com/guide/navigation/principles#fixed_start_destination. (notities dia 11, 13–16, 37)
- Nav-2-begrippen die je in bestaande code tegenkomt en mag vergeten: `NavController`/`rememberNavController`, `NavGraph`, `NavHost`. (dia 12)
- Kernbegrippen: (notities dia 12)
  - **`NavKey`** – unieke identifier van een scherm, vaak een `@Serializable` class/object; puur data, geen UI, alleen de parameters om het scherm te identificeren en de toestand te reconstrueren.
  - **`NavBackStack`** – observable Compose-lijst (`SnapshotStateList`) met NavKeys = navigatiegeschiedenis; navigeren met lijstoperaties `add`, `removeLastOrNull`, `clear`. Aanmaken met `rememberNavBackStack(...)`.
  - **`NavEntry` / `entry<T> { }`** – koppelt een key aan de UI (+ uniek id en optionele metadata).
  - **`entryProvider { }`** – lookup key → NavEntry; alle bestemmingen op één centrale plek.
  - **`SceneStrategy`** – bepaalt hoe entries getoond worden: `SinglePaneSceneStrategy` (standaard), `TwoPaneSceneStrategy` (tablets/foldables), `DialogSceneStrategy` (entry als dialog via metadata).
  - **`NavDisplay`** – composable die de back stack observeert, entries ophaalt, de scene kiest en terug afhandelt (`onBack`).
  - **`NavEntryDecorator`** – extra gedrag per entry: `rememberSaveableStateHolderNavEntryDecorator()` (rememberSaveable-state behouden), `rememberViewModelStoreNavEntryDecorator()` (ViewModel per entry, opgeruimd als het scherm van de stack gaat).
- Basisstappen: (dia 13–16)
  ```kotlin
  // 1) type-safe routes
  @Serializable data object ListRoute : NavKey
  @Serializable data class DetailRoute(val id: String) : NavKey
  // 2) back stack
  val backStack = rememberNavBackStack(ListRoute)
  // 3) NavDisplay die de back stack observeert
  NavDisplay(backStack = backStack, onBack = …)
  // 4) entries
  entry<ListRoute> { ListScreen("Welcome to Nav3") { … } }
  entry<DetailRoute> { key -> DetailScreen("Route id: ${key.id} ") }
  ```
- KMP-vorm (bron: kotlinlang.org/docs/multiplatform/compose-navigation-3.html; de definitie van `savedStateConfig` staat niet op de dia): (dia 17)
  ```kotlin
  @Serializable sealed interface Route : NavKey
  @Serializable data object ListRoute : Route
  @Serializable data class DetailRoute(val objectId: Int) : Route

  val backStack: NavBackStack<NavKey> = rememberNavBackStack(savedStateConfig, ListRoute)
  ```
- Volledige `NavDisplay`; schermen krijgen callbacks, niet de back stack: (dia 18)
  ```kotlin
  NavDisplay(
      backStack = backStack,
      onBack = { backStack.removeLastOrNull() },
      entryProvider = entryProvider {
          entry<ListRoute> {
              ListScreen(onDetail = { objectId -> backStack.add(DetailRoute(objectId)) })
          }
          entry<DetailRoute> {
              DetailScreen(objectId = it.objectId, onBack = { backStack.removeLastOrNull() })
          }
      }
  )
  ```
- `rememberNavBackStack(config, startRoute)` handelt polymorfe serialisatie van `@Serializable` data classes en data objects automatisch en platformonafhankelijk af. (dia 23)
- `NavDisplay` kan eenvoudig navigatie-animaties toevoegen. (dia 24)
- Talk: *Peeling back the Layers: A Navigation3 Deep Dive* (Marcello Galhardo & Ian Lake), youtube.com/watch?v=6g2mjgljn7M. (dia 25, 36)

**Workshop House Helper (KotlinConf)**
- Voorbeeldapp met schermen Onboarding Welcome/About/Done, Dashboard, LightDetail, CameraDetail, RenameDevice. (dia 26–27)
- **Task 9** – navigeren naar het hernoem-scherm: nieuwe key `@Serializable data class RenameDevice(val deviceId: DeviceId) : Route` (`Routes.kt`), entry toevoegen, bij dismiss de laatste entry van de back stack halen, navigatie-callback vanuit `CameraDetailsScreen` (`App.kt`): (dia 29–31)
  ```kotlin
  entry<CameraDetails> {
      CameraDetailsScreen(
          ...
          onNavigateToRename = { deviceId -> backStack.add(RenameDevice(deviceId)) },
      )
  }
  entry<RenameDevice> {
      RenameDeviceScreen(deviceId = it.deviceId, onDismiss = { backStack.removeLastOrNull() })
  }
  ```
- Scenes: developer.android.com/guide/navigation/navigation-3/scenes. (dia 32)
- **Task 10** – hernoem-scherm als dialog, volgens het dialog-recept (github.com/android/nav3-recipes → `dialog`): (dia 33–34)
  ```kotlin
  val dialogStrategy = remember { DialogSceneStrategy<Screen>() }
  NavDisplay(
      …,
      sceneStrategies = listOf(dialogStrategy),
      entryProvider = entryProvider {
          entry<RenameDevice>(metadata = DialogSceneStrategy.dialog()) { RenameDeviceScreen(...) }
      },
  )
  ```
  Inhoud in `Surface(color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.extraLarge) { Column(…) }`. (dia 35) Waarom: de kale Compose `Dialog` is transparant (achtergrond schijnt door), M3-dialogen hebben `extraLarge`-hoeken (28.dp) en `Surface` zet de juiste contentkleur (light/dark). (notities dia 35)
- Meer recepten: github.com/android/nav3-recipes; voor KMP/CMP: github.com/terrakok/nav3-recipes. (dia 37)

**Codelab Lunch Tray (Unit 4 pathway 2, *Add navigation*)**
- Veel voorbeelden zijn nog pre-Navigation 3. Challenge 1: Navigation 2 → 3. Challenge 2: Android/Gradle → KMP met Kotlin Toolchain. (dia 19)
- Gegeven opzet: `OrderViewModel` met `_uiState`/`asStateFlow()` en `data class OrderUiState`. (dia 20)
- `CenterAlignedTopAppBar` is niet meer nodig. (dia 21)
- Challenge 1, stappen: dependencies naar Navigation 3; enum met schermen → `@Serializable sealed interface LunchTrayRoute : NavKey { @Serializable data object Start : LunchTrayRoute … }`; NavController → back stack met de eerste route, optioneel met `SavedStateConfiguration`: `val backStack: NavBackStack<LunchTrayRoute> = rememberNavBackStack(Start)`. (dia 22)
- Challenge 2, leerpunten agentic migratie: (dia 23)
  - Begin met een nieuw KMP/Kotlin Toolchain-project en laat de AI-agent de code overzetten (voorkomt achtergebleven Gradle-artifacts).
  - Gebruik de door JetBrains onderhouden multiplatform-varianten onder `org.jetbrains.androidx.*`.
  - Material 3: `@OptIn(ExperimentalMaterial3Api::class)` vaak niet meer nodig.
  - String-placeholders positioneel: `<string name="subtotal">Subtotal: %1$s</string>`.
- Uitgevoerde KMP-aanpassingen Lunch Tray: (notities dia 37)
  - `%s` → `%1$s`; `R.string.x` → `Res.string.x` via `stringResource()`.
  - `java.text.NumberFormat` → eigen Kotlin-extensie `Double.formatPrice()`.
  - Nav3: `org.jetbrains.androidx.navigation3:navigation3-ui` + `lifecycle-viewmodel-navigation3`; `rememberNavBackStack` + `SavedStateConfiguration` met polymorfe `@Serializable` NavKeys.
  - Geen Android-resource-ids (`titleRes: Int`) in routes.
  - Alle schermen, ViewModels en modellen in `shared/src`; platformmodules (`androidApp`, `desktopApp`, `iosApp`, `webApp`) bevatten alleen opstart-wrappers naar de gedeelde `App()`.
  - Tests in `shared/test` met `kotlin.test` + `kotlinx-coroutines-test`.

**Huiswerk voor les 11** (dia 38–39): Android Basics with Compose t/m **Unit 4** – pathway 1 *Architecture components* (ViewModel, Unscramble; zie ook developer.android.com/topic/architecture en MAD Skills), pathway 2 *Navigation* (belangrijk voor proftaak: pas zelf Navigation 3 toe in de andere codelabs), pathway 3 *Adaptive* (optioneel). Bedenk per profgroep een vraag voor de gastles state management van Dave Leeds.

### Aanvulling (niet uit de slides)
- [Repo: pjfmast/HouseHelper-KTC @ 4003e3c] Uitwerking van de workshop (dia 26–35), door de docent gemigreerd naar Kotlin Toolchain + Koin. De repo-link staat niet in de slides. Code: `voorbeelden.md` → *Navigation 3 – basis*.
- [Repo: pjfmast/unscramble-ktc] KMP-versie van Unscramble (dia 9) met een explicit backing field (zie les 9). De repo-link staat niet in de slides.
- [Projectkeuze] We gebruiken de KMP-vorm van dia 17 (`sealed interface Route : NavKey` + `rememberNavBackStack(savedStateConfig, start)`), omdat de app ook op iOS draait. De `SavedStateConfiguration` vullen we zoals HouseHelper-KTC (`subclassesOfSealed<Route>()`); versieverschillen tussen bronnen: `voorbeelden.md` → *Navigation 3 – basis* → *Versies*.
- [Let op: bronnen verschillen] Type van de back stack: dia 17 `NavBackStack<NavKey>` (met config), dia 22 `NavBackStack<LunchTrayRoute>` (zonder config). Wij volgen dia 17, omdat we config gebruiken.
- [Projectregel] Ids zijn `Int` (`CLAUDE.md`); dat sluit aan op dia 17 (`objectId: Int`), niet op de `String`-id van de basisdia's 13–16.
- [Projectregel] Teksten via `stringResource(Res.string.x, …)` in `composeResources` (NL + EN), nooit hard (`CLAUDE.md`).
- [Projectkeuze] De app krijgt alleen Compose UI-tests in `shared/test@jvm/ui/screens/` (na navraag bij de docent, voorbeeld `pjfmast/inventory-kmp-ktc`), geen unit- of ViewModel-tests in `shared/test` zoals de Lunch Tray-notities (dia 37); zie `.claude/testing.md`.
- [Projectkeuze] Dia 7 (ViewModel vrij van Compose) geldt bij ons ook voor teksten: geen `getString` in de ViewModel; een taalafhankelijke waarde (decimaalteken) komt van het scherm via `parametersOf` (`.claude/uistate.md` sectie 3).

## Les 11 – Ktor Client, data layer, Coil, coroutines

Bron: `FSA Les 11.pptx` (35 dia's + sprekersnotities), gecontroleerd 2026-12-02. In de les zelf was een gastles (Dave Leeds, state management) met eigen slides, zie *Les 11 – Gastles*; deze pptx is wel de lesstof. Niet opgenomen: dia 1 (titel), dia 2 (verouderde planning, zie *Planning & werkwijze P2*), dia 35 (afsluiting).

### Uit de slides

**Programma** (dia 3): inleiding Ktor Client via de tutorial *Ktor integration* (ktor.io/docs/full-stack-development-with-kotlin-multiplatform.html); voorbeelden kort doorlopen: Task API/manager (Ktor-docs), Rick & Morty-app; uitgebreider voorbeeld: Incident-app; daarna in profgroepjes werken aan Android Basics with Compose Unit 5 en de kennis toepassen op je eigen API.

**ViewModel en data layer**
- Codelab Mars Photos: de UI-laag bevat `MarsViewModel` (met `MarsUiState`), die een Retrofit-service in de datalaag aanroept. (dia 4, afbeelding)
- De datalaag bestaat uit **repositories** die elk nul tot veel **data sources** bevatten; maak een repository per soort data (bv. `MoviesRepository`, `PaymentsRepository`). Lagen: UI Layer → Domain Layer (optional) → Data Layer (Repositories → Data Sources). (dia 4, afbeelding; developer.android.com/topic/architecture/data-layer)

**Ktor Client – Task manager** (Ktor-tutorial, voor Ktor 3.3.x, alleen de Android-app; repo's github.com/pjfmast/fsa-ktor-task-api en github.com/pjfmast/fsa-ktor-Task-manager) (dia 5)
- Server (al eerder gezien): `enum class Priority { Low, Medium, High, Vital }` + `@Serializable data class Task(val name: String, val description: String, val priority: Priority)`; routes `route("/tasks") { get { … } get("/byName/{taskName}") post put delete("/{taskName}") }`. (dia 5, afbeelding)
- Client-API-klasse (repo: github.com/pjfmast/fsa-les-11-Task-manager): (dia 6)
  ```kotlin
  class TaskApi {
      private val httpClient = HttpClient {
          install(ContentNegotiation) {
              json(Json {
                  encodeDefaults = true
                  isLenient = true
                  coerceInputValues = true
                  ignoreUnknownKeys = true
              })
          }
          defaultRequest {
              host = "10.0.2.2"
              port = 8080
          }
      }

      suspend fun getAllTasks(): List<Task> = httpClient.get("tasks").body()

      suspend fun removeTask(task: Task) {
          httpClient.delete("tasks/${task.name}")
      }

      suspend fun updateTask(task: Task) {
          httpClient.put("tasks") {
              contentType(ContentType.Application.Json)
              setBody(task)
          }
      }

      suspend fun addTask(task: Task) {
          httpClient.post("tasks") {
              contentType(ContentType.Application.Json)
              setBody(task)
          }
      }
  }
  ```
- `HttpResponse.body<T>()` probeert de payload als type `T` te lezen; gooit `NoTransformationFoundException` (geen transformatie voor `T`) of `DoubleReceiveException` (body al eerder gelezen). (notities dia 6)
- Android: `<uses-permission android:name="android.permission.INTERNET" />` in `AndroidManifest.xml`; zonder die permissie crasht de app met `java.net.SocketException: socket failed: EPERM (Operation not permitted)`. (dia 7, afbeelding)
- UI-laag van de tutorial: (dia 8)
  ```kotlin
  val client = remember { TaskApi() }
  var tasks by remember { mutableStateOf(emptyList<Task>()) }
  val scope = rememberCoroutineScope()
  var currentTask by remember { mutableStateOf<Task?>(null) }

  LaunchedEffect(Unit) {
      tasks = client.getAllTasks()
  }

  if (currentTask != null) {
      UpdateTaskDialog(
          currentTask!!,
          onConfirm = {
              scope.launch {
                  client.updateTask(it)
                  tasks = client.getAllTasks()
              }
              currentTask = null
          }
      )
  }
  ```
  `LaunchedEffect` start zijn block in de `CoroutineContext` van de compositie zodra hij de compositie binnenkomt. Deze opzet volgt **nog niet de juiste architectuur**: er ontbreekt een data-/repository-laag en er wordt lokale state gebruikt i.p.v. een ViewModel (er is een issue aangemaakt om de tutorial te actualiseren). (dia 8)

**Modern app architecture** (developer.android.com/topic/architecture) (dia 9)
- Reactieve, gelaagde architectuur; UDF in alle lagen; een UI-laag met **state holders** (UI elements → State holders → Domain → Data); coroutines en flows; best practices voor dependency injection. (dia 9, afbeelding)
- Taken van een repository: data aan de rest van de app aanbieden, wijzigingen centraliseren, conflicten tussen data sources oplossen, data sources abstraheren, business-logica bevatten. (notities dia 9)

**Casus SimpleRick** (github.com/the-android-factory/SimpleRick, Rick and Morty API rickandmortyapi.com, met een videoserie) (dia 10)
- Gebruikt de aanbevolen Android-architectuur. (dia 10) Wat het nog bruikbaarder zou maken: Koin i.p.v. Hilt (voorbereid op KMP), type-safe navigatie, voorbeeld van CRUD en local storage. (notities dia 10)
- MVVM met ViewModel en reactieve `Flow<T>`, moderne Jetpack-libraries. **Multi-module**: modules `:app` en `:network` maken loose coupling expliciet (separation of concerns); `network` weet niets van Compose; `implementation(project(":network"))` geeft `:app` toegang tot de public classes/functions, `private`/`internal` blijven binnen de module. (dia 11, afbeelding)
- Package-indeling van `:app`: `components` (composables die onderdeel zijn van een screen), `di` (hier nog Hilt), `repositories`, `screens`, `ui.theme`, `utils`, `viewmodels`. Leerpunten: MVVM en repositories, StateFlow, decompositie van composables, Coil, custom paging, zoeken. (dia 15, afbeelding)
- Sequentiediagram *Home screen interaction*: User opent app → Screen vraagt characters aan ViewModel → `Flow<State> = loading` → Screen toont loading → ViewModel haalt data via Repository (API) → `Flow<State> = data (list)` → Screen toont lijst; display mode wisselen → ViewModel → `Flow<State> = data (grid)`. (dia 16, afbeelding)

**Remote- vs domeinmodel** – bij een externe API (RDW-kenteken-API?) heb je soms een mapping nodig: (dia 12)
```kotlin
data class Episode(
    val id: Int,
    val name: String,
    val seasonNumber: Int,
    val episodeNumber: Int,
    val airDate: String,
    val characterIdsInEpisode: List<Int>
)

@Serializable
data class RemoteEpisode(
    val id: Int,
    val name: String,
    val episode: String,
    val air_date: String,
    val characters: List<String>
)

fun RemoteEpisode.toDomainEpisode(): Episode {
    return Episode(
        id = id,
        name = name,
        seasonNumber = episode.filter { it.isDigit() }.take(2).toInt(),
        episodeNumber = episode.filter { it.isDigit() }.takeLast(2).toInt(),
        airDate = air_date,
        characterIdsInEpisode = characters.map {
            it.substring(startIndex = it.lastIndexOf("/") + 1).toInt()
        }
    )
}
```

**Sealed class als alternatief voor enum** (singleton-objecten met eigen waarden; mapping vanuit het remote-model): (dia 13)
```kotlin
sealed class CharacterStatus(val displayName: String) {
    object Alive : CharacterStatus("Alive")
    object Dead : CharacterStatus("Dead")
    object Unknown : CharacterStatus("Unknown")
}

fun RemoteCharacter.toDomainCharacter(): Character {
    val characterStatus = when (status.lowercase()) {
        "alive" -> CharacterStatus.Alive
        "dead" -> CharacterStatus.Dead
        else -> CharacterStatus.Unknown
    }
    // idem CharacterGender
    return Character(…)
}
```

**Foutafhandeling in Ktor Client** (dia 14)
```kotlin
sealed interface ApiOperation<T> {
    data class Success<T>(val data: T) : ApiOperation<T>
    data class Failure<T>(val exception: Exception) : ApiOperation<T>
    // …
}

private inline fun <T> safeApiCall(apiCall: () -> T): ApiOperation<T> {
    return try {
        ApiOperation.Success(data = apiCall())
    } catch (e: Exception) {
        ApiOperation.Failure(exception = e)
    }
}

private suspend fun getEpisode(episodeId: Int): ApiOperation<Episode> {
    return safeApiCall {
        client.get("episode/$episodeId")
            .body<RemoteEpisode>()
            .toDomainEpisode()
    }
}
```

**ViewModel + `viewModelScope.launch`** – view state als sealed type (Loading → Success/Error; screenshots van laadscherm en detailscherm): (dia 17, afbeelding)
```kotlin
class CharacterDetailsViewModel @Inject constructor(
    private val characterRepository: CharacterRepository
) : ViewModel() {
    private val _internalStorageFlow = MutableStateFlow<CharacterDetailsViewState>(
        value = CharacterDetailsViewState.Loading
    )
    val stateFlow = _internalStorageFlow.asStateFlow()

    fun fetchCharacter(characterId: Int) = viewModelScope.launch {
        _internalStorageFlow.update { return@update CharacterDetailsViewState.Loading }
        characterRepository.fetchCharacter(characterId).onSuccess { character ->
            // … dataPoints opbouwen
            _internalStorageFlow.update {
                return@update CharacterDetailsViewState.Success(
                    character = character,
                    characterDataPoints = dataPoints
                )
            }
        }.onFailure { exception ->
            _internalStorageFlow.update {
                return@update CharacterDetailsViewState.Error(
                    message = exception.message ?: "Unknown error occurred"
                )
            }
        }
    }
}
```

**Compose-decompositie** (dia 18)
```kotlin
LazyColumn {
    item { … }
    item { … }        // Image
    items(viewState.characterDataPoints) {
        Spacer(modifier = Modifier.height(32.dp))
        DataPointComponent(dataPoint = it)
    }
    item { … }        // Button
}

data class DataPoint(val title: String, val description: String)

@Composable
fun DataPointComponent(dataPoint: DataPoint) {
    Column {
        Text(text = dataPoint.title, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = RickAction)
        Text(text = dataPoint.description, fontSize = 18.sp, color = RickTextPrimary)
    }
}
```

**Coil – images downloaden** (coil-kt.github.io/coil/compose) (dia 19)
- Vroeger Glide of Picasso, nu meestal Coil. `SubcomposeAsyncImage` kan t.o.v. `AsyncImage` een eigen `loading`-slot tonen:
  ```kotlin
  @Composable
  fun CharacterImage(imageUrl: String, modifier: Modifier = defaultModifier) {
      SubcomposeAsyncImage(
          model = imageUrl,
          contentDescription = "Character image",
          modifier = modifier,
          loading = { LoadingState() }
      )
  }
  ```
- Overzicht image-loading-libraries: medium.com/intuition/android-image-loading-libraries-glide-picasso-fresco-and-coil-f8a61008aeb9. (notities dia 19)

**Type-safe navigation** – SimpleRick gebruikt Navigation 2; de dia toont string-routes (`"character_details/{characterId}"` + `navArgument`) naast type-safe `composable<CharacterDetailsRoute> { backStackEntry -> backStackEntry.toRoute() }` met `@Serializable data class CharacterDetailsRoute(val characterId: Int)`. (dia 20)

**Verder leerzaam in SimpleRick** (dia 21): `LazyVerticalGrid` (HomeScreen), horizontal scroll, custom paging (video), zoeken, filteren, bv. `characters.map { it.status }.toSet().toList().sortedBy { it.displayName }`; zoekscherm met filter-chips per status. (dia 21, afbeelding)

**Incident-app** doorlopen (schermen Lijst/Kaart/Profiel, accountoverzicht met "Mijn incidenten"). (dia 22, afbeelding)

**Threads en coroutines**
- Doel in Android: de app responsive houden en de main (UI) thread ontlasten; werk dat niet voor de UI-thread is (database, API-calls) in een andere thread. Threads kosten relatief veel overhead om te starten; coroutines zijn een lichtgewicht manier voor non-blocking code. (dia 25) Een coroutine is niet aan één thread gebonden: hij kan suspenden en op een andere thread verdergaan, en wordt beheerd door de Kotlin-runtime, niet door het OS; bij suspenden gaat de thread terug naar de pool. (notities dia 25)
- Thread-states: New → Runnable ⇄ Running (JVM-scheduler) → Terminated; Running → Blocked door een blocking call (sleep, synchronisatie) is wat de developer bepaalt. (dia 26; notities dia 26)
- Begrippen: **Job** = cancelbare unit of work (bv. van `launch()`); **CoroutineScope** = `launch()` en `async()` zijn extensions erop; **Dispatcher** = bepaalt de thread: `Main` altijd de main thread, `Default`/`IO`/`Unconfined` andere threads. (dia 27)
- `CoroutineScope.launch(context = EmptyCoroutineContext, start = CoroutineStart.DEFAULT, block: suspend CoroutineScope.() -> Unit): Job`; binnen een scope worden exceptions opgevangen en kunnen alle (coöperatieve) coroutines gecanceld worden. `CoroutineStart`: `DEFAULT`, `LAZY`, `ATOMIC`, `UNDISPATCHED`. (dia 28) `GlobalScope` heeft beperkt nut (alleen top-level achtergrondprocessen die de hele app-levensduur leven) en vraagt `@OptIn(DelicateCoroutinesApi::class)`. (notities dia 28)
- Suspend functions roep je aan vanuit andere suspend functions of binnen een `CoroutineScope`; `launch` e.d. heten coroutine builders: (dia 29)
  ```kotlin
  fun main() = runBlocking { // this: CoroutineScope
      launch {
          delay(1000L)       // non-blocking
          println("World!")
      }
      print("Hello ")
  }
  ```
  `runBlocking` is een brug tussen blocking code en coroutines; vermijden in productie, in tests liever `runTest`. `launch` is "fire and forget". (notities dia 29)
- **`viewModelScope`**: elke ViewModel heeft de property `viewModelScope: CoroutineScope`; coroutines erin worden automatisch gecanceld bij `onCleared()`. (dia 30)
  ```kotlin
  class MyViewModel : ViewModel() {
      init {
          viewModelScope.launch {
              // Coroutine that will be canceled when the ViewModel is cleared.
          }
      }
  }
  ```
- Dispatcher kiezen: `viewModelScope.launch(Dispatchers.IO) { … }`, of binnen het launch-block wisselen met `withContext(Dispatchers.IO) { … }`. `Default` = CPU-intensief (bv. JSON parsen, sorteren; de meeste Kotlin-libraries doen dit al), `IO` = disk- en netwerk-I/O (Retrofit doet dit al), `Main` = UI en kort werk. (dia 31, afbeelding; notities dia 31)

**Unit 5 / Mars Photos**
- Huiswerk/doorwerken t/m **Unit 5**, pathway 1 *Get data from the internet*: coroutines voor async taken; Mars Photos gebruikt Retrofit + kotlinx.serialization, als alternatief kun je Ktor `HttpClient` gebruiken. (dia 23–24)
- Retrofit of Ktor Client? Retrofit: veel gebruikt, ook in de huidige codelabs, **niet bruikbaar voor KMP**. Ktor: bouwt op Kotlin-libraries (coroutines), **wel KMP**. (dia 32)
- Codelab *Add repository and manual DI* (Unit 5 pathway 2): leerzaam om DI een keer handmatig uit te werken, plus een repository-test met fake data. Voor: `MarsApi.retrofitService.getPhotos()` direct in de ViewModel; na: `marsPhotosRepository.getMarsPhotos()`. (dia 33, afbeelding) Video MAD Skills *Architecture: The Data Layer*. (dia 33, afbeelding)

**Architectuur proftaak** (dia 34): bestudeer met je profgroep developer.android.com/topic/architecture en *Crash course on the Android UI layer* deel 1 en 2 (medium.com/bumble-tech). Voor registratie en inloggen: Credential Manager (developer.android.com/identity/sign-in/credential-manager, pl-coding.com/2024/10/28/credential-manager).

### Aanvulling (niet uit de slides)
- [Projectkeuze] Waar deze slides afwijken van een oplossing die het project al heeft, houdt het project zijn eigen oplossing aan; de slide-variant is dan alleen ter info. Bijvoorbeeld: Hilt → Koin, Navigation 2 → Navigation 3, `ApiOperation`/`safeApiCall` → `expectSuccess` + `Loader.load()`/`submit()`, remote/domain-mapping → gedeelde `contracts`.
- [Projectkeuze] `field = MutableStateFlow<…>(…)` i.p.v. `_uiState`/`asStateFlow()` zoals dia 17: explicit backing field uit les 9 dia 14 (*Uit de slides*). De overige UiState-afspraken (sealed UiState per laadscherm, ViewModel per flow, `SavedStateHandle`) komen uit de gastles state management van Dave Leeds (zie *Les 11 – Gastles*, dia 48, 53, 55–58). Uitwerking: `.claude/uistate.md`.
- [Let op: bronnen verschillen] Dia 31 zegt "Main: executie op IO thread"; de notities (en dia 27) zeggen terecht dat `Dispatchers.Main` op de main thread draait. Wij volgen de notities.
- [Let op: bronnen verschillen] Dia 2 is een planning van een vorig jaar (inleveren 19-01-2025). De onderwerpen van les 11 (Ktor Client en Coil) en les 12 (data persistence) kloppen wel (bevestigd door de gebruiker, 2026-12-02); de data en de rest van dia 2 niet. Voor de overige lessen houden we Les 10 dia 2 aan.
- [Let op: bronnen verschillen] SimpleRick (dia 15–20) gebruikt Hilt (`@Inject`) en Navigation 2; volgens les 8 dia 47 en les 10 gebruiken wij Koin en Navigation 3 (de notities van dia 10 zeggen dat ook).
- [Projectkeuze] Onze app heeft de lagen van dia 4/9 al: `api/` (`createApiClient()` in `ApiClient.kt` met `defaultRequest` naar `localhost:8080`, vergelijkbaar met dia 6; afwijkend van `10.0.2.2` uit de slides werkt dat via `adb reverse` op emulator én tablet (bron: `NetworkConfig.kt` in `voorbeelden.md`; zie `.claude/device-testing.md`); `AuthRepository` als repository), `ui/viewmodels/` met `viewModelScope.launch` en `StateFlow` (dia 17, 30), Koin-modules in `dependencies/`. De `HttpClient` gebruikt `DefaultJson`, zodat de JSON gelijk is aan de server; geen eigen `Json { … }` zoals dia 6.
- [Projectkeuze; Extern: Ktor-docs *Response validation*] Fouten: de `HttpClient` heeft `expectSuccess = true`, dus elke niet-2xx-status gooit een `ResponseException` (standaard gooit Ktor Client niets bij 4xx/5xx). Repositories vangen niets; de ViewModel vangt via `Loader.load()`/`submit()` en `errorMessage()` maakt er een `StringResource` van, i.p.v. een `ApiOperation`-wrapper zoals dia 14. Waarom: één plek voor foutteksten (NL/EN) en geen statuscheck per request. Uitwerking: `.claude/api.md`.
- [Projectregel] Remote- vs domeinmodel (dia 12): onze API-modellen staan in `contracts` en worden door server en app gedeeld, dus voor de eigen API is geen remote-mapping nodig. Mapping naar UI-modellen gebeurt in `shared/src/ui/models/`; RDW-mapping zit op de server (zie `decisions.md`).
- [Repo: pjfmast/ktor-android-incident-demo @ 4c7a26d] Waarschijnlijk de Incident-app van dia 22 (zelfde schermen Lijst/Kaart/Profiel); de link staat niet in de slides. Code: `voorbeelden.md` → *ktor-android-incident-demo*.
- [Extern: ktor.io/docs/client-engines.html] Ktor Client kiest per platform een engine (OkHttp op Android, Darwin op iOS); onze `shared/module.yaml` heeft beide. Coil heeft een KMP-versie (Coil 3, `io.coil-kt.coil3`). [Projectkeuze] Toegevoegd voor auto-foto's (2026-12-20): `coil-compose` + `coil-network-ktor3`, zie hieronder.
- [Extern: coil-kt.github.io/coil/compose/] Carrousel (`PhotoCarousel`) gebruikt `SubcomposeAsyncImage` met `loading`-slot zoals dia 19. In lijsten (`PhotoListRow`) gebruiken we `AsyncImage`: volgens de Coil-docs is "Subcomposition is slower than regular composition" en dus minder geschikt voor lazy lists. Het placeholder-icoon ligt onder de foto, zodat het zichtbaar blijft tijdens laden en zonder foto. De lijst laadt per auto `GET /cars/{id}/cover` (eerste foto), zodat de ViewModels geen extra requests doen. Bronnen: `.claude/informatie/bronnen.md` (29–31).
- [Extern: coil-kt.github.io/coil/network/] `coil-network-ktor3` gebruikt een eigen `HttpClient` (zonder ons token) en de Ktor-engine die al per platform in `shared/module.yaml` staat. Foto-URL's zijn daarom publiek; absolute URL via `serverUrl()`/`coverUrl()` in `ApiClient.kt` (`.claude/api.md`).

## Les 11 – Gastles (Dave Leeds, state management)

Bron: `AIP - Les 11 Compose State.pptx` (74 dia's + sprekersnotities; spreker Dave Leeds, TypeAlias Studios), verwerkt 2026-12-08. **Gastles, geen lesstof van de docent**: bij een conflict gaan de docentslides voor (zie leeswijzer). Niet opgenomen: dia 1 (titel), 47 (pauze), 68 (contact). Dia 69–74 zijn bonusdia's over flows.

### Uit de gastles

**Reactieve UI en UDF**
- Traditionele UI: elk event (`onSignIn()`, `onProfileSaved()`, `onTokenExpired()`) moet elk label kennen dat het bijwerkt; mis je er één, dan klopt de UI niet. (dia 4–10)
- Reactief: één **authority** (single source of truth, bv. een `User`-object) houdt de state; de rest reageert erop. In Compose observeert de runtime de state, de UI leest alleen; alleen wat veranderd is wordt opnieuw getekend. (dia 11–17)
- **Unidirectional Data Flow**: *state flows down, events flow up*; een nieuw label dat dezelfde state leest "werkt gewoon". (dia 19–22)

**Composition en `remember`**
- Een composable is een echte Kotlin-functie, maar de Compose runtime roept hem aan bij state-wijzigingen, niet jij. Elke aanroep is een **node** in de composition tree (één functie twee keer aangeroepen = twee nodes). Eerste keer = initial composition, daarna recomposition: zelfde node, zelfde code, opnieuw uitgevoerd. (dia 23–27)
- `val`/`var` in een composable leven één run lang; dure berekeningen dus in `remember` (gescoped aan de node, niet aan de aanroep). Met een key wordt opnieuw berekend als de key verandert: (dia 28–32)
  ```kotlin
  @Composable
  fun EmailField(email: String, pattern: String) {
      val emailRegex = remember(pattern) { Regex(pattern) }
      val isValid = emailRegex.matches(email)
  }
  ```
- Een `var score = 0` werkt niet: wijzigen triggert geen recomposition, en een recomposition zet hem terug op 0. Je hebt **beide** nodig: `remember` (zelfde state-object over recompositions) en `mutableStateOf` (observable, triggert recomposition): `var score by remember { mutableStateOf(0) }`. (dia 34–35)
- `mutableStateOf` ziet alleen een nieuw object, geen wijziging erin: `teams.add("Campers")` → geen recomposition; `teams = teams + "Campers"` → wel. Compose werkt het best met immutable types (primitieven, data classes met alleen `val`). (dia 36)

**Configuration changes en process death**
- Bij rotatie vernietigt Android de hele Activity, en daarmee de Composition en alle `remember`-state. `rememberSaveable` bewaart de waarde ook buiten de Activity en zet hem terug in de nieuwe Composition. (dia 37–41)
- `rememberSaveable { }` voor simpele waarden (getallen, strings, op Android `@Parcelize … : Parcelable`); `rememberSerializable { }` voor eigen `@Serializable` types (kotlinx.serialization, werkt in Multiplatform). (dia 42)
- Process death: **system-initiated** (app op de achtergrond, OS heeft geheugen nodig) → saved state wordt teruggezet; **user-initiated** (app weggeswipet) → saved state wordt weggegooid. (dia 43)
- Let op: een reboot wist saved state; saved state staat buiten je app, dus geen `rememberSaveable` voor gevoelige data (wachtwoorden, private keys), dan gewoon `remember`. (dia 44; notities dia 44)

**Survival rules** (dia 45, 54, 59)

| | Recomposition | Config change | System process death | User process death |
|---|---|---|---|---|
| `remember` | ✓ | ✗ | ✗ | ✗ |
| `rememberSaveable` / `rememberSerializable` | ✓ | ✓ | ✓ | ✗ |
| ViewModel | ✓ | ✓ | ✗ | ✗ |
| ViewModel + `SavedStateHandle` | ✓ | ✓ | ✓ | ✗ |

Niets hiervan overleeft dat de gebruiker de app sluit. (dia 59)

**ViewModels**
- Complexe UI-state (veel waarden, waarden die samen veranderen, data die naar een server gaat) → state uit de composables halen naar een state holder zoals een ViewModel. (dia 46)
- Meestal **één ViewModel per scherm**; voor een reeks verwante schermen (bv. aanmelden: naam → e-mail → wachtwoord) **één ViewModel per flow** (`SignUpViewModel`). (dia 48)
- Houd een grens: `val score = mutableStateOf(0)` in de ViewModel koppelt hem aan Compose; `val score: StateFlow<Int>` heeft geen Compose-imports nodig. (dia 49)
- `StateFlow` heeft altijd een actuele waarde: push (nieuwe waarden naar elke subscriber) en pull (`score.value`). In de UI: `val score by viewModel.score.collectAsState()`; events gaan omhoog (`updateScore(40)`). (dia 50–51)
- `collectAsState()` blijft ook op de achtergrond collecten; `collectAsStateWithLifecycle()` pauzeert als de app niet zichtbaar is en werkt ook in Compose Multiplatform. Vooral nuttig als de flow constant waarden uitstuurt. (dia 52; notities dia 52)
- ViewModel overleeft geen process death; met `SavedStateHandle` wel: `state.getMutableStateFlow("score", 0)` geeft een `StateFlow` die door saved state gedekt is. (dia 53)
- **UiState** per ViewModel als sealed type met subtypes **Idle** (nog niets geladen, knop "Load match"), **Loading** (spinner), **Success** (data tonen), **Error** (melding + Retry); het scherm toont per subtype iets anders. Varianten (geneste of top-level type, generiek, Idle en Error samengevoegd, fouten in een lijst) zijn allemaal prima; het patroon is gebruikelijk bij laden van netwerk/bestand of lange berekeningen. (dia 55–58; notities dia 58)

**Duurzame opslag** (vooruitblik op les 12)
- **Lokale database** als authority: de database stuurt wijzigingen als `Flow<Score>` naar de UI, writes (`save(score)`) gaan omhoog. (dia 60)
- **Remote service**: data op elk apparaat (telefoon, tablet, web-app). (dia 61)
- **Local + remote**: remote data syncen naar een lokale database; de UI leest uit de database (authority), zodat de app on- en offline werkt. (dia 62)

**Tips voor werken met AI-agents** (dia 63–67)
- Agents volgen de patronen die ze in de code vinden. Nieuw project: wees gedetailleerd in prompts tot de patronen staan, of schrijf de eerste features zelf. (dia 64)
- Codekwaliteit telt nog steeds: schone code is minder lezen (en minder tokens) voor mens én agent; duplicatie kost meer. (dia 65)
- Houd zelf het stuur: AI kent je gebruikers en domein niet en weet niet welke data gevoelig is; bouw apps die netwerk, batterij en data van gebruikers respecteren. (dia 66–67)

**Bonus: flows** (dia 69–74)
- **Cold flow** (`flow { }`, operators): start pas bij collect, elke collector een eigen run. **Hot flow** (`StateFlow`, `SharedFlow`): draait ook zonder collectors, alle collectors delen één stroom. (dia 70)
- `StateFlow` heeft altijd een waarde en een late collector krijgt meteen de huidige; `SharedFlow` heeft standaard geen waarde, een late collector krijgt alleen wat daarna komt → geschikt voor eenmalige events (snackbar); optioneel `replay`. (dia 71; notities dia 71)
- Operators (`map`, `filter`, `combine`, `onEach`) geven een gewone, cold `Flow` terug zonder `value`; daarom vraagt `collectAsState()` dan een initiële waarde. (dia 72; notities dia 72)
- Terug naar een `StateFlow` met `stateIn`: (dia 73)
  ```kotlin
  class ScoreViewModel : ViewModel() {
      private val score = MutableStateFlow(0)
      val label: StateFlow<String> = score
          .map { "Score: $it" }
          .stateIn(
              scope = viewModelScope,
              started = SharingStarted.WhileSubscribed(5_000),
              initialValue = "Score: 0",
          )
  }
  ```
- Waarom `WhileSubscribed(5_000)`: `WhileSubscribed()` stopt en herstart de upstream bij elke rotatie; `Eagerly` stopt nooit, ook niet op de achtergrond; 5 s overbrugt een config change (ruim onder een seconde) en stopt 5 s nadat de gebruiker weg is. (dia 74; notities dia 74)

### Aanvulling (niet uit de gastles)
- [Let op: bronnen verschillen] De gastles gebruikt in het voorbeeld `collectAsState()` (dia 51); de docent raadt `collectAsStateWithLifecycle()` aan (les 10 dia 6). Wij volgen de docent; de gastles zegt dat zelf ook voor flows die constant waarden sturen (dia 52).
- [Projectkeuze] Onze UiState-afspraken (sealed UiState per laadscherm, ViewModel per flow, `SavedStateHandle`, geen wachtwoord of token in `SavedStateHandle`) volgen deze gastles; uitwerking in `.claude/uistate.md`.

## Les 12 – Data persistence (Room, key-value), design patterns

Bron: `AIP Les 12.pptx` (41 dia's + sprekersnotities), verwerkt 2026-12-08. Niet opgenomen: dia 1 (titel), dia 2 (planning, zie *Planning & werkwijze P2*), dia 41 (afsluiting).

### Uit de slides

**Programma** (dia 3): inleiding data persistence met Room; codelab Inventory app doorlopen en aanpassen voor KMP / Room 3.0 (Room-componenten Entity en DAO, singleton pattern voor de database-instantie, repository); multiplatform-settings voor een highscore in Unscramble; daarna in profgroepjes Android Basics with Compose Unit 6 en lokale opslag in de eigen app.
- Tip: **klibs MCP Server** (github.com/JetBrains/klibs-io/tree/master/integrations/mcp), in IntelliJ toe te voegen onder Tools → AI Assistant → Model Context Protocol (`https://api.klibs.io/mcp`). (dia 4; dia 4, afbeelding)

**Twee soorten persistente data** (dia 5, 15; developer.android.com/training/data-storage in notities)
- **Room**: gestructureerde data in een private lokale database; abstractielaag boven SQLite, vergelijkbaar met Exposed; compile-time verificatie van SQL-queries; Android-richtlijn: altijd Room i.p.v. SQLite; recent ook voor KMP: **Room 3.0**. Alternatief: SQLDelight.
- **Key/value**: ongestructureerde primitieve data in key-value-paren, geen schema of type safety; voor simpele opslag / preferences. KMP-opties: **multiplatform-settings** (klibs.io/project/russhwolf/multiplatform-settings), alternatief Preferences DataStore.

**Room – stappenplan** (codelab *Persist data with Room*, Unit 6 pathway 2) (dia 6–7)
1. **Entity** met annotaties `@Entity`, `@PrimaryKey`, `@ColumnInfo(name = "sql_table_name")`; de klassenaam is de tabelnaam, velden zijn kolommen, instanties zijn rijen. (dia 6; dia 7, afbeelding)
2. **DAO** (Data Access Object): interface of abstract class met `@Query`, `@Insert`, `@Update`, `@Delete`. (dia 6)
3. **RoomDatabase**: toegang tot één of meer DAO's, als singleton. (dia 6)
```kotlin
import androidx.room3.Entity
import androidx.room3.PrimaryKey

@Entity(tableName = "items")
data class Item(…)

@Dao
interface ItemDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(item: Item)
}

@Database(entities = [Item::class], version = 1, exportSchema = false)
abstract class InventoryDatabase : RoomDatabase() { … }
```
(dia 7, afbeelding)
- Architectuur in het codelab: `ViewModel → ItemsRepository → ItemDao → Room/SQLite`. (dia 6)
- DAO = onderdeel van Room: de databasebewerkingen als Kotlin-functies met SQL-annotaties. `ItemDao`: `@Insert`/`@Update`/`@Delete` als `suspend`-functies; `@Query` om te lezen: `getItem(id): Flow<Item?>`, `getAllItems(): Flow<List<Item>>`. Room genereert de implementatie via KSP en controleert de SQL tijdens de build. (notities dia 6)
- Repository = geen onderdeel van Room maar een architectuurpatroon: ViewModels komen alleen via de repository bij de data. `ItemsRepository` is het contract (`getItemStream`, `getAllItemsStream`, `insertItem`, `updateItem`, `deleteItem`); `OfflineItemsRepository` geeft elke aanroep door aan de `ItemDao`. (notities dia 6)

**Singleton voor de database**
- Double-checked locking, "de Java-manier"; vraag: waarom hier geen Kotlin `object`? (dia 8)
  ```kotlin
  companion object {
      @Volatile
      private var Instance: InventoryDatabase? = null

      fun getDatabase(context: Context): InventoryDatabase {
          // 1. eerste controle (zonder lock): geen lock-overhead na initialisatie
          return Instance ?: synchronized(this) {
              // 2. tweede controle (binnen de lock): voorkomt dubbele creatie
              Instance ?: Room.databaseBuilder(context, InventoryDatabase::class.java, "item_database")
                  .build()
                  .also { Instance = it }
          }
      }
  }
  ```
- Waarom: zonder synchronisatie kunnen twee threads allebei een database bouwen (race condition); de hele methode `@Synchronized` maken laat elke aanroep op een lock wachten. Eerste check = snel pad, tweede check = de thread die als tweede de lock krijgt hergebruikt het resultaat. `@Volatile` is nodig voor zichtbaarheid tussen CPU-caches en tegen instruction reordering (anders kan een thread een half-geïnitialiseerd object zien). (notities dia 8)
- Nettere oplossing bij handmatige DI: `by lazy` doet de dubbele check zelf (standaard `LazyThreadSafetyMode.SYNCHRONIZED`), uitgestelde initialisatie + thread safety; in een klasse die al uniek is (`Application`, `AppContainer`) levert dat een singleton op: (dia 9, 32; notities dia 9)
  ```kotlin
  interface AppContainer {
      val itemsRepository: ItemsRepository
  }

  class AppDataContainer : AppContainer {
      private val database: InventoryDatabase by lazy { getInventoryDatabase() }
      override val itemsRepository: ItemsRepository by lazy { OfflineItemsRepository(database.itemDao()) }
  }
  ```
- `by lazy`: het blok draait alleen bij de eerste toegang (`val groet: String by lazy { println("Berekenen..."); "Hallo" }` print "Berekenen..." één keer). (dia 32)

**Flow en StateFlow** (developer.android.com/kotlin/flow, kotlinlang.org/docs/coroutines-flow.html)
- Een `Flow` is een cold, lazy stroom van waarden van één type, tenzij omgezet naar een hot flow met `stateIn`/`shareIn`. Intermediate operators: `map`, `filter`, `filterNotNull`, `onEach`, …. Room emit het queryresultaat bij elke tabelwijziging. Collecten in dit project: `stateIn`, `first()` / `collectAsState`. Keten: Composable ← StateFlow ← `stateIn` ← `map` ← repository-Flow (Room). (dia 10)
- De emit-code genereert Room via KSP (geen eigen `flow { emit(…) }`); de repository geeft de Flow alleen door. Room emit bij elke wijziging in de tabel, ook als het bekeken item niet verandert; een gelijke waarde stuurt de StateFlow niet door. (notities dia 10)
- `StateFlow` is hot: collecten start geen producer-code; heeft altijd precies één waarde, ondersteunt meerdere observers en geeft bij subscribe altijd de laatste waarde; met `stateIn` + `WhileSubscribed` draait de upstream alleen zolang er gecollect wordt. (dia 11)
- Room observeren in een ViewModel: (dia 12)
  ```kotlin
  val uiState: StateFlow<ItemDetailsUiState> =
      itemsRepository.getItemStream(itemId)            // Flow<Item?>
          .filterNotNull()                             // → Flow<Item>
          .map {                                       // → Flow<ItemDetailsUiState>
              ItemDetailsUiState(outOfStock = it.quantity <= 0, itemDetails = it.toItemDetails())
          }.stateIn(                                   // cold Flow → hot StateFlow
              scope = viewModelScope,
              started = SharingStarted.WhileSubscribed(TIMEOUT_MILLIS),
              initialValue = ItemDetailsUiState()
          )
  ```
  Bij een korte onderbreking (configuration change) blijft de upstream actief; downstream: `collectAsStateWithLifecycle()` in `ItemDetailsScreen`. (dia 12) Na een delete stuurt Room `null`, die `filterNotNull()` overslaat; `TIMEOUT_MILLIS = 5_000L` in het companion object; `initialValue` geeft de StateFlow meteen een waarde vóór Room de eerste levert. (notities dia 12)
- **Live observeren vs eenmalig lezen**: (dia 13)

  | | `ItemDetailsViewModel` | `ItemEditViewModel` |
  |---|---|---|
  | Patroon | observeren (live) | eenmalig lezen: werkkopie |
  | Operator | `stateIn(…)` | `first()` in `init` |
  | Room-observatie | voortdurend | één keer, alleen eerste waarde |
  | Type uiState | `StateFlow` (via `stateIn`) | `StateFlow`, intern `MutableStateFlow` |
  | Eigenaar van de state | Room-database | ViewModel |
  | Toepassing | (live) data tonen | data bewerken (formulier) |

- Room-use-cases voor de proftaak (Rent my car): historie van reserveringen, favoriete locaties/auto's, in het algemeen data caching voor de gebruiker. (dia 14)

**Key-value: multiplatform-settings** (dia 16)
- Key-value-paren van primitieve types (`Boolean`, `Int`, `Long`, `Float`, `Double`, `String`), bv. `HIGH_SCORE: 80`, `HIGH_SCORE_DATE: "2026-12-08T11:08"`. In de demo staat dit in `shared/src/data/HighScoreRepository.kt` (+ `DateTimeUtils.kt`). (dia 16; dia 16, afbeelding)
  ```kotlin
  const val KEY_HIGH_SCORE = "HIGH_SCORE"
  const val KEY_HIGH_SCORE_DATE = "HIGH_SCORE_DATE"
  private val settings: Settings = Settings()

  val hasPreviousHighScore = settings.hasKey(KEY_HIGH_SCORE)
  val previousHighScore = settings.getInt(KEY_HIGH_SCORE, 0)
  val isNewRecord = !hasPreviousHighScore || updatedScore > previousHighScore
  if (isNewRecord) {
      settings.putInt(KEY_HIGH_SCORE, updatedScore)
      settings.putString(KEY_HIGH_SCORE_DATE, currentTimestamp)
  }
  ```
- Demo: highscore (multiplatform-settings) en animatie in de codelab-app Unscramble. (dia 17)

**Huiswerk / doorwerken t/m Unit 6** (dia 18–19): pathway 1 *Introduction to SQL* (voorkennis, snel scannen); pathway 2 *Use Room for data persistence* (Flow, Room, design patterns Singleton en ViewModel factory; toepassen voor Room 3); pathway 3 *Store and access data using keys with DataStore* (alternatief: multiplatform-settings).

**Design patterns – korte inleiding** (dia 20–40; verder lesmateriaal op Brightspace)
- Onderwerpen: Strategy, Singleton, Observer, (Factory method), Abstract Factory; welke kom je tegen in het Android-platform? (dia 20)
- OO-basisprincipes: **abstraction** (details verbergen achter interfaces), **encapsulation** (data afschermen, toegang beperken), **inheritance** (gedrag overerven en overriden), **polymorphism** (subklasse vult de plek van de superklasse in; de gebruiker hoeft de concrete klasse niet te kennen). (dia 21) Voorbeeld encapsulation: backing property `private val _word = MutableLiveData<String>()` + `val word: LiveData<String> get() = _word`. (notities dia 21)
- **SOLID** (Robert C. Martin): Single responsibility (één reden om te wijzigen), Open/Closed (open voor extensie, gesloten voor wijziging), Liskov substitution (afgeleide klassen bruikbaar zonder dat de gebruiker het weet), Interface segregation (geen afhankelijkheid van ongebruikte interfaces), Dependency inversion (beide niveaus hangen af van abstracties; dependency injection). (dia 22)
- Software in de praktijk: onderhoudsfase is veel langer dan ontwikkelfase; ontwerp voor wijzigingen maar loop niet vooruit op speculatieve ontwikkelingen; code wordt vaker gelezen dan geschreven (structuur, goede namen); testcode is waardevol; gebruik standaardoplossingen → design patterns. (dia 23)
- Design pattern = herbruikbare oplossing voor een veelvoorkomend probleem in een context; geen kant-en-klare code maar een solution template en gedeeld jargon; niet zaligmakend, wel een must. Soorten (creational/structural/behavioural) en het GoF-boek (Gamma, Helm, Johnson & Vlissides, 1994). (dia 24–26)
- **Strategy**: familie uitwisselbare algoritmen, los van de client (bv. serialisatie, layout managers, game-algoritmen); voorkom type-checks (`if (x is T)`). Demo: pl.kotl.in/F4S_V7mHa. (dia 27)
- **Singleton** (creational): beperkt het aantal objecten tot (vaak) 1, voor een global point of access: logging, hardware-interfaces, repository (single database instance), caches. Kan bij misbruik een anti-pattern worden. Een naïeve implementatie is niet thread-safe. (dia 28–30) In Kotlin: `object`-declaratie, lazy en thread-safe, maar alleen bruikbaar als de initialisatie geen argumenten nodig heeft (Room heeft een `Context` nodig, vandaar dia 8): (dia 31)
  ```kotlin
  object Database {
      var name = "Database"
      var version = 1
      init { println("Creating database") }
      fun updateVersion() { version++ }
  }
  ```
- **Observer** (behavioural): observable houdt een lijst observers bij en stuurt updates; in Android: lifecycle-awareness, `StateFlow`-properties. (dia 33–36) Kotlin-opzet met een `fun interface IObserver { fun update(newsUrl: String) }` (SAM-conversie) en `interface IObservable` met `observers`, `add()` en `sendUpdateEvent()`. (dia 35)
- **Factory method**: `RecyclerView.Adapter.onCreateViewHolder(parent, viewType)` is abstract, subklassen bepalen welke `ViewHolder` er gemaakt wordt (XML Views). (dia 37; notities dia 37)
- **Builder**: o.a. bij MapLibre Compose (options en configuratie), volgende les. (dia 38)
- In je Android-app: Singleton bij Ktor Client/Retrofit en Room (en mogelijk sensoren); Observer bij lifecycle-aware componenten en observable properties in een ViewModel; Factory method bij `onCreateViewHolder()`; Abstract Factory bij `ViewModelFactory`; Builder bij `IntentBuilder`, Room-database, Map. (dia 39)
- **Verwachting proftaak** (dia 40):
  - Met de voorgeschreven architectuur pas je automatisch enkele design patterns toe; die kun je herkennen en beschrijven.
  - Kies daarnaast met motivatie voor een concreet ontwerpprobleem minimaal één geschikt design pattern en realiseer het.
  - Benoem de belangrijkste OO-ontwerpprincipes en hoe je ze in de proftaak toepast.
  - Iedere student beschrijft 2 design patterns: één die het Android/KMP-framework of een library al toepast, en één die je zelf bewust toepast voor de casus. Binnen een profgroep zijn alle beschreven patterns uniek.

### Aanvulling (niet uit de slides)
- [Let op: bronnen verschillen] De slides nummeren deze les als "les 6" (dia 18–19); in dit bestand is dat les 12.
- [Let op: bronnen verschillen] Dia 10 noemt `collectAsState` als collector, dia 12 `collectAsStateWithLifecycle()`. Wij volgen dia 12 (en les 10 dia 6).
- [Projectregel] De app gebruikt Koin (`.claude/koin.md`), geen handmatige `AppContainer`: de database is `single { }` in een Koin-module (`dependencies/DatabaseModule.kt`) i.p.v. `by lazy` (dia 9, 32) of double-checked locking (dia 8). `Settings` niet: die volgt dia 16 (`private val settings: Settings = Settings()` in de repository).
- [Projectkeuze] Lokale opslag in de app (`.claude/room.md`): de laatste zoekopdracht (filters van Home, per toestel) in Room (`shared/src/db/`, `@Insert(onConflict = REPLACE)` omdat het één rij is); thema en taal met multiplatform-settings in `AppSettingsRepository`. De rest komt van de API. Meer lokale opslag toevoegen is een grotere wijziging: eerst een voorstel (`CLAUDE.md`).

## Les 13 – GPS en Maps (MapLibre, Location)

Bron: twee pptx'en van dezelfde docent (auteur in beide bestanden: Paul de Mast), verwerkt 2026-12-15:
- **AIP** = `AIP Les 13 - MapLibre en Location.pptx` (30 dia's + sprekersnotities): MapLibre Compose, Kotlin Multiplatform, planning van dit schooljaar. **Dit is de lesstof van nu.**
- **FSA** = `FSA Les 13 - Maps and Location (GPS sensor).pptx` (32 dia's + sprekersnotities): Google Maps Compose, Android-only. Ouder: de planning op dia 2 is van 2024–2025 (inleveren 19-01-2025) en het bestand is laatst gewijzigd op 2024-12-17.

Verwijzingen in deze les noemen altijd het deck: `(AIP dia N)` of `(FSA dia N)`. Staan beide erbij, dan staat hetzelfde in beide decks. Bij een verschil gaat AIP voor.
Niet opgenomen: AIP dia 1 (titel), dia 2 (planning, zie *Planning & werkwijze P2*), dia 30 (afsluiting); FSA dia 1 (titel), dia 2 (verouderde planning), dia 32 (afsluiting).

### Uit de slides

**Programma**
- AIP: MapLibre Compose (project aanmaken, kaartopties en camerapositie, tekenen op de kaart, locatiedata en markers, clustering), Maps, Location, GPS (en camera) toepassen in de Incidenten-app, emulator-tooling voor GPS. Oorspronkelijk gebaseerd op *A practical guide to MapLibre Compose* (medium.com/@joy458963214/a-practical-guide-to-maplibre-compose-94a8cb6f79c4). (AIP dia 4)
- FSA: dezelfde opbouw met de `GoogleMap` composable en een API key, toegepast in de Inventory-app (codelab Unit 6). (FSA dia 3)

**Google Maps of MapLibre Compose** (github.com/maplibre/maplibre-compose) (AIP dia 3)

| | Google Maps (Maps SDK en Maps Compose) | MapLibre Compose |
|---|---|---|
| Licentie | Commercieel, gesloten | Open source community project |
| Account/API key | Verplicht, met Google Cloud-project en betaalgegevens | Niet nodig bij gratis tile-bronnen (de demo gebruikt OpenFreeMap) |
| Platforms (Compose) | Alleen Android; voor iOS en web aparte SDK's | Kotlin Multiplatform: Android, iOS, desktop en web met één codebase |
| Kaartdata | Van Google, vast ingebouwd | Kies zelf: OpenStreetMap via OpenFreeMap, MapTiler, Protomaps of eigen tiles |
| Styling | Beperkt via cloud styling of JSON | Volledig vrij via MapLibre Style Spec (JSON); eigen lagen, GeoJSON en data-gedreven styling |

- Toegepast in o.a. github.com/streetcomplete/StreetComplete. (AIP dia 3)
- MapLibre ontstond in 2020 als open-source fork van Mapbox GL, nadat Mapbox zijn licentie had gesloten. (notities AIP dia 3)

#### MapLibre Compose (AIP)

**Stap 1: dependencies** in `libs.versions.toml` van een nieuw KTC-project (maplibre.org/maplibre-compose/getting-started): (AIP dia 5; versie: AIP dia 5, afbeelding)
```toml
[versions]
maplibre-compose = "0.21.0"

[libraries]
maplibre-compose = { module = "org.maplibre.compose:maplibre-compose", version.ref = "maplibre-compose" }
maplibre-compose-material3 = { module = "org.maplibre.compose:maplibre-compose-material3", version.ref = "maplibre-compose" }
…
```

**Stap 2a: `MapState`** – "Holds the observable style, camera, and map operations for one logical map." (AIP dia 6, afbeelding) `baseStyle` heeft meerdere opties; je eigen lagen zet je in de lambda: (AIP dia 6)
```kotlin
val mapState = rememberMapState(
    baseStyle = BaseStyle.Uri("https://tiles.openfreemap.org/styles/liberty"),
    initialCameraPosition = CameraPosition(
        center = avansHA,
        zoom = 12.0,
        pitch = 45.0,
        bearing = 270.0,
    ),
) {
    CampusFillLayer()
    BuildingLayer()
    LocationIndicatorLayer(id = "user-location", locationState = locationState)
}
```

**Stap 2b: `MaplibreMap`** (AIP dia 7)
```kotlin
MaplibreMap(
    modifier = modifier,
    state = mapState,
    interactions = MapInteractions.Standard,
    uiOptions = MapUiOptions.Standard,
) {
    Box(Modifier.fillMaxSize()) {
        OverlayOrnaments(
            locationState = locationState,
            trackingLocation = trackingLocation,
            onTrackingLocationChange = { trackingLocation = it },
        )
    }
}
```
- `interactions`: welke camerabewegingen zijn toegestaan (`Standard`: pan, zoom, rotate, pitch). `uiOptions`: welke gestures, scrolling, key bindings, … zijn toegestaan. KDoc van v0.21.0: "A binding cannot enable a camera movement that MapInteractions disallows." (AIP dia 7)

**Camerapositie**: `CameraPosition(center = avansHA, zoom = 12.0, bearing = 270.0, pitch = 45.0)` (AIP dia 8)
- Zoom: 0 = hele wereld in 512 dp, ±1 wereld, ±5 continent, ±10 stad, ±15 straten, ±20 gebouwen; elk niveau verder is 2x zo groot. (AIP dia 8)
- `bearing` = kijkrichting van de camera, in graden met de klok mee vanaf het noorden. (AIP dia 8) Noord 0°, oost 90°, zuid 180°, west 270°; tilt 0° = recht naar beneden (nadir). (AIP dia 8, afbeelding; FSA dia 10, afbeelding)
- Van Google Maps naar MapLibre: `tilt` → `pitch`, `target` (`LatLng`) → `center` (`Position`). (AIP dia 8)

**Stap 2c: ornaments** (schaalbalk en kompas als overlay; leest de `MapState` via `LocalMapState`): (AIP dia 9)
```kotlin
@Composable
private fun BoxScope.OverlayOrnaments() {
    val mapState = checkNotNull(LocalMapState.current)

    ScaleBar(
        metersPerDp = { mapState.viewport?.metersPerDpAtCenter ?: 0.0 },
        modifier = Modifier.align(Alignment.TopStart),
    )
    DisappearingCompassButton(
        modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(16.dp),
    )
}
```
- `DisappearingScaleBar` verschijnt bij zoomen en verdwijnt weer; `DisappearingCompassButton` verschijnt als de kaart gedraaid of gekanteld is. (AIP dia 9)

**Stap 3: eigen gegevens met GeoJSON** (en.wikipedia.org/wiki/GeoJSON) (AIP dia 10)
- Een GeoJSON-bestand bevat een `FeatureCollection`: een lijst features met elk een **geometry** (waar: `Point`, `LineString`, `Polygon`) en **properties** (wat: willekeurige gegevens). Voorbeeld: alle treinstations van Nederland (ProRail via PDOK, open data): `https://api.pdok.nl/prorail/spoorwegen/ogc/v1/collections/station/items?f=json&limit=1000`.
  ```json
  {
    "type": "Feature",
    "geometry": {
      "type": "Point",
      "coordinates": [
        4.797505832424382,
        51.58491297414899
      ]
    },
    "properties": {
      "name": "Avans Hogeschoollaan",
      "shortName": "HA",
      "description": "In dit gebouw zit ook OpenX"
    }
  }
  ```
- **Let op de volgorde**: GeoJSON gebruikt [lengtegraad, breedtegraad] = [x, y], net als vrijwel alle GIS-software; mensen en Google Maps (`LatLng`) schrijven meestal lat, lon. Gebruik in Kotlin daarom benoemde argumenten: `Position(longitude = …, latitude = …)`. Verwissel je ze in een handgeschreven `.geojson`, dan ligt je marker voor de kust van Somalië in plaats van in Breda.

**Markers** – eigen model omzetten naar een `Feature`: (AIP dia 11)
```kotlin
private val avansHA = Position(latitude = 51.58491297414899, longitude = 4.797505832424382)
private val avansLA = Position(latitude = 51.58568343253529, longitude = 4.791634926186674)
private val avansLD = Position(latitude = 51.58585008956246, longitude = 4.7946282714871895)

private data class Building(
    val position: Position,
    val name: String,
    val shortName: String,
    val description: String? = null,
)

private val buildings = listOf(
    Building(avansHA, "Avans Hogeschoollaan", "HA", "In dit gebouw zit ook OpenX"),
    Building(avansLA, "Avans Lovensdijkstraat LA", "LA", "voltijd technische studies"),
    Building(avansLD, "Avans Lovensdijkstraat LD", "LD", "oa studie chemie en MNEXT"),
)

private fun Building.toFeature(): Feature<Point, JsonObject> =
    Feature(
        geometry = Point(coordinates = position),
        properties = buildJsonObject {
            put("name", name)
            put("shortName", shortName)
            put("description", description)
        },
    )
```
Een source met de features, en een `SymbolLayer` die ze tekent als iconen en/of tekstlabels: (AIP dia 12; AIP dia 12, afbeelding)
```kotlin
@Composable
private fun BuildingLayer() {
    val buildingsSource: GeoJsonSource = rememberGeoJsonSource(
        data = GeoJsonData.Features(
            geoJson = FeatureCollection(features = buildings.map { it.toFeature() }),
        ),
    )

    SymbolLayer(
        id = "building-symbol-layer",
        source = buildingsSource,
        iconImage = image(…),
        iconColor = …
    )
}
```

**Vlak tekenen** met een `FillLayer` (het eerste en laatste punt van de polygon zijn gelijk): (AIP dia 13)
```kotlin
@Composable
private fun CampusFillLayer() {
    val source: GeoJsonSource = rememberGeoJsonSource(
        data = GeoJsonData.Features(
            geoJson = FeatureCollection(features = listOf(campusPolygonFeature())),
        ),
    )

    FillLayer(
        id = "campus-fill-layer",
        source = source,
        color = const(Color(0x334CAF50)),
        outlineColor = const(Color(0xFF2E7D32)),
    )
}

private fun campusPolygonFeature(): Feature<Polygon, JsonObject> =
    Feature(
        geometry = Polygon(
            coordinates = listOf(
                listOf(
                    avansHA, avansLD, avansLA, avansHA,
                ),
            ),
        ),
        properties = buildJsonObject {
            put("name", "Avans campus (demo polygon)")
        },
    )
```

**Zoomen zodat alles zichtbaar is**
- Alleen begin- en eindpunt van een route zijn niet genoeg: de route zelf kan daarbuiten lopen. (AIP dia 14, afbeelding; FSA dia 16, afbeelding)
- MapLibre v0.21: (AIP dia 14)
  - `animateCameraToBounds(boundingBox, fit, animation)` zoomt met animatie op een vak, met de echte grootte van het kaartvlak; tussenliggende zooms (13,4) kunnen en de breedtegraadcorrectie zit erin. `fitCameraToBounds` doet hetzelfde zonder animatie.
  - `CameraFit(fitPadding = DpPadding(...))`: marge in dp per kant, zodat markers uit de rand blijven en er onderaan ruimte is voor een infokaart.
  - `cameraForCoordinates` berekent alleen de camera, zonder hem te verplaatsen.
- Huidige manier volgens de notities (AIP dia 15–16): posities aan `cameraForCoordinates` geven; MapLibre berekent de fit met de echte viewport en padding. De functie is `suspend`, wacht op een viewport en geeft `CameraPosition?` terug: (AIP dia 17; AIP dia 17, afbeelding)
  ```kotlin
  LaunchedEffect(mapState) {
      val camera = mapState.cameraForCoordinates(
          coordinates = buildings.map { it.position },
          fit = CameraFit(
              pitch = 20.0,
              fitPadding = DpPadding.all(24.dp),
          ),
      ) ?: return@LaunchedEffect

      mapState.animateCamera(
          update = camera.copy(zoom = minOf(camera.zoom, 17.0)).toCameraUpdate(),
          animation = CameraAnimation.Fly { duration = 2.seconds },
      )
  }
  ```
  `DpPadding.all` is een eigen extensie: `private fun DpPadding.Companion.all(padding: Dp) = DpPadding(padding, padding, padding, padding)`. (notities AIP dia 17)
- Ook op de dia's: zelf min/max van latitude en longitude bepalen → `BoundingBox` → camera. De notities noemen dat zelf berekenen de manier van de oude MapLibre-versie ("Vroeger"): (AIP dia 15–16)
  ```kotlin
  private fun buildingsToBoundingBox(positions: List<Position>): BoundingBox? {
      if (positions.isEmpty()) return null

      var minLat = Double.POSITIVE_INFINITY
      var maxLat = Double.NEGATIVE_INFINITY
      var minLon = Double.POSITIVE_INFINITY
      var maxLon = Double.NEGATIVE_INFINITY

      for (p in positions) {
          minLat = min(minLat, p.latitude)
          maxLat = max(maxLat, p.latitude)
          minLon = min(minLon, p.longitude)
          maxLon = max(maxLon, p.longitude)
      }

      return BoundingBox(
          southwest = Position(longitude = minLon, latitude = minLat),
          northeast = Position(longitude = maxLon, latitude = maxLat)
      )
  }

  val bounds = buildingsToBoundingBox(buildings.map { it.position })
      ?: return@LaunchedEffect

  mapState.animateCameraToBounds(
      boundingBox = bounds,
      fit = CameraFit(
          pitch = 20.0,
          fitPadding = DpPadding.all(24.dp),
      ),
      animation = CameraAnimation.Fly { duration = 2.seconds },
  )
  ```

**Clustering** – houdt een kaart met heel veel markers overzichtelijk; zie `ClusteredPointsDemo` in github.com/maplibre/maplibre-compose/tree/main/demo-app. (AIP dia 18) De les-demo toont de treinstations als clusters met een aantal. (AIP dia 19, afbeelding)
```kotlin
// 1. Source: clustering aanzetten
val stations = rememberGeoJsonSource(GeoJsonData.Uri(PDOK_STATIONS_URL)) {
    cluster = true
    clusterRadius = 40    // in 1/512 van een tile, niet in dp
    clusterMaxZoom = 11   // boven zoom 11 alleen losse punten
}
// 2. Layers: clusters en losse punten scheiden met een filter
CircleLayer(                                              // bolletje van een cluster
    id = "clusters", source = stations,
    filter = feature.has("point_count"),
    radius = step(feature["point_count"].asNumber(),
        const(14.dp), 25 to const(20.dp), 100 to const(28.dp)),
    onClick = { features -> zoomIn(features.first()); ClickResult.Consume },
)
SymbolLayer(                                              // getal van een cluster
    id = "cluster-counts", source = stations,
    filter = feature.has("point_count"),
    textField = feature["point_count_abbreviated"].convertToString(),
)
CircleLayer(id = "stations", source = stations, filter = !feature.has("point_count"))   // één station
// 3. Klik op een cluster: inzoomen tot het uit elkaar valt
fun zoomIn(cluster: Feature<*, *>) = scope.launch {
    val zoom = mapState.style.sources[stations]?.getClusterExpansionZoom(cluster) ?: return@launch
    val center = (cluster.geometry as Point).coordinates
    mapState.animateCamera(CameraUpdate(center = center, zoom = zoom))
}
```
(AIP dia 20)
- Een cluster is zelf ook een feature, met de properties `point_count` en `point_count_abbreviated` ("1.2k"). `step(...)`: hoe meer punten, hoe groter het bolletje. `getClusterExpansionZoom()` geeft het zoomniveau waarop het cluster uiteenvalt. (notities AIP dia 20)

#### Locatie en permissies

- Declareren in `AndroidManifest.xml` (in de demo: `androidApp/src/AndroidManifest.xml`): (AIP dia 27; AIP dia 27, afbeelding; FSA dia 19)
  ```xml
  <uses-permission android:name="android.permission.ACCESS_FINE_LOCATION"/>
  <uses-permission android:name="android.permission.ACCESS_COARSE_LOCATION"/>
  ```
- Locatie is een **runtime permission** ("dangerous"): bewaakt de privacy, staat in het manifest én de gebruiker moet toestemming geven. Dat vraagt boilerplate; zie developer.android.com/training/permissions/requesting en developer.android.com/training/location/permissions. (AIP dia 24; FSA dia 21) In het systeemvenster kiest de gebruiker *Precise* of *Approximate*, en *While using the app*, *Only this time* of *Don't allow*. (AIP dia 24, afbeelding; FSA dia 21, afbeelding)
- Workflow: 1 declareer in het manifest → 2 ontwerp een UX die zichzelf uitlegt → 3 wacht tot de gebruiker een actie doet die de permissie nodig heeft → 4 al toegestaan? Ja: 8a. Nee: 5a uitleg (rationale) nodig? Zo ja 5b leg uit waarom → 6 vraag de permissie aan → 7 toegestaan? Ja: 8a gebruik de gegevens. Nee: 8b laat de app netjes met minder functionaliteit doorwerken (*gracefully degrade*). (AIP dia 25, afbeelding; FSA dia 22, afbeelding)
- Tip voor Android met Jetpack Compose: accompanist (github.com/google/accompanist/tree/main/permissions). (AIP dia 25; FSA dia 22)
- **MapLibre Compose neemt veel van dit schema over**, in common code voor Android, iOS, web en desktop (maplibre.org/maplibre-compose/location): (AIP dia 26)
  - controleert de permissie, houdt de status bij als Compose-state en vraagt hem aan wanneer jij dat wilt (`locationState::requestPermission`);
  - haalt na toestemming de locatie op en toont die op de kaart (stip en meebewegende camera); regelt de terugval na een weigering.
  - Zelf doen: permissies declareren in `AndroidManifest.xml` (iOS: `Info.plist`) en de UX kiezen die de aanvraag start (maplibre.org/maplibre-compose/location/#request-location-permission); op Android is een uitleg (rationale) aanbevolen.

**Android-only: `FusedLocationProviderClient`** (FSA)
- Heeft `ACCESS_COARSE_LOCATION` of `ACCESS_FINE_LOCATION` nodig. Met alleen coarse krijg je een vervaagde locatie en minder vaak updates; vanaf Android 12 kan de gebruiker coarse afdwingen, dus test dat ook. Op de achtergrond krijg je geen locaties, tenzij met een *foreground location service* of `ACCESS_BACKGROUND_LOCATION`. (FSA dia 18, afbeelding)
- Laatst bekende locatie; kan `null` zijn en willekeurig oud, dus controleer de leeftijd: (FSA dia 20; FSA dia 20, afbeelding)
  ```kotlin
  if (locationPermissionsGranted) {
      val fusedLocationClient: FusedLocationProviderClient = LocationServices.getFusedLocationProviderClient(context)
      fusedLocationClient.lastLocation
          .addOnSuccessListener { location ->
              if (location != null) {
                  val latitude = location.latitude
                  val longitude = location.longitude
                  coordinates = LatLng(latitude, longitude)
                  //…
              }
          }
  }
  ```

#### GPS simuleren in de emulator

- Manier 1: *Extended controls* → *Location* → tab *Routes*: begin en eind kiezen (auto, ov, lopen, fiets), route opslaan, *Playback speed* instellen en **Play route**. (AIP dia 21, afbeelding; FSA dia 27, afbeelding)
- Manier 2: **Import GPX/KML** op dezelfde tab, handig om een wandeling te simuleren. GPX = GPS exchange file, KML = keyhole markup language. (AIP dia 22; FSA dia 28; verschil: support.cluetrust.com/hc/en-us/articles/201688457, notities AIP dia 22)
- GPX-bestand maken: gpx.studio (AIP dia 23) of gpxgenerator.com/m (FSA dia 29). Leg bij de GPX Generator het laatste punt dicht bij het eerste, anders springt de positie aan het eind ineens terug. (FSA dia 29, afbeelding)

#### Google Maps Compose (FSA, Android-only, alleen ter vergelijking)

**Opzet**
- Dependencies (Gradle): `com.google.maps.android:maps-compose:6.4.0`; optioneel `maps-compose-utils:6.4.0` (clustering, Street View-metadata) en `maps-compose-widgets:6.4.0` (schaalbalk). (FSA dia 4)
- API key als `<meta-data android:name="com.google.android.geo.API_KEY" android:value="Aiza…"/>` binnen `<application>`; tip: key in `local.properties` met de secrets-gradle-plugin. (FSA dia 5) Zonder key crasht de app met `java.lang.RuntimeException: API key not found.` (FSA dia 5, afbeelding)
- In Google Cloud *Maps SDK for Android* inschakelen (API Library); verkeer bekijken onder *APIs & Services*. (FSA dia 6–7, afbeelding)

**Kaart met marker** (github.com/googlemaps/android-maps-compose) – `MapProperties` = de kaart zelf (`mapType`, min/max zoom), `MapUiSettings` = de bediening (`mapToolBarEnabled`, `compassEnabled`, `zoomControlsEnabled`). (FSA dia 8) `MapType`: `NORMAL`, `SATELLITE`, `HYBRID`, `NONE`, `TERRAIN`. (FSA dia 8, afbeelding)
```kotlin
@Composable
fun ShowMap(modifier: Modifier = Modifier) {
    var mapProperties by remember {
        mutableStateOf(
            MapProperties(
                mapType = MapType.SATELLITE,
            )
        )
    }

    val avansHA = LatLng(51.58466, 4.797556)
    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(avansHA, 18f)
    }
    val avansHAState = rememberMarkerState(position = avansHA)

    Box(modifier.fillMaxSize()) {
        GoogleMap(
            properties = mapProperties,
            cameraPositionState = cameraPositionState,
        ) {
            Marker(
                state = avansHAState,
                title = "Avans HA",
                snippet = "Marker at Avans Hogeschoollaan"
            )
        }
    }
}
```
(FSA dia 9; op de dia ontbreekt één sluitaccolade)
- Camera met kanteling en richting: `CameraPosition(avansHA, 18f, 45f, 270f)` = target, zoom, tilt, bearing. Zoom 0 = hele wereld in 256dp. (FSA dia 10; FSA dia 10, afbeelding)
- Eigen knoppen wijzigen de state met `copy`: `mapUiSettings = mapUiSettings.copy(zoomControlsEnabled = !mapUiSettings.zoomControlsEnabled)`; zo ook `mapProperties.copy(mapType = …)`. (FSA dia 11)
- Tekenen met `Polyline`, `Polygon` en `Circle` in de `GoogleMap`-lambda, bv. `Polygon(points = polylinePoints, fillColor = Color.Red.copy(alpha = 0.3f))` met een lijst `LatLng`. (FSA dia 12)
- Zoomen naar bounds (hier uit de JSON van een route-API): (FSA dia 17)
  ```kotlin
  val southWest = LatLng(51.587928, 4.799044)
  val northEast = LatLng(51.590473, 4.797588)
  val bounds = LatLngBounds.builder()
      .include(southWest)
      .include(northEast)
      .build()

  MapEffect(key1 = bounds) {
      cameraPositionState.move(
          CameraUpdateFactory.newLatLngBounds(bounds, 64)   // 64 = padding
      )
  }
  ```

**Clustering** – later aan Maps Compose toegevoegd (github.com/googlemaps/android-maps-compose/issues/44). (FSA dia 23) Het item implementeert `ClusterItem`: (FSA dia 25)
```kotlin
data class MyItem(
    val itemPosition: LatLng,
    val itemTitle: String,
    val itemSnippet: String,
    val itemZIndex: Float,
) : ClusterItem {
    override fun getPosition(): LatLng =
        itemPosition

    override fun getTitle(): String =
        itemTitle

    override fun getSnippet(): String =
        itemSnippet

    override fun getZIndex(): Float =
        itemZIndex
}
```
- De demo vult een `mutableStateListOf<MyItem>()` met 100 willekeurige punten rond HA in een `LaunchedEffect(Unit)` (FSA dia 24) en toont ze met `Clustering(items = items, onClusterClick = { …; false }, onClusterItemClick = { …; false }, onClusterItemInfoWindowClick = { … }, clusterItemContent = null)`. (FSA dia 26)

**Toepassing in de Inventory-app** (github.com/pjfmast/fsa-inventory-location-and-map/tree/add-location-and-map) (FSA dia 13)
- De Room-entity `Item` krijgt `val latitude: Double` en `val longitude: Double`. Noem een property niet `long`: dat gaat mis met Room (stackoverflow.com/questions/55436888, youtu.be/0rc75uR0CNs?t=1193). (FSA dia 13)
- `MapViewModel` zet de repository-`Flow` om naar state voor de kaart: (FSA dia 14)
  ```kotlin
  class MapViewModel(itemsRepository: ItemsRepository) : ViewModel() {
      val mapUiState: StateFlow<MapUiState> =
          itemsRepository.getAllItemsStream().map { MapUiState(it) }
              .stateIn(
                  scope = viewModelScope,
                  started = SharingStarted.WhileSubscribed(TIMEOUT_MILLIS),
                  initialValue = MapUiState()
              )

      companion object {
          private const val TIMEOUT_MILLIS = 5_000L
      }
  }

  data class MapUiState(val itemList: List<Item> = listOf())
  ```
- Het scherm tekent per item een marker: `itemList.forEach { Marker(state = MarkerState(position = LatLng(it.latitude, it.longitude)), title = "Name: ${it.name}") }`. (FSA dia 15)

#### Verder lezen en doen

- MapLibre: maplibre.org/maplibre-compose; *Maps with Compose Multiplatform* deel 1 en 2 (medium.com/@youssef.mu.saber/maps-with-compose-multiplatform-part-1-ee328939b913 en …/maps-with-compose-multiplatform-part-2-0f26bb127644). Projecten met een kaart: StreetComplete, github.com/joreilly. De Incidenten-app "wordt deze week gedeeld". (AIP dia 28)
- Google Maps: *How to Build an MVVM Parking Spot Finder with Maps Compose* (youtube.com/watch?v=0rc75uR0CNs), medium.com/@alrodiaz15/google-maps-location-jetpack-compose-36cd3fa617a4, BikeShare van github.com/joreilly. (FSA dia 30)
- Nu: Unit 6 afmaken (indien nog niet gedaan) en location en maps toepassen in je eigen app. UI-testen: developer.android.com/codelabs/jetpack-compose-testing. Na de kerstvakantie geen les meer: proftaak afronden, korte toelichting op de portfolio-oplevering en de assessmentplanning. (AIP dia 29; FSA dia 31)

### Aanvulling (niet uit de slides)
- [Let op: bronnen verschillen] Kaartlibrary: AIP gebruikt MapLibre Compose, FSA Google Maps Compose. AIP is de les van dit jaar en werkt in common code; Google Maps Compose is Android-only (AIP dia 3) en past dus niet in `shared`.
- [Let op: bronnen verschillen] Zoom 0 = de hele wereld in 512 dp bij MapLibre (AIP dia 8), 256 dp bij Google Maps (FSA dia 10). Neem zoomwaarden uit Google Maps-voorbeelden dus niet één op één over.
- [Let op: bronnen verschillen] AIP dia 12 zegt in de tekst dat lagen in de lambda van `MaplibreMap() {}` staan; de code op dia 6 en 12 zet ze in de lambda van `rememberMapState`, en die van `MaplibreMap` bevat op dia 7 en 9 de overlay. Volg de code.
- [Let op: bronnen verschillen] Repo van MapLibre Compose: `maplibre/maplibre-compose` (AIP dia 3–4), `sargunv/maplibre-compose` (notities FSA dia 3). Gebruik de link uit AIP.
- [Let op: bronnen verschillen] `OverlayOrnaments` krijgt op AIP dia 7 drie parameters (`locationState`, `trackingLocation`, `onTrackingLocationChange`), maar heeft op AIP dia 9 geen parameters. De code is dus niet één op één samen te kopiëren.
- [Let op: bronnen verschillen] In de bounds-code van FSA dia 17 ligt `southWest` oostelijker (4.799) dan `northEast` (4.797): de lengtegraden lijken verwisseld. Letterlijk overgenomen.
- [Projectregel] `shared` bevat alleen common code, geen expect/actual: kaart en locatie via MapLibre Compose passen daarin (AIP dia 26). `FusedLocationProviderClient` en accompanist zijn Android-only (FSA dia 18–22) en kunnen niet in `shared`; platformcode hoort in `androidApp`/`iosApp` en gaat via `PlatformSettings` naar `App()`. De manifest-permissies horen in `androidApp/src/AndroidManifest.xml`.
- [Projectregel] De demo-code heeft vaste teksten (`"Toggle MapType"`, `title = "Avans HA"`); bij ons gaan UI-teksten via `stringResource`.
- [Extern: developer.android.com/media/camera/camera-intents, developer.android.com/privacy-and-security/minimize-permission-requests] Camera (AIP dia 4 noemt hem alleen): een foto maken we met de camera-app van het toestel (`rememberLauncherForActivityResult(ActivityResultContracts.TakePicture())` + `FileProvider`), niet met CameraX; Google: "For basic camera actions, use an `Intent`". `CAMERA` staat wél in het manifest en wordt bij de tik op [+ Foto toevoegen] gevraagd volgens de runtime-permission-workflow hierboven (AIP dia 25), omdat de gebruiker die workflow zichtbaar wil hebben (sensoreis). Google noemt de permissie voor de camera-intent niet nodig ("don't declare the `CAMERA` permission" bij `ACTION_IMAGE_CAPTURE`) en waarschuwt: met de permissie in het manifest zonder toestemming geeft de intent een `SecurityException`. Daarom opent de camera pas na toestemming: `AndroidPlatformSettings.rememberTakePhoto` controleert met `ContextCompat.checkSelfPermission`, vraagt anders met `rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission())` en roept bij weigering `onPermissionDenied` aan. EditCar toont dan een dialoog zoals S01b bij locatie (uitleg + [Instellingen] via MapLibre's `rememberSystemSettingsLauncher`); het formulier werkt zonder foto door (*gracefully degrade*). De uitleg (stap 5b) komt na de eerste weigering, precies wanneer Android een rationale adviseert; de tegel zelf legt uit wat hij doet (stap 2). Na de opname verkleinen we naar max. 1600 px (`BitmapFactory` + `inSampleSize`), draaien volgens EXIF (`androidx.exifinterface`) en maken een JPEG (kwaliteit 80), want de server accepteert alleen JPEG ≤ 5 MB.
- [Extern: kotlinlang.org/docs/multiplatform/multiplatform-connect-to-apis.html] De camera is platformcode; JetBrains noemt naast expect/actual en DI ook "different entry points". Wij gebruiken dat al: `PlatformSettings.rememberTakePhoto` (`AndroidPlatformSettings`, iOS nog een lege launcher met `TODO iOS`: `UIImagePickerController` + `jpegData`, zie `TODO.md`). Alle bronnen en de afweging: `.claude/informatie/bronnen.md`.
