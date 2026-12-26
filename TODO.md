# TODO

## Ontwikkeldocument app (periode 2)

Bestand: OneDrive `Code & Conquer leerjaar 2\Periode 2\Ontwikkeldocument app.docx`. Geel gemarkeerd = nog uitwerken; blauwgrijze blokken = eisen van school (werkaantekening, weghalen voor het inleveren, uiterlijk zo 17-01-2027).

**Navragen bij de docent (di 15-12-2026):**
- Mag het ontwikkeldocument van P2 een **los document** over de app zijn, zonder het P1-deel? De checklist zegt "deel 2 is een uitbreiding van deel 1 (zelfde ontwikkeldocument, aangevuld)". Wij laten P1 weg.
- Is het goed om te focussen op **toegevoegde waarde** (keuzes en onderbouwing) in plaats van elk checklist-onderdeel apart af te vinken?
- **Testen (H6):** welk framework is goed voor UI-tests in Compose Multiplatform (de checklist noemt Espresso "of een ander framework")? *Beantwoord: `compose.ui.test` op de JVM, voorbeeld van Paul (`pjfmast/inventory-kmp-ktc`, `.claude/testing.md`).* Moet er een testrapport bij, zoals in P1? Is een verwijzing naar de integratietests van de backend genoeg?
- **AI-agent:** is de `GeminiClient` (één LLM-call) voldoende als "AI-agent", of wordt een echte agent (Koog) verwacht?
- **Taal:** mogen foutmeldingen van de API Nederlands zijn, of moet alles in de code Engels zijn (met vertaling in de app)? Testnamen en logberichten zijn nu ook Nederlands.
- **Logging:** is logging zonder request-logging (`CallLogging`) voldoende?
- **Design patterns (H5):** telt een ontwerpprincipe (bv. SOLID) mee als een van de 2 design patterns?

**Bespreken met het team (di 15-12-2026):**
- **H1 Eisen:** de MoSCoW-tabellen (F1 t/m F23) heb ik zelf afgeleid uit de casus, de wireframes en de app; er bestonden nog geen eisentabellen voor de app. Vergelijken met de GitHub-issues, issuenummers als ID gebruiken, prioriteiten vaststellen en per eis de status invullen. User stories en use cases staan er alleen voor reserveren en ritten (uit `.claude/usecases.md`); de rest aanvullen.
- **H2 UX-ontwerp:** bepalen wat we toevoegen: doelgroep en scenario's, user flows, wireframes S01–S13, iteraties op basis van feedback, toegankelijkheid.
- **H3 Architectuur:** afspreken hoe gedetailleerd (zie het voorstel in de chat van 14-12).
- **AI-verantwoording:** per hoofdstuk (H3, H4, H6) of in één hoofdstuk (H9.3)? De eisen vragen AI bij ontwerp, realisatie en tests.
- **H7 Werk- en samenwerkomgeving:** wat laten we zien (GitHub-flow, Actions, Amper, `CLAUDE.md`-afspraken)?
- **H5 Design patterns:** iedereen zoekt zelf 2 patterns (1 herkend in een framework of library, 1 zelf toegepast); alle patterns binnen de groep zijn verschillend, dus vooraf naast elkaar leggen.

**Ontbrekende diagrammen** (al in het document: use case diagram (deels), S00-navigatie, wireframes S01–S13; nog invoegen: de aangevulde `diagrams/usecases/UseCases.puml` en het nieuwe `diagrams/classes/AppArchitecture.puml`):
- **Packagediagram van de app (H3.5, verplicht):** packages van `shared` (`api`, `data`, `db`, `dependencies`, `navigation`, `ui/*`) met afhankelijkheden, plus `contracts`, `androidApp` en `iosApp`.
- **Sequentiediagrammen vanuit de app (H3.6, verplicht):** 2 à 3 flows door de app-lagen, bv. zoeken met GPS, reserveren, rit afronden met sensoren. De 7 in `diagrams/sequence/` tonen de app als één blok en gaan over de backend.
- **Design patterns (H5, verplicht, per student):** per pattern een klassendiagram én een sequentiediagram: 4 × 2 × 2 = 16 diagrammen. Ieder maakt die van zijn eigen patterns.
- **Systeemoverzicht C4-containers (H3.1, optioneel):** app, API, database, `contracts` en externe diensten in één plaatje.
- **Toestandsdiagram `UiState` (H3.2, optioneel):** Loading → Success/Empty/Error → opnieuw proberen.
- Renderen buiten IntelliJ: `java -jar` met `plantuml-mit-*.jar` uit de plugin `plantuml4idea`. Bij een hogere dpi (`-Sdpi=150`) is `-DPLANTUML_LIMIT_SIZE=16384` nodig, anders wordt S00 rechts afgeknipt.

## App

- **App-tests**: Compose UI-tests staan in `shared/test@jvm/ui/screens/` (`.claude/testing.md`) voor S01, S02, S10, S11 en S13. Unit tests zijn er alleen voor pure functies (`shared/test@jvm/ui/models/` en `ui/util/`; besluit 2026-12-23, nog bespreken met het team). Nodig voor H6 en de demo.
- **Sensoren (alleen Android)**: GPS werkt bij zoeken (S01), locatie instellen bij auto bewerken (`onSetLocation()`, `PUT /cars/{id}/location`) en de ritmeting (`RideTracker`); camera bij auto bewerken. Beperking: `RideTracker` meet alleen zolang het ritscherm (S07) open staat, niet op de achtergrond. Nog beschrijven in H4.2 en laten zien in de demo.
- **Kaart en locatie op iOS (op een Mac, na de eerste build)**: in de Info.plist die Amper voor `iosApp` gebruikt (locatie controleren na de eerste build op de Mac) de sleutel `NSLocationWhenInUseUsageDescription` toevoegen (bv. "We gebruiken je locatie om auto's bij jou in de buurt en de afstand te tonen."); in Xcode *Other Linker Flags* `-l"c++" -lz -framework CoreFoundation -framework CoreGraphics -framework CoreText -framework Foundation -framework ImageIO -framework Metal -framework QuartzCore` en deployment target iOS 15.5 (zie `OTHER_LDFLAGS` in `iosApp/module.xcodeproj/project.pbxproj` van de docentdemo `demo-maplibre-compose`, en `voorbeelden.md` → *Kaart en locatie*). Daarna kaart, clusters en de locatievraag (S01a) testen.
- **Camera op iOS (op een Mac)**: `IosPlatformSettings.rememberTakePhoto` is nu een lege launcher (`TODO iOS`). Invullen met `UIImagePickerController` (`sourceType = camera`) en de foto met `jpegData(compressionQuality:)` (bv. 0.8, < 5 MB) aan `onPhoto` geven; toestemming met `AVCaptureDevice.authorizationStatus`/`requestAccess` en bij weigering `onPermissionDenied` aanroepen (zoals Android); `NSCameraUsageDescription` in de Info.plist (zonder crasht de app, bronnen 20, 25 in `.claude/informatie/bronnen.md`). Uitzoeken hoe Amper Info.plist-sleutels zet: waarschijnlijk een eigen `iosApp/src/Info.plist` (zie `voorbeelden.md` → *Kaart en locatie*, punt 2), samen met `NSLocationWhenInUseUsageDescription` hierboven. Daarna foto maken en uploaden testen op een iPhone (de simulator heeft geen camera).
- **Kaart (S01 variant B) testen op een toestel**: tegels laden, clusters, tik op stip/cluster, locatievraag S01a (Doorgaan/Niet nu/weigeren, en na herstart niet opnieuw), systeemvraag wegtikken (buiten het venster), "Alleen deze keer" laten verlopen en daarna [Mijn locatie] (moet opnieuw vragen, geen S01b), twee keer weigeren → S01b → Instellingen → terug met toestemming (stip, opnieuw zoeken), GPS uit, eigen stip, opnieuw zoeken na de eerste GPS-positie. De Vulkan-runtime werkt niet op een 32-bits x86-emulator.
- **Inloggen blijft niet bewaard na een herstart van de app**: het JWT-token staat alleen in het geheugen (`Session`, `shared/src/api/`); na het stoppen van de app moet je opnieuw inloggen. Let op: opslaan van het token is een beveiligingskeuze, eerst voorleggen (zie `.claude/room.md` §1: key-value, geen Room).
- **Thema en taal onbereikbaar als het account niet laadt**: het foutscherm van `AccountScreen` toont alleen opnieuw proberen en uitloggen.
- **Eigenaar kan de verhuur nog niet stoppen of zijn reserveringen zien** (voor nu bewust uitgesteld): er is geen `DELETE /cars/{id}/rental-terms`, dus een auto met voorwaarden blijft te huur, en geen endpoint of scherm met de reserveringen op je eigen auto's.
- **Huren per dagdeel en vooraf zichtbare beschikbaarheid: deels gebouwd, verantwoorden in het ontwikkeldocument** (`requirements.md` → *Voorbeeldcasus – Rent my car*, "dagdeel" en "beschikbaar tijdsblok"). Wel gebouwd: reserveren met een vrije start- en eindtijd, zoeken op periode toont alleen auto's die dan vrij zijn en een overlappende reservering wordt geweigerd (409). Niet gebouwd: vaste dagdelen en een overzicht van de vrije blokken van een auto. Motiveren waarom we hiervoor gekozen hebben.
- **`Location`-header bij 201 Created ontbreekt.** Wat het is: een extra regel in het antwoord met het adres van wat net is aangemaakt, bv. `Location: /cars/9`. Waarom: volgens REST weet de client dan waar het nieuwe object staat, zonder zelf het adres samen te stellen. Waar na te lezen: `.claude/informatie/slides-p1.md` → *Les 2 – OO, interfaces, enum, sealed, extensions, REST*, tabel met HTTP-verbs (POST: "201 + `Location` header"). Het staat alleen in de slides, niet letterlijk in de requirements; het dichtst erbij komt `requirements.md` → *LU 1 – AI-powered backend development (P1)* ("endpoints met duidelijke contracts (request/response, statuscodes, validatie)"). Routes die nu 201 geven zonder de header: `POST /cars/import`, `POST /cars/{id}/photos`, `POST /reservations`, `POST /reservations/{id}/rides`, `POST /users/register` en `POST /problem-reports`. Alleen voor een auto (`/cars/{id}`) en een foto (`/photos/{id}`) bestaat een `GET` op het nieuwe adres; bij de andere vier eerst bepalen waar de header naar wijst.
- **Huurvoorwaarden (S12)**, `RentalTermsViewModel`:
  - De prijs verschijnt altijd met een punt; in het Nederlands moet dat een komma zijn.
  - De app controleert de servergrenzen niet: prijs 0,01 t/m 999.999,99 en locatie maximaal 255 tekens.
  - De invoer staat niet in `SavedStateHandle` en gaat verloren als het OS de app afsluit.
- **Voorbeelddata verplaatsen**: `sampleAccountState` (`AccountScreen.kt`) en `sampleRentalTermsState` (`RentalTermsScreen.kt`) naar `shared/src/sample/` (`components.md`).
- **Documentatie bijwerken**: de endpointtabel in `.claude/api.md` mist `saveRentalTerms`.
- **Buildwaarschuwingen (11, sinds Compose 1.13.0)**, de build slaagt gewoon:
  - Verouderde tekstveld-API (9x): `VisualTransformation` en `BasicTextField(value, ...)` in `CompactTextField.kt` (3), `PasswordField.kt` (2) en `RentalTermsScreen.kt` (4). Overstappen op `TextFieldState` (`OutputTransformation`, `BasicSecureTextField`) raakt de state van alle formulieren: eerst een voorstel.
  - `expect`/`actual` in Beta (2x, `AppDatabase.kt` en de door Room gegenereerde code): bewust, zie `.claude/room.md`; niets aan doen.
- **Testen op een toestel na de update naar Toolchain 0.15.0**: tijdkiezer (`DateTimeField.kt`), tekstvelden en de taalkeuze op het accountscherm (`LocalLocale` in `App.kt`). iOS bouwen op een Mac.
