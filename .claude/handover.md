# Handover: verbeterpunten uit de review van 2026-12-26

Stand van het werk, zodat een nieuwe sessie of subagent zonder voorkennis verder kan. Schooldemo: simpel houden, alleen de genoemde punten.

## Werkwijze
1. Pak de eerste ronde met status `open`. Eén ronde = één subagent. Volg de planning hieronder; nooit meer dan drie subagents tegelijk, en nooit twee rondes die dezelfde schermen of klassen wijzigen.
2. Zet de status op `bezig`, en als de code af is op `klaar (ongebouwd)`, met één regel resultaat in het logboek onderaan. De hoofdagent werkt dit bestand bij, niet de subagent.
3. Staat een ronde op `bezig` zonder draaiende agent, dan is die afgebroken: bekijk `git status` en `git diff`, maak de ronde af en begin niet opnieuw.
4. Geef de subagent alleen: dit bestand, de rondeletter en de regels hieronder. Laat hem alleen de genoemde bestanden en `.claude`-documenten lezen, niet de hele repo.
5. Regelnummers komen uit commit `08322b5` en kunnen verschoven zijn; zoek op naam.

**Regels voor elke subagent:** volg `.claude/CLAUDE.md`. Niet committen, pushen of branchen. `iosApp` en de seed-SQL niet aanpassen (de seed doet David zelf). Bestaande wijzigingen in de werkboom laten staan. `//check`, `//remove` en `//rename` laten staan. Nieuwe teksten in `values/` én `values-en/`. Niet bouwen of testen (maakt de laptop traag); controleer in plaats daarvan de eigen diff: imports, aanroepers, fakes, previews en tests. Haal opgeloste punten uit `TODO.md`. Rapporteer kort: gewijzigde bestanden, keuzes, wat onzeker is.

**Git:** alles staat op branch `fix/review-findings` (upstream `origin`). Alleen de hoofdagent commit, lokaal na elke ronde. Pushen pas na een geslaagde eindcontrole. Geen Claude co-author; `build.lock` niet meecommitten.

**Modelkeuze:** `haiku` voor mechanisch werk met een vaste uitkomst, `sonnet` voor gewone fixes. Het zwaardere model van de hoofdsessie alleen als `sonnet` vastloopt.

## Rondes

| Ronde | Punten | Model | Status |
|---|---|---|---|
| A | 1, 2, 4, 6, 8, 9, 10 en 5 (TODO) | hoofdmodel | klaar |
| B | 14, 15, 16, 22 (TODO), 29 (TODO) | sonnet | klaar |
| C | 30, 31, 32, 35, 40.1 | sonnet | klaar (ongebouwd) |
| D | 38, 40.5 | sonnet | klaar (ongebouwd) |
| E | 11, 12, 13, 24, 25 | sonnet | klaar (ongebouwd) |
| F | 27, 28 | sonnet | klaar (ongebouwd) |
| G1 | 23, 26, 37 en 40.2 (rit starten, kostenschatting) | sonnet | klaar (ongebouwd) |
| G2 | 36 en 40.2 (probleemmelding, e-mailhint); ook: app houdt upload bij 30 foto's zelf tegen | sonnet | klaar (ongebouwd) |
| H | 34 | haiku | klaar (ongebouwd) |
| I | 33 | haiku | klaar (ongebouwd) |
| J1 | 19: identifiers, logs, commentaar | haiku | klaar (ongebouwd) |
| J2 | 19: servertestnamen | haiku | klaar (ongebouwd) |
| J3 | 19: app-testnamen | haiku | klaar (ongebouwd) |
| J4 | 19: diagrammen | haiku | klaar |

**Planning** (een stap start pas als de vorige klaar is):
1. A + B
2. C (`server`) + E (`shared`)
3. D (raakt beide modules)
4. I (`server`) + F (`shared`) + J4 (`diagrams`)
5. J2 (`server`) + G (`shared`)
6. H (`shared`)
7. J1, daarna J3

8. Eindcontrole

**Eindcontrole** (na alle rondes; besluit David 2026-12-26):
1. Volledige build (`.\kotlin.bat build`) en alle tests (`.\kotlin.bat test`), fouten herstellen tot alles groen is.
2. Twee reviewers met frisse blik, alleen lezen, tegelijk:
   - **Wijzigingen:** `git diff 08322b5..HEAD` regel voor regel, met de omliggende code en alle aanroepers. Nieuwe bugs, vergeten plekken, app en server gelijk, teksten in NL en EN, en per punt of het echt is opgelost.
   - **Hele app:** alle gebruikersreizen (huurder en eigenaar) en alle productiecode opnieuw, los van de lijst met bekende punten. Vooral de samenhang tussen de fixes: verlopen sessie, terug blokkeren, verversen, foto's, rit.
3. De hoofdagent controleert elke bevinding in de code. Nieuwe bugs door deze wijzigingen worden hersteld; andere bevindingen gaan eerst naar David.
4. `TODO.md` en de `.claude`-documenten kloppen.
5. Na herstel nog één keer build en tests, dan pushen.

## Punten per ronde

### A: vastlopende gebruiker
- **1** Rit afronden zonder nauwkeurige GPS. **2** Verlopen sessie: melding en terug naar hetzelfde scherm; het token blijft 60 minuten geldig. **4** Status "Locatie ontbreekt". **6** Geen Huren-knop bij je eigen auto. **8** Totaalprijs vóór bevestigen. **9** Annuleren bevestigen. **10** Melding bij meer dan 30 dagen. **5** Alleen in `TODO.md`.

### B: documentatie (geen code, geen build)
- **14** `diagrams/usecases/UseCases.puml`: actoren Bezoeker en Eigenaar en de ontbrekende use cases toevoegen. De lijst staat in `TODO.md`, *Ontbrekende diagrammen*.
- **15** Nieuw klassendiagram van de app: reserveren van Screen tot `ApiClient`, plus `Session`, Koin-modules en `PlatformSettings`.
- **16** `README.md`: gebruiksuitleg en testaccounts. Schrijf de hele README in het Engels (telt mee voor 19).
- **22** In `TODO.md`: huren per dagdeel en vooraf zichtbare beschikbaarheid zijn deels gebouwd; verantwoorden in het ontwikkeldocument.
- **29** In `TODO.md`: `Location`-header bij 201, met uitleg en de vindplaats om na te lezen.

### C: server klein
- **30** `decisions.md`: waarom foto's begrensd worden ingelezen en via `PhotoService` worden geserveerd, in plaats van `staticFiles`/`copyAndClose` uit les 6 (limiet 5 MB, JPEG-controle, servicelaag).
- **31** `server/src/StatusPages.kt:52`: `sqlState` kan null zijn; dan hoort de gewone 500 "Databasefout" te volgen.
- **32** `server/resources/logback.xml:4`: `YYYY` → `yyyy`.
- **35** `CarRepository.requireCar(carId)` in `services/CarLookup.kt`, te gebruiken in `CarLookup`, `CarService`, `LocationService`, `PhotoService`, `RentalTermsService` en `ReservationService`. `ReservationRepository.getOwnedReservation(id, userId)` voor `ReservationService` en `RideService`. Statuscodes en volgorde van de controles blijven gelijk.
- **40.1** `ReservationService.cancelReservation` en `ExposedReservationRepository.updateStatus`: controle en annulering in één transactie, volgens het patroon in `decisions.md` (*Overlap- en ritcontrole in de repository*). Test erbij in de stijl van `ConcurrencyTest.kt`.

### D: foto's
- **38** `DELETE /photos/{id}` met eigendomscontrole; verwijdert rij en bestand. Knop met bevestiging in Auto bewerken. Ook `documentation.yaml`, servertests en de use case in `diagrams/usecases/UseCases.puml`.
- **40.5** Maximaal 30 foto's per auto, op de server gecontroleerd vóórdat de upload wordt ingelezen, samen met de eigendomscontrole (`routes/PhotoRouting.kt:23-40`). Duidelijke melding in de app.

### E: zoeken en inloggen
- **11** `HomeViewModel.onRestoreLastSearch`: filters invullen én zoeken.
- **12** `HomeViewModel.init`: na een herstart zonder filters beginnen; de vorige zoekopdracht alleen via de knop. Herstel via `SavedStateHandle` blijft werken. Een verlopen periode niet terugzetten.
- **13** Terugpijl op Inloggen. Kijk eerst wat ronde A in `App.kt` en `LoginScreen.kt` al deed.
- **24** `HomeViewModel`: ook verversen bij `reservationChanges` en `rideChanges`, zoals nu bij `carChanges`.
- **25** Zonder GPS-positie "Afstanden vanaf Breda" boven de lijst tonen.

### F: formulieren
- **27** `RentalTermsViewModel`/`RentalTermsScreen` gelijkmaken aan `EditCar`: `SavedStateHandle`, decimaalteken van de taal, `toDecimalOrNull()`, servergrenzen (prijs 0,01 t/m 999.999,99; locatie 255 tekens), `FieldErrorText` in plaats van de eigen `ErrorText`.
- **28** `AccountViewModel`: nieuw e-mailadres en probleemmelding bewaren in `SavedStateHandle`. Nooit wachtwoorden.

### G: rit, kosten en opslaan
- **23** `CarCostScreen`: regel "Brandstofkosten per km" (brandstofkosten gedeeld door de afstand).
- **26** `ActiveRideScreen`: "Houd dit scherm open tijdens de rit".
- **36** Terug (pijl en systeem) blokkeren zolang opslaan bezig is, in elk geval bij Reservering, Auto toevoegen, Auto bewerken en Huurvoorwaarden. Kies één gedeelde, kleine oplossing.
- **37** `CarCostViewModel.refresh`: brandstofkosten pas opvragen als de TCO klaar of mislukt is, zodat Gemini niet dubbel wordt aangeroepen.
- **40.2** Meldingen met de echte reden: rit starten terwijl de vorige huurder nog rijdt (`RideService`), te lange probleemmelding (200/2000 tekens), de e-mailhint die onterecht zegt dat je opnieuw inlogt, en wegenbelasting zelf invullen als de schatting mislukt.

### H: hergebruik in de app
- **34** `MutedText` voor `bodyMedium` met `onSurfaceVariant` (27x); `PermissionOffDialog` in `AppDialog.kt` (`HomeScreen`, `EditCarScreen`, eventueel `ActiveRideScreen`); `CarTitle` naast `PhotoListRow`; `jsonBody` (`reified`) in `ApiClient.kt`; `FieldErrorText` in `AccountScreen` en `RegisterScreen`. Uiterlijk en gedrag blijven gelijk.

### I: hergebruik in servertests
- **33** `server/test/TestData.kt` met `testCar()`, `iceCar()` en de gelijke fakes. Fakes met eigen gedrag blijven lokaal. Regel in `testing.md` aanpassen.

### J: Engels
Foutmeldingen naar de client blijven Nederlands: dat is een regel in `CLAUDE.md` en staat als docentvraag in `TODO.md`. `.claude/` blijft ook Nederlands.
- **J1** Identifiers (`voertuig`, `brandstoffen`, `hoofdbrandstof`, `voertuigsoort`), Nederlandse logregels en commentaar in `server`, `shared`, `androidApp`. JSON-veldnamen van RDW blijven zoals de API ze levert.
- **J2** Testnamen in `server/test`, in porties van ongeveer 5 bestanden.
- **J3** Testnamen in `shared/test@jvm`.
- **J4** Teksten in `diagrams/`.

### K: bevindingen uit de eindcontrole (klaar, gebouwd en getest)
- **Door onze fixes, allemaal herstellen:** 41 klokmarge in `RideTracker`; 42 opslaan tijdens foto-upload; 43 melding als locatie op het toestel uit staat; 44 oude fout na opnieuw inloggen; 45 foto kwijt bij verlopen sessie; 46 404 bij foto verwijderen telt als gelukt; 47 Breda-tekst blijft staan; 48 documentatie bijwerken.
- **Kleine bestaande bugs, herstellen:** 49 scherm aanhouden tijdens een rit (alleen met een common functie); 50 rit-id hergebruikt na serverherstart; 51 verlopen reservering niet bovenaan (alleen de volgorde); 53 startknop sneller tonen; 54 lijst verversen na een verloren antwoord; 55 snelheid naar 0 zonder metingen; 56 verwijderdialoog niet sluitbaar tijdens verwijderen; 57 schatting overschrijft geen eigen invoer.
- **Wijkt af van het ontwerp, akkoord van David:** 51 status "Verlopen"; 52 label gemiddelde snelheid in de historie; 58 melding bij mislukte foto (`iosApp` niet wijzigen).
- **Uit `TODO.md`:** thema en taal in de foutstaat van Account; voorbeelddata naar `sample/`; aparte agent (alleen `diagrams/` en `api.md`): packagediagram, sequentiediagrammen en overzichten van de app, endpointtabel.
- **Laten zitten:** 59.

## Geschrapt
3 (seed: doet David zelf), 7, 17, 18, 20, 21, 39, 40.3, 40.4.

## Logboek
- 2026-12-26: ronde A en B gestart.
- 2026-12-26: ronde B klaar; beide diagrammen gerenderd en bekeken. `UseCases.puml` is nog Nederlands (J4).
- 2026-12-26: ronde A klaar; build geslaagd, 448 server- en 186 shared-tests groen. Nog op een toestel testen: locatie weigeren en "geschatte locatie" tijdens een rit, en een verlopen sessie (zet `expiration-minutes` tijdelijk lokaal op 1) met dezelfde en een andere gebruiker.
- 2026-12-26: ronde C en E gestart.
- 2026-12-26: ronde F gestart. Vanaf nu geen builds per ronde, alleen de eindcontrole.
- 2026-12-26: ronde C klaar, ongebouwd. Ronde D gestart.
- 2026-12-26: ronde E klaar, ongebouwd. Ronde G gesplitst; G1 gestart.
- 2026-12-26: ronde F klaar, ongebouwd. Beperking bij 27 en 28: na een procesherstart is het token weg en leegt `App.kt` de ingelogde schermen, dus de bewaarde invoer komt pas terug als het token ook bewaard wordt (staat in `TODO.md`). J4 gestart (haiku).
- 2026-12-26: ronde G1 klaar, ongebouwd. J1 gestart (haiku). `edit.py` in de root is een hulpscript van ronde D: niet committen, na D verwijderen.
- 2026-12-26: ronde D klaar, ongebouwd (app-deel zit in commit `66c0e8c`). G2 gestart. Op een toestel controleren: omslagfoto ververst na verwijderen.
- 2026-12-26: J1 klaar, ongebouwd. Ronde I gestart (haiku).
- 2026-12-26: J4 klaar; alle 21 diagrammen buiten `wireframes` zijn op syntaxis gecontroleerd.
- 2026-12-26: ronde I klaar, ongebouwd (ca. 370 regels eruit). J2 gestart.
- 2026-12-26: G2 klaar, ongebouwd. Bij de eindbuild opletten: `androidx.navigationevent` in `ScreenScaffold` en `ReservationScreenTest`, Coil `memoryCache` in `PhotoListRow`. Ronde H gestart.
- 2026-12-26: J2 klaar, ongebouwd (460 namen). J3 gestart.
- 2026-12-26: J3 klaar, ongebouwd (215 namen). Alleen H loopt nog, daarna de eindcontrole.
- 2026-12-26: ronde H klaar, ongebouwd. Alle rondes af; eindcontrole gestart (build met tests plus twee reviews).
- 2026-12-26: ronde K klaar, met ook ingelogd blijven na een herstart. Build geslaagd, tests groen: server 461, shared 226. Punt 31 bleek vals alarm (`sqlState` is nooit null) en is teruggezet. Nog te doen: app-diagrammen en `api.md` gelijkmaken, pushen, testen op een toestel.
- 2026-12-26: app-diagrammen en `api.md` gelijk aan de code; branch gepusht. Open: testen op een toestel en controleren of de diagrammen in het ontwikkeldocument staan (`TODO.md`).
