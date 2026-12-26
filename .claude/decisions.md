# Ontwerpkeuzes

Bewuste keuzes. Alleen wijzigen op basis van instructies.

## Bi-fuel: eerste niet-elektrische RDW-rij
**Keuze:** Bij meerdere brandstofrijen nemen we de eerste niet-elektrische rij, niet de rij met het laagste volgnummer. Een benzine/LPG-auto kan dus als LPG worden opgeslagen.
**Waarom:** Bi-fuel komt weinig voor; niet de moeite waard om af te vangen.

## Uitzondering op "geen java.*": resources lezen
**Keuze:** `DatabaseSeeder.kt` leest seedfiles met `javaClass.getResource(...)`.
**Waarom:** De Kotlin stdlib heeft geen alternatief om classpath-resources te lezen.

## Uitzondering op "geen java.*": camerafoto in androidApp
**Keuze:** Alleen `androidApp` (`AndroidPlatformSettings.kt`) gebruikt `java.io.File` en `java.io.ByteArrayOutputStream` voor de camerafoto.
**Waarom:** `FileProvider.getUriForFile(Context, String, File)`, `Context.getCacheDir(): File` en `Bitmap.compress(..., OutputStream)` werken met `java.io`-types. Alternatieven (MediaStore-uri, `TakePicturePreview`, kotlinx-io-wrappers, ContentResolver-streams) gebruiken die types alsnog impliciet, zetten foto's in de galerij van de gebruiker en vragen `WRITE_EXTERNAL_STORAGE` op API 26–28, of leveren alleen een thumbnail. Bronnen: `.claude/informatie/bronnen.md`, sectie "Uitzondering `java.*` in androidApp".

## Overlap- en ritcontrole in de repository
**Keuze:** De overlapcontrole bij reserveren (`createReservationIfAvailable`) en de check "er loopt al een rit" (`startRideIfNoneInProgress`) staan in de repository, samen met de insert in één `suspendTransaction` met `forUpdate()`. Zo zijn check en insert atomair. `startRideIfNoneInProgress` vergrendelt eerst de auto en dan de reservering (dezelfde volgorde als bij reserveren), controleert of de reservering nog CONFIRMED is en of er met de auto nog een rit loopt op een willekeurige reservering, bijvoorbeeld van een vorige huurder die uitloopt. `finishRide` rondt in één transactie de rit af, slaat de locatie op en zet de reservering op COMPLETED. Ook annuleren (`cancelReservationIfNotStarted`) vergrendelt de reservering en controleert (nog actief en niet begonnen) en annuleert in één transactie.
**Waarom:** Niet terug verplaatsen naar de service, want dan komt de race condition terug. `ConcurrencyTest` bewaakt dit.

## Auto verwijderen alleen als hij niet in gebruik is
**Keuze:** `deleteCar` in de repository vergrendelt eerst de car-rij en de reserveringen van die auto met `forUpdate()` en controleert in dezelfde transactie of er een PENDING/CONFIRMED reservering is die nog niet voorbij is, of een rit IN_PROGRESS. Zo ja, dan geeft hij `false` en wist hij niets; de service maakt daar een 409 van. Afgeronde, geannuleerde en verlopen reserveringen en ritten worden wel mee verwijderd.
**Waarom:** Dezelfde locks als reserveren (car-rij) en rit starten (reserveringsrij), dus er kan tussen controle en verwijderen geen reservering of rit bijkomen. Anders zou de eigenaar data van huurders wissen.
**Bonuspunten:** Het saldo staat in `users.bonus_points` en gaat omhoog in de transactie die de rit afrondt (`finishRide`); het wordt niet live opgeteld uit de ritten. Zo blijft het saldo van de huurder staan als de auto met zijn afgeronde ritten wordt verwijderd. De seeddata in `users.sql` moet daarom gelijk blijven aan de som van de afgeronde ritten in `ride.sql`.

## Account verwijderen: alles of niets, in één transactie
**Keuze:** `DELETE /users/me` (met wachtwoord) verwijdert in één transactie in `ExposedUserRepository.deleteUser` de gebruiker, zijn auto's met alles wat ernaar verwijst (dezelfde `deleteCarRows` als `deleteCar`), zijn eigen reserveringen en ritten op andere auto's en zijn probleemmeldingen. Zijn posities op andere auto's blijven staan met `user_id = NULL`. Eerst worden de users-rij, zijn auto's en alle betrokken reserveringen vergrendeld (`forUpdate()`, volgorde als bij `deleteCar`); is er als huurder of op een eigen auto een PENDING/CONFIRMED reservering die nog niet voorbij is, of een rit IN_PROGRESS, dan wist hij niets en wordt het 409. De fotobestanden worden ná de transactie van schijf gehaald (`UserService`), zoals bij auto verwijderen.
**Waarom:** Geen cascade in het schema (de FK's zijn gewone `references`) en geen "soft delete": de bestaande aanpak van `deleteCar` hergebruiken is het simpelst en consistent. Eén transactie voorkomt een half verwijderd account als er onderweg een reservering bijkomt. Posities horen bij de auto (laatste plek voor de eigenaar), daarom niet wissen. Bonuspunten verdwijnen met de gebruiker.
**Onjuist wachtwoord = 403, niet 401:** bij wachtwoord wijzigen, e-mail wijzigen en account verwijderen. De app wist bij een 401 op een request met het huidige token de sessie (`api.md`); een tikfout in het wachtwoord mag de gebruiker niet uitloggen.

## Auto's en posities openbaar, routelink alleen na inloggen
**Keuze:** `GET /cars`, `GET /cars/{id}` en `GET /cars/map` (alle auto's met positie en prijs) werken zonder inloggen. `GET /cars/{carId}/maps` (Google Maps-routelink naar de auto) vereist inloggen, maar controleert niet op eigenaar of reservering.
**Waarom:** Teambesluit: een bezoeker moet zonder account kunnen zien welke auto's er zijn en waar ze staan. De routelink is pas nodig als je gaat huren, dus daarvoor log je in. Een eigenaar- of reserveringscheck op de routelink beschermt niets, want de positie is via `GET /cars/map` toch al openbaar.

## API-contract in een aparte `contracts`-module
**Keuze:** Vijf modules: `contracts` (KMP-lib, alleen `@Serializable` contractklassen), `server`, `shared` (KMP-lib met de Compose-UI, Android + iOS, zoals in de demo's van de docent), `androidApp` en `iosApp` (alleen de startpunten). Tot 2026-11-19 heette de contractmodule `shared` en de UI-module `composeApp`; de packages zijn op 2026-11-19 samen met de module hernoemd van `shared.*` naar `contracts.*`. Het contract staat in `contracts.models`, `contracts.requests` en `contracts.responses`; `models.User` (met `passwordHash`), `User.toResponse()` en `ACTIVE_RESERVATION_STATUSES` blijven op de server.
**Waarom:** Server en app delen één contract, dus een contractbreuk zie je bij het bouwen en niet pas in de app. De UI staat in een KMP-lib zodat er later een platform bij kan zonder de UI te verhuizen, en `contracts` blijft vrij van Compose, zodat de server geen Compose-libraries meekrijgt. Het `contracts.`-voorvoegsel laat aan de import zien waar een klasse vandaan komt. Server-only gegevens zoals de wachtwoordhash mogen nooit in de app belanden.

## Testroute `POST /cars/{id}/cost-data` blijft voorlopig staan
**Keuze:** De testroute `POST /cars/{id}/cost-data` in `CarRouting.kt` (gemarkeerd met `//remove`) en de beschrijving in `openapi/documentation.yaml` blijven staan. De `//remove`-notitie blijft ook staan. Besloten op 2026-12-22.
**Waarom:** Geaccepteerde uitzondering: de route start een betaalde Gemini-aanroep zonder rate limit, maar is nodig zolang de totale kostenberekening er nog niet is.

## Geen camerafoto op iOS
**Keuze:** Een autofoto maken kan alleen op Android. In `iosApp` (`IosPlatformSettings.kt`) doet `rememberTakePhoto` niets (`{ }`). Foto's bekijken werkt op iOS wel. Besloten op 2026-12-22.
**Waarom:** Geaccepteerde uitzondering: `iosApp` bouwt alleen op macOS en de camera is alleen op Android uitgewerkt.

## Foto's begrensd inlezen en via `PhotoService` serveren
Per auto mogen er maximaal 30 foto's zijn: `PhotoService` controleert eigendom en aantal vóór het inlezen van de upload, en `createPhotoIfBelowLimit` telt opnieuw onder een lock op de car-rij, zodat gelijktijdige uploads er niet boven komen (409).

**Keuze:** De upload wordt met `readBuffer(MAX_PHOTO_BYTES + 1)` in het geheugen gelezen (`PhotoRouting.kt`) en pas na controle opgeslagen. Foto's worden via `PhotoService` uit `PhotoStorage` gelezen en met `respondBytes` teruggegeven. We gebruiken dus niet `copyAndClose` en `staticFiles` uit les 6.
**Waarom:** `copyAndClose` schrijft een upload van elke grootte en elk type direct naar schijf. Wij willen maximaal 5 MB en alleen JPEG, en die controle hoort vóór het opslaan in de servicelaag, samen met de eigendomscontrole. Door ook via de service te serveren kennen de routes alleen services, zijn foto's op id (niet op bestandsnaam) op te vragen en geeft een onbekende foto de gewone 404 als `ErrorResponse`. Eén byte boven de limiet inlezen is genoeg om te zien dat het bestand te groot is (413).

## Token bewaren op het toestel
**Keuze:** `Session` bewaart het JWT met multiplatform-settings onversleuteld in de privé-opslag van de app, zodat je na een herstart ingelogd blijft. Het token blijft 60 minuten geldig, zonder refresh-token; een verlopen token geeft de gewone 401-stroom. Android-back-up en toesteloverdracht van deze opslag staan uit (`allowBackup="false"`, `data_extraction_rules.xml`).
**Waarom:** Bewust eenvoudig voor een schooldemo: andere apps kunnen niet bij de privé-opslag en het token is hooguit een uur bruikbaar. Wachtwoord en e-mailadres worden nooit bewaard.
