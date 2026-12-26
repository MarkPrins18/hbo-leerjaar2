# Testaanpak

Hoe we in dit project testen. Basis voor nieuwe tests en voor de e2e-testskill.
Voorbeeld van alle drie de lagen: `server/test/PhotoUploadTest.kt`.

**De backend (`server`) heeft de drie lagen hieronder; de app (`shared`) heeft Compose UI-tests en een paar unit tests van pure functies** (secties *UI-tests (app)* en *Unit tests (app)*; besluit gebruiker, 2026-12-17, na navraag bij docent Paul; dekt de eis van minimaal 3 UI-tests in `requirements.md`). Unit tests alleen voor pure functies (besluit David, 2026-12-23, onder voorbehoud van het team; vervangt op dit punt het besluit van 2026-12-07). Verder krijgt de app geen tests: geen ViewModel-tests, geen screenshot-tests en geen fakes of test-interfaces. Schrijf ze ook niet als een voorbeeldrepo (`voorbeelden.md`) of de slides ze wel hebben; de rest van de app controleer je met `.\kotlin.bat build` en op een toestel (`device-testing.md`).

## Draaien
- `.\kotlin.bat test` (Linux/macOS: `./kotlin test`). Geen Gradle.
- Servertests staan in `server/test/`, zonder package.
- Eén class: `.\kotlin.bat test -m server --include-classes=PhotoUploadTest`.
- Test-dependencies in `server/module.yaml`: alleen `ktor.server.testHost`. Gebruik `kotlin.test`; geen mock-library, geen `kotlinx-coroutines-test`.

## Drie lagen

| Laag | Wat | Hoe | Snelheid |
|---|---|---|---|
| 1. Validatie / pure functies | `services/CarValidation.kt`, berekeningen | Direct aanroepen, `assertEquals` / `assertFailsWith` | Zeer snel |
| 2. Service | Businesslogica, eigendomscontrole, rollback | Service met fakes via de constructor | Snel |
| 3. Route / e2e | Request-parsing, auth, statuscodes, JSON | `testApplication` met echte app en database | Traag |

Begin bij de laagste laag waar het gedrag zit. Test een regel niet opnieuw in een hogere laag; daar test je alleen dat de lagen goed samenwerken.

## Laag 1: pure functies
- Geen setup nodig. Zie `BonusPointsTest.kt` en `PhotoValidationTest`.
- Test altijd de grenzen: precies op de limiet, één erboven, leeg/nul.
- Controleer het type exception uit `services/Exception.kt`, niet de foutmelding.

## Laag 2: services met fakes
- Repositories zijn interfaces: schrijf een `Fake...Repository` die data in het geheugen houdt.
- Gedeelde testdata en gelijke fakes staan in `server/test/TestData.kt`: `testCar(...)` en `iceCar(...)` (standaardwaarden = de Tesla / VW uit de tests), `FakeCarRepository` (alleen `getCarById`), `FakeUserExistsRepository`, `FakeStoredRentalTermsRepository` en `FakeCostEstimator`. Gebruik die met parameters, en maak er geen kopie van in een testbestand.
- Een fake met eigen gedrag (eigen state, eigen foutpad of eigen tellers) blijft in het testbestand, met een naam die het bestand voorspelbaar maakt, bijvoorbeeld `FakeOwnedCarRepository`. Let op: twee klassen met dezelfde naam in dezelfde package botsen, ook als één `private` is.
- Implementeer alleen de methodes die de test gebruikt; de rest is `TODO()`, zodat onverwacht gebruik direct faalt.
- Foutpaden simuleer je met een vlag in de fake, bijvoorbeeld `FakePhotoRepository(failOnCreate = true)`.
- `PhotoStorage` is een class: geef hem een unieke tijdelijke map (`Path(SystemTemporaryDirectory, "...-${Uuid.random()}")`) en ruim op in `@AfterTest`.
- `suspend`-functies: test-body in `runBlocking { }`. Eindigt de body op `assertFailsWith`, sluit dan af met `Unit` (JUnit verwacht een `void`-methode).
- Test per servicefunctie: succes, niet gevonden (`ResourceNotFoundException`), niet de eigenaar (`ForbiddenException`), ongeldige invoer, en dat er bij een fout geen bijwerkingen achterblijven.

## Laag 3: route / e2e
- Gebruik altijd `e2eTest { client -> ... }` uit `server/test/E2eSupport.kt`, nooit een kale `testApplication`.
- `e2eTest` start de hele app vanuit `application.yaml`, maar zet `database.url` op een eigen H2-bestand en `photos.directory` op een map, beide in een tijdelijke map die na de test wordt opgeruimd. Geen in-memory H2: daarbij breken de check-constraints (zie `E2eSupport.kt`). Zo blijft je lokale data in `server/resources/data/database/` onaangeraakt. Er is geen aparte test-config of aanpassing in `module.yaml` nodig.
- Elke test start een eigen app; de database is dus altijd gereset en geseed. Tests zijn onafhankelijk, maar trager dan laag 1 en 2.
- De `client` heeft JSON (ContentNegotiation) al ingesteld, dus `response.body<Photo>()` werkt direct.
- Auth: `val token = client.login(userId)` logt in als seed-gebruiker `eigenaar<id>@carshare.nl` (zie `resources/data/seed/users.sql`). Stuur het token mee met `bearerAuth(token)`.
- Een gebruiker kan meerdere auto's hebben. Auto 1 t/m 3 zijn van gebruiker 1 t/m 3; zoek voor andere auto's de eigenaar op in `resources/data/seed/car.sql` (`user_id`). Elke seed-auto heeft één seedfoto. Gebruik een andere gebruiker dan de eigenaar om 403 te testen, en geen token om 401 te testen.
- Multipart (foto-upload):
  ```kotlin
  setBody(MultiPartFormDataContent(formData {
      append("photo", bytes, Headers.build {
          append(HttpHeaders.ContentDisposition, "filename=\"test.jpg\"")
      })
  }))
  ```
- Controleer per route: de statuscode, de JSON-body of headers bij succes, en dat fouten via `StatusPages.kt` de juiste code geven (400, 401, 403, 404, 413, 415).

## UI-tests (app)
Bron: docent Paul, `pjfmast/inventory-kmp-ktc` (`shared/test@jvm/ui/ItemCrudUiTest.kt`) en `pjfmast/HouseHelper-KTC` (`RoomSectionTest.kt`), zie `informatie/voorbeelden.md`. Afwijkend van Paul: geen fake repository en geen ViewModel, maar het stateless `...Content`-composable.
- Draaien op de desktop-JVM: `shared` heeft daarvoor het platform `jvm` en in `shared/module.yaml` `test-dependencies@jvm: $compose.uiTest, $libs.kotlinx.coroutines.swing` (zoals Paul). De app zelf draait niet op desktop; `jvm` is er alleen voor de tests.
- Eén bestand per scherm: `shared/test@jvm/ui/screens/<Naam>ScreenTest.kt`, package `nl.carsharing.app.ui.screens`. Voorbeeld: `CarDetailScreenTest.kt`.
- Test het `...Content(uiState, callbacks)`-composable met voorbeelddata uit `shared/src/sample/` (`SampleCars`, …), via `runComposeUiTest { setContent { ... } }` uit `androidx.compose.ui.test.v2`.
- Teksten niet hard in de test: `getString(Res.string.x)` (`org.jetbrains.compose.resources`, suspend; mag direct in het `runComposeUiTest`-blok). Die gebruikt dezelfde systeemtaal als `stringResource` in het scherm, dus de test werkt in elke JVM-taal. Data uit de sample (namen, kentekens) mag direct.
- Callbacks vang je in een lokale `var` (`var rentClicked = false` → `onRentClick = { rentClicked = true }` → `assertTrue(rentClicked)`). Moet het scherm op een actie reageren (invoer, uitklappen), houd de state dan in de test met `var x by mutableStateOf(...)` (zoals HouseHelper `RoomSectionTest`).
- Per scherm: elke `UiState`-variant toont het juiste (Loading, Error met opnieuw proberen, Success, leeg); knoppen enabled/disabled; klikken en invoer roepen de juiste callback aan met de juiste waarde.
- Home: test niet met `showMap = true` (MapLibre-kaart rendert niet in de JVM-test).
- Valkuilen:
  - `runComposeUiTest` komt uit `androidx.compose.ui.test.v2`, maar `ComposeUiTest` (voor een kleine `setX`-helper) uit `androidx.compose.ui.test`.
  - `SectionHeader` toont tekst in hoofdletters: zoek met `ignoreCase = true`.
  - Dezelfde tekst op een knop en een tab van de bottom-nav (bv. "Zoeken"): combineer met `SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)`.
  - Laadindicator: `SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)`.
  - Invoervelden zonder testTag: `hasSetTextAction()` (+ `hasText(waarde)`), of op volgorde `onAllNodes(hasSetTextAction())[i]`. De placeholder is een aparte Text-node.
  - Scrollende inhoud: `performScrollTo()`; in een `LazyColumn`: `performScrollToNode(...)`.
- Draaien: `.\kotlin.bat test -m shared`; één class: `.\kotlin.bat test -m shared --include-classes=nl.carsharing.app.ui.screens.CarDetailScreenTest`.
- Testnamen in het Engels tussen backticks, bv. `` `overlapping reservation returns 409` ``; arrange / act / assert gescheiden door een witregel. De bloklayout van *Conventies* (fakes, lagen) geldt hier niet.

## Unit tests (app)
- Alleen pure functies met echte logica of grenzen (validatie, mappers, regels in `ui/models`, `ui/util`); geen ViewModel, repository, fake of `@Composable`. `RideTracker` hoort hier ook bij: alleen rekenregels, zonder afhankelijkheden of klok.
- In `shared/test@jvm/`, in dezelfde package en submap als de code, naast de UI-tests; één bestand per functie. Voorbeeld: `ui/models/CarImportFormErrorsTest.kt`.
- Data uit `shared/src/sample/`, varianten met `.copy(...)`. Geef tijden en tijdzone mee, nooit de klok van de laptop.
- De bloklayout van *Conventies* geldt hier niet.

## Conventies
- Testnamen in het Engels tussen backticks; ze beschrijven gedrag in korte zinnen: `` `upload by non-owner throws ForbiddenException` ``.
- Eén testbestand per functionaliteit, ingedeeld in blokken met een kop:
  1. `// ==================== Test data ====================`: constanten en helpers die alleen dit bestand gebruikt (gedeelde auto's staan in `TestData.kt`)
  2. `// ==================== Fakes ====================`: alleen fakes met eigen gedrag; gelijke fakes staan in `TestData.kt`
  3. `// ==================== 1. Validation: ... ====================`: een testclass per laag
  4. `// ==================== 2. Service: ... ====================`, met `// ---------- functie ----------` per servicefunctie
  5. `// ==================== 3. E2E: ... ====================`, met `// ---------- METHOD /pad ----------` per route
- Arrange / act / assert gescheiden door een witregel.
