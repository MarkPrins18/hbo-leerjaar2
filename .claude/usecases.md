# Use cases en user stories: reserveren en ritten (S03, S06, S07, S09)

Bron voor het ontwikkeldocument en het filmpje van de school ("use cases zijn de rode draad", zie `informatie/requirements.md`). Beschrijft het werkelijke gedrag van de app (`shared/src/ui/viewmodels/`, `shared/src/api/`) en de server (`server/src/routes|services`). Het diagram staat in `diagrams/usecases/UseCases.puml`.

**Afbakening:** dit document behandelt alleen de schermen S03 (incl. S03a), S06, S07 (incl. S07a en S07b) en S09 (incl. S09a). De use cases en user stories voor de rest van de app (Verhuurder, zoeken, account, enz.) worden aangevuld door de teamgenoten die die schermen bouwen.

**Naamgeving:** use cases heten alleen hun naam (in de tekst in vet, bv. **Rit afronden**); user stories heten `US-<naam>`. Geen nummers, zodat ze niet botsen met de nummering van teamgenoten.

## Opbouw van dit document

1. Leeswijzer
2. Overzicht
3. User stories
4. Korte beschrijvingen per use case (bedoeld voor het ontwikkeldocument)
5. Bijlage: request-flow en details per use case
6. Demo voor het filmpje
7. Hiaten en aandachtspunten, open vragen

## Leeswijzer

**Gemeenschappelijke voorwaarde:** de gebruiker is ingelogd. Voor alle use cases hieronder is inloggen een voorwaarde.

**Welke calls een token vereisen:** de reserverings- en ritcalls (`/reservations`, `/rides`) staan achter `requireAuthentication`; zonder geldig Bearer-token antwoordt de server 401. De twee auto-calls die het reserveerscherm gebruikt, `GET /cars/{id}` en `GET /cars/{id}/rental-terms`, zijn openbaar (zie `CarRouting.kt` en `RentalTermsRouting.kt`; alleen het schrijven van huurvoorwaarden staat achter `requireAuthentication`).

**Standaardmeldingen** (`LoadState.kt`, `strings.xml`), in de beschrijvingen kort "standaardmeldingen":

| Situatie | Melding (NL) |
|---|---|
| 401 | "Je sessie is verlopen, log opnieuw in" |
| 404 bij laden | "Niet gevonden" |
| Netwerkfout (`IOException`) | "Geen verbinding, controleer je internet" |
| Andere status of fout | "Er ging iets mis op de server, probeer het later opnieuw" |

Bij laden toont het scherm Loading en bij een fout Error met "Opnieuw proberen". Foutcodes van de server zijn exceptions uit `services/Exception.kt`, afgehandeld in `StatusPages.kt`.

**Sequentiediagrammen** staan in `diagrams/sequence/`. Annuleren heeft geen eigen sequentiediagram.

## Overzicht

| Use case | Scherm | Actor | In use case diagram | User story | Sequentiediagram |
|---|---|---|---|---|---|
| **Auto reserveren** | S03 | Huurder | Ja | US-Auto reserveren | `ReserveCar.puml` |
| **Bevestiging bekijken** | S03a | Huurder | Nee, onderdeel van **Auto reserveren** | (zit in US-Auto reserveren) | `ReserveCar.puml` |
| **Reserveringen bekijken** | S06 | Huurder | Ja | US-Reserveringen bekijken | `MyOverview.puml` |
| **Reservering annuleren** | S06 | Huurder | Ja | US-Reservering annuleren | geen |
| **Rit starten** | S06 → S07 | Huurder | Ja | US-Rit starten | `StartRide.puml` |
| **Lopende rit bekijken** | S07 (ingang via banner in S06) | Huurder | Ja | US-Lopende rit bekijken | `MyOverview.puml` |
| **Rit afronden** | S07, S07a, S07b | Huurder | Ja | US-Rit afronden | `FinishRide.puml` |
| **Rittenhistorie bekijken** | S09 | Huurder | Ja | US-Rittenhistorie bekijken | `MyOverview.puml` |
| **Ritdetails bekijken** | S09a | Huurder | Nee, onderdeel van **Rittenhistorie bekijken** | (zit in US-Rittenhistorie bekijken) | geen |
| **Route openen** | S06, S07 | Huurder | Ja, «extend» van **Reserveringen bekijken** en **Lopende rit bekijken** | geen | `OpenRoute.puml` |

## User stories

Afgeleid uit de use cases, één per use case. De stories voor de rest van de app worden door de teamgenoten aangevuld.

- **US-Auto reserveren** (**Auto reserveren**): Als huurder wil ik een auto reserveren voor een periode, zodat ik hem op dat moment kan gebruiken.
- **US-Reserveringen bekijken** (**Reserveringen bekijken**): Als huurder wil ik mijn reserveringen bekijken, zodat ik weet wat ik gepland heb.
- **US-Reservering annuleren** (**Reservering annuleren**): Als huurder wil ik een reservering annuleren, zodat het tijdsblok weer vrij komt als mijn plannen veranderen.
- **US-Rit starten** (**Rit starten**): Als huurder wil ik een rit starten binnen mijn gereserveerde periode, zodat ik kan gaan rijden.
- **US-Lopende rit bekijken** (**Lopende rit bekijken**): Als huurder wil ik mijn lopende rit bekijken, zodat ik zie hoe lang en ver ik gereden heb.
- **US-Rit afronden** (**Rit afronden**): Als huurder wil ik mijn rit afronden en zien hoeveel bonuspunten ik kreeg, zodat rustig rijden beloond wordt.
- **US-Rittenhistorie bekijken** (**Rittenhistorie bekijken**): Als huurder wil ik mijn afgeronde ritten bekijken, zodat ik mijn ritten en bonuspunten kan terugvinden.

---

# Korte beschrijvingen

Voor het ontwikkeldocument. Details (API-calls, alle foutscenario's, businessregels, tests) staan in de bijlage.

## Auto reserveren

- **Scherm:** S03 `ReservationScreen`.
- **Actor:** Huurder.
- **Doel:** een auto reserveren voor een periode en de totaalprijs zien.
- **Voorwaarde:** ingelogd; de auto bestaat, is niet van de huurder en heeft huurvoorwaarden.
- **Hoofdstappen:**
  1. De app toont auto, kenteken en prijs per dag.
  2. De gebruiker kiest starttijd en eindtijd; de app toont de totaalprijs.
  3. De gebruiker bevestigt de reservering.
  4. De server valideert, controleert overlap en berekent de prijs.
  5. De app toont de bevestiging (**Bevestiging bekijken**).
- **Foutscenario:** overlap met een andere reservering (409): "Deze auto is in deze periode al gereserveerd." De gebruiker kiest een ander tijdsblok.
- **Nacondities:** er is een reservering CONFIRMED met totaalprijs; het tijdsblok is bezet.

## Bevestiging bekijken

- **Scherm:** S03a (dialoog in S03).
- **Actor:** Huurder.
- **Doel:** de gemaakte reservering controleren.
- **Voorwaarde:** **Auto reserveren** is geslaagd.
- **Hoofdstappen:**
  1. De dialoog toont auto, van, tot, status en totaalprijs.
  2. "Naar mijn ritten" gaat naar S06; "Sluiten" gaat terug naar S02.
- **Foutscenario:** geen.
- **Nacondities:** de reservering is zichtbaar in S06.

## Reserveringen bekijken

- **Scherm:** S06 `MyReservationsScreen`.
- **Actor:** Huurder.
- **Doel:** zien welke reserveringen ik heb, met status, periode en prijs.
- **Voorwaarde:** ingelogd.
- **Hoofdstappen:**
  1. De app laadt de reserveringen en een eventuele lopende rit.
  2. De app laadt per auto de naam.
  3. De app toont een kaart per reservering (auto, status, periode, prijs), gesorteerd voor weergave.
  4. Is er een lopende rit, dan staat bovenaan een banner met "Bekijken" (**Lopende rit bekijken**).
- **Foutscenario:** het laden mislukt: Error met "Opnieuw proberen". Geen reserveringen en geen rit: "Nog geen reserveringen".
- **Nacondities:** geen wijziging.

## Reservering annuleren

- **Scherm:** S06.
- **Actor:** Huurder.
- **Doel:** een reservering laten vervallen zodat het tijdsblok weer vrij komt.
- **Voorwaarde:** eigen reservering, open (PENDING of CONFIRMED) en de starttijd ligt in de toekomst.
- **Hoofdstappen:**
  1. De gebruiker tikt "Annuleren" op de reservering.
  2. De app vraagt om bevestiging.
  3. De gebruiker bevestigt; de app stuurt het verzoek.
  4. De kaart toont de status "Geannuleerd".
- **Foutscenario:** annuleren kan niet meer (starttijd verstreken of al geannuleerd, 409): "Annuleren is niet meer mogelijk voor deze reservering." De lijst ververst stil, zodat de reservering haar actuele status toont.
- **Nacondities:** reservering CANCELLED; tijdsblok vrij.

## Rit starten

- **Scherm:** S06, daarna S07.
- **Actor:** Huurder.
- **Doel:** de rit beginnen binnen de gereserveerde periode.
- **Voorwaarde:** eigen reservering CONFIRMED en het huidige moment ligt binnen de periode.
- **Hoofdstappen:**
  1. "Start rit" verschijnt zodra de periode begint.
  2. De gebruiker tikt "Start rit".
  3. De server maakt de rit aan (IN_PROGRESS).
  4. De app opent S07.
- **Foutscenario:** niet startbaar (buiten de periode, niet bevestigd, al een eigen lopende rit of de vorige huurder rijdt nog, 409): "Je kunt deze rit nu niet starten. Misschien rijdt de vorige huurder nog, heb je zelf al een lopende rit of is de reservering nu niet actief."
- **Nacondities:** er is een lopende rit.

## Lopende rit bekijken

- **Scherm:** S07 `ActiveRideScreen`; bereikbaar via S06 ("Start rit" of "Bekijken").
- **Actor:** Huurder.
- **Doel:** zien hoe lang en ver ik gereden heb.
- **Voorwaarde:** er loopt een rit.
- **Hoofdstappen:**
  1. De app laadt de lopende rit, de reservering en de auto.
  2. Het scherm toont snelheid, rijtijd, totale tijd, afstand en gem. snelheid.
  3. Het scherm toont de auto, de starttijd en het einde van de reservering.
- **Foutscenario:** er is geen lopende rit (204): "Je hebt geen lopende rit".
- **Nacondities:** geen wijziging.

## Rit afronden

- **Scherm:** S07, S07a (bevestigen), S07b (resultaat).
- **Actor:** Huurder.
- **Doel:** de rit afsluiten en de bonuspunten zien.
- **Voorwaarde:** er loopt een rit.
- **Hoofdstappen:**
  1. De gebruiker tikt "Rit afronden"; S07a toont afstand, acceleratie, vertraging en parkeerplek.
  2. De gebruiker bevestigt.
  3. De server berekent de bonuspunten en sluit de rit en de reservering af.
  4. S07b toont auto, einde, status, afstand en bonuspunten.
  5. "Sluiten" gaat naar S06.
- **Foutscenario:** de rit is al afgerond (409): "Deze rit is al afgerond." Bij andere fouten: "Rit afronden is mislukt, probeer het opnieuw." en opnieuw bevestigen kan.
- **Nacondities:** rit en reservering COMPLETED; de rit heeft bonuspunten.

## Rittenhistorie bekijken

- **Scherm:** S09 `RideHistoryScreen` (via Account → Rittenhistorie).
- **Actor:** Huurder.
- **Doel:** afgeronde ritten en bonuspunten terugvinden.
- **Voorwaarde:** ingelogd.
- **Hoofdstappen:**
  1. De app laadt de ritten en reserveringen.
  2. De app laadt per auto naam en kenteken.
  3. Het scherm toont aantal ritten, totale afstand en een kaart per afgeronde rit (nieuwste boven).
- **Foutscenario:** geen afgeronde ritten: "Je hebt nog geen ritten gereden". Een laadfout: Error met "Opnieuw proberen".
- **Nacondities:** geen wijziging.

## Ritdetails bekijken

- **Scherm:** S09a (dialoog in S09).
- **Actor:** Huurder.
- **Doel:** de gegevens van één rit zien.
- **Voorwaarde:** **Rittenhistorie bekijken** toont minstens één rit.
- **Hoofdstappen:**
  1. De gebruiker tikt op een rit.
  2. De dialoog toont datum, tijden, duur, afstand, gem. snelheid, acceleratie, vertraging en bonuspunten.
  3. "Sluiten" sluit de dialoog.
- **Foutscenario:** geen.
- **Nacondities:** geen wijziging.

## Route openen

- **Scherm:** S06 en S07 (knop "Route" in het wireframe).
- **Status:** werkt (alleen Android); zie de bijlage. Sequentiediagram: `diagrams/sequence/OpenRoute.puml`.

---

# Bijlage: request-flow en details

Per use case: uitgebreid scenario, alle foutscenario's, API-calls (request-flow), businessregels en tests.

## Bijlage: Auto reserveren

- **Scherm:** S03 `ReservationScreen`, `ReservationViewModel`. Komt vanuit S02 (Huren); niet ingelogd gaat via S04 en daarna terug naar S03.
- **Actor:** Huurder.
- **Doel:** een auto reserveren voor een periode, met totaalprijs.
- **Pre:** ingelogd; auto bestaat en is niet van de huurder; de auto heeft huurvoorwaarden (prijs per dag).
- **Hoofdscenario:**
  1. De app laadt parallel de auto en de huurvoorwaarden (Loading).
  2. Het scherm toont auto, kenteken en prijs per dag.
  3. De gebruiker vult starttijd en eindtijd in; bij een geldige periode toont het scherm de totaalprijs.
  4. "Reservering bevestigen" is actief zolang beide tijden gevuld zijn, eind > start en er niet al verstuurd wordt (`canConfirm`).
  5. De gebruiker bevestigt; de app zet `submitting` en stuurt `POST /reservations`.
  6. De server valideert, controleert overlap, berekent de prijs en antwoordt 201 met de `Reservation` (status CONFIRMED, `totalPrice`).
  7. De app toont dialoog S03a (**Bevestiging bekijken**).
- **Alternatief en fout:**

| Situatie | Server | Melding in de app |
|---|---|---|
| Eind ≤ start (in de UI) | n.v.t. | Knop uit; `periodInvalid` markeert de periode |
| Start ≤ nu, eind ≤ start of > 30 dagen | 400 | "Ongeldige periode: kies een starttijd in de toekomst en een eindtijd na de starttijd." |
| Overlap met actieve reservering | 409 | "Deze auto is in deze periode al gereserveerd." |
| Eigen auto, auto/gebruiker onbekend, geen huurvoorwaarden | 403, 404, 422 | Servermelding (standaard) |
| 401, netwerkfout | 401 | Standaardmeldingen |
| Auto laden mislukt | n.v.t. | Error met "Opnieuw proberen" (`retry`) |

  De periode wijzigen wist de fout; dubbel tikken stuurt één request.
- **Post:** er is een reservering CONFIRMED met totaalprijs; het tijdsblok is voor anderen bezet.
- **API:**
  - `GET /cars/{id}` → `Car` (openbaar)
  - `GET /cars/{id}/rental-terms` → `RentalTerms` (openbaar; alleen `pricePerDay` gebruikt)
  - `POST /reservations` (token vereist), body `ReservationRequest(carId, startTime, endTime)` → 201 `Reservation`
  - Het user-id komt uit het token, nooit uit de body. Sequentiediagram: `diagrams/sequence/ReserveCar.puml`.
- **Businessregels:** start in de toekomst; eind > start; maximaal 30 dagen; prijs = prijs per dag × begonnen dagen (minimaal 1, afgerond op centen); geen overlap met actieve reserveringen (een geannuleerd blok is opnieuw te reserveren); eigen auto reserveren mag niet.
- **Tests:** app `ReservationViewModelTest`, `UiStateTest`; server `ReservationTest` (unit en e2e). UI-test: geen.

## Bijlage: Bevestiging bekijken

- **Scherm:** dialoog in `ReservationScreen`; `ReservationUiState.Success.confirmation`.
- **Hoofdscenario:**
  1. De dialoog toont auto (kenteken), van, tot, status "Bevestigd" en totaalprijs.
  2. "Naar mijn ritten": de app gaat terug en wisselt naar tab Ritten (S06).
  3. "Sluiten" (of buiten de dialoog tikken): de bevestiging wordt gewist en de app gaat terug naar S02.
- **Alternatief en fout:** geen.
- **API:** geen extra call (gegevens uit de POST-response en de geladen auto).
- **Businessregels:** de prijs is die van de server.
- **Tests:** `ReservationViewModelTest` ("de bevestiging sluiten haalt de bevestiging weg"); navigatie ongetest.

## Bijlage: Reserveringen bekijken

- **Scherm:** S06 `MyReservationsScreen`, `MyReservationsViewModel` (tab Ritten).
- **Pre:** ingelogd (anders eerst S04 met redirect).
- **Hoofdscenario:**
  1. De app laadt parallel `GET /reservations` en `GET /rides/active` (Loading).
  2. Per unieke auto volgt `GET /cars/{id}` voor de naam.
  3. De lijst wordt gesorteerd voor weergave (`sortedForDisplay`): open reserveringen eerst. Een bevestigde reservering waarvan de eindtijd voorbij is en waarop geen rit loopt, toont "Verlopen", heeft geen knoppen en staat bij de gesloten reserveringen (alleen in de app; op de server blijft ze CONFIRMED).
  4. Bij een lopende rit staat bovenaan "Lopende rit" met auto, "Gestart om hh:mm", "Bezig" en "Bekijken" (→ S07, **Lopende rit bekijken**).
  5. Elke kaart toont auto, statuschip, periode en prijs, met knoppen volgens **Reservering annuleren** en **Rit starten**.
  6. Na een wijziging (reservering aangemaakt of geannuleerd, rit gestart of afgerond, auto gewijzigd) ververst de ViewModel stil via de changes-flows: de oude lijst blijft staan, ook bij een fout.
- **Alternatief en fout:**
  - Geen reserveringen en geen rit: Empty, "Nog geen reserveringen".
  - Wel een rit, geen reserveringen: gewoon Success.
  - 204 op `/rides/active`: geen lopende rit (geen fout).
  - Laadfout: Error met "Opnieuw proberen" (standaardmeldingen).
  - Een auto die niet laadt geeft een lege naam (scherm toont "Onbekende auto"), geen Error voor het hele scherm.
- **Post:** geen wijziging.
- **API:** `GET /reservations` → `List<Reservation>`; `GET /rides/active` → 200 `Ride` of 204; `GET /cars/{id}` → `Car`. De eerste twee vereisen een token. Sequentiediagram: `diagrams/sequence/MyOverview.puml`.
- **Businessregels:** alleen eigen reserveringen; statussen PENDING, CONFIRMED, CANCELLED, COMPLETED; de server sorteert op starttijd.
- **Tests:** `MyReservationsViewModelTest`, `MapperTest`; server `ReservationTest` (eigen lijst, lege lijst, 401), `RideTest` (actieve rit 200/204/401).

## Bijlage: Reservering annuleren

- **Scherm:** S06.
- **Pre:** eigen reservering, open (PENDING of CONFIRMED) en `now < start` (`canCancel`).
- **Hoofdscenario:**
  1. "Annuleren" staat alleen bij open reserveringen vóór de starttijd.
  2. De gebruiker tikt erop en bevestigt in de dialoog; `busyReservationId` wordt gezet (knoppen uit, een tweede actie wordt genegeerd).
  3. De app stuurt `PATCH /reservations/{id}/cancel`; de server antwoordt 200 met status CANCELLED.
  4. De app vervangt de kaart door het antwoord (chip "Geannuleerd", geen knoppen) en sorteert opnieuw.
- **Alternatief en fout:**

| Situatie | Server | Melding |
|---|---|---|
| Al geannuleerd/afgerond, starttijd verstreken, andere gebruiker, 422 | 409, 403, 422 | "Annuleren is niet meer mogelijk voor deze reservering." |
| Onbekend id | 404 | Standaard servermelding |
| 401, netwerkfout | 401 | Standaardmeldingen |

  De fout is een eenmalige `actionError`; daarna ververst de lijst stil (de server kan afwijken van de lijst, bv. bij 409/404 of een verloren antwoord). Zo ook bij een mislukte rit-start.
- **Post:** reservering CANCELLED; tijdsblok weer vrij.
- **API:** `PATCH /reservations/{id}/cancel` (token) zonder body → 200 `Reservation`. Geen sequentiediagram in de repo.
- **Businessregels:** alleen vóór de starttijd, alleen eigen reservering, alleen PENDING of CONFIRMED. De server beslist; de app verbergt alleen de knop.
- **Tests:** `MyReservationsViewModelTest`, `MapperTest` (`canCancel`-grenzen); server `ReservationTest` (eigen, 403, 404, al geannuleerd 409, na start 409, e2e 200/401/403). UI-test: geen.

## Bijlage: Rit starten

- **Scherm:** S06 → S07.
- **Pre:** eigen reservering, CONFIRMED en `start ≤ nu ≤ einde` in de app (`canStart`); op de server `start ≤ nu < einde`; de auto wordt niet al door een andere rit gebruikt.
- **Hoofdscenario:**
  1. "Start rit" staat alleen bij een bevestigde reservering binnen de periode en verschijnt of verdwijnt mee met de tijd.
  2. De gebruiker tikt erop; `busyReservationId` wordt gezet.
  3. De app stuurt `POST /reservations/{id}/rides`; de server maakt de rit (201, IN_PROGRESS, `startTime = nu`).
  4. De app zet `rideStarted` en navigeert naar S07; `onNavigated` zet de vlag terug.
- **Alternatief en fout:**

| Situatie | Server | Melding |
|---|---|---|
| Niet CONFIRMED, buiten periode, al een lopende rit, vorige huurder rijdt nog, andere gebruiker, 422 | 409, 403, 422 | "Je kunt deze rit nu niet starten. Misschien rijdt de vorige huurder nog, heb je zelf al een lopende rit of is de reservering nu niet actief." |
| Reservering onbekend | 404 | Standaard servermelding |
| 401, netwerkfout | 401 | Standaardmeldingen |

- **Post:** rit IN_PROGRESS; `GET /rides/active` geeft die terug.
- **API:** `POST /reservations/{id}/rides` (token) zonder body → 201 `Ride`. Sequentiediagram: `diagrams/sequence/StartRide.puml`.
- **Businessregels:** start alleen binnen de reserveringsperiode, alleen bij CONFIRMED, één lopende rit per auto.
- **Tests:** `MyReservationsViewModelTest`, `MapperTest` (`canStart`-grenzen); server `RideTest` (start, 403, 404, 409, e2e 401/403/409). UI-test: geen.

## Bijlage: Lopende rit bekijken

- **Scherm:** S07 `ActiveRideScreen`, `ActiveRideViewModel`, `RideTracker`.
- **Pre:** er loopt een rit (via "Start rit" of "Bekijken" in S06). S07 is alleen via S06 bereikbaar.
- **Hoofdscenario:**
  1. De app laadt `GET /rides/active`, daarna `GET /reservations` (reservering van de rit) en `GET /cars/{carId}`.
  2. Het scherm toont snelheidsmeter, rijtijd, totale tijd, afstand, gem. snelheid (uit `RideTracker.stats`), een kaart met auto, kenteken, starttijd en einde van de reservering, en "Rit afronden".
- **Alternatief en fout:**
  - 204: `NoActiveRide`, "Je hebt geen lopende rit".
  - Reservering niet gevonden: "De reservering van deze rit is niet gevonden."
  - Andere laadfouten: standaardmeldingen met "Opnieuw proberen".
- **Post:** geen.
- **API:** `GET /rides/active` (token; 200 `Ride` of 204), `GET /reservations` (token), `GET /cars/{id}`. Sequentiediagram: `diagrams/sequence/MyOverview.puml`.
- **Businessregels:** de server levert alleen de IN_PROGRESS-rit van de ingelogde gebruiker.
- **Tests:** `ActiveRideViewModelTest`; server `RideTest` (200/204/401).

## Bijlage: Rit afronden

- **Scherm:** S07, S07a (dialoog), S07b (dialoog).
- **Actor:** Huurder; de meetwaarden komen van `RideTracker`.
- **Pre:** er is een lopende rit (`Success`, `finish = Idle`).
- **Hoofdscenario:**
  1. De gebruiker tikt "Rit afronden"; S07a opent (`Confirming`) met afstand, gem. acceleratie, gem. vertraging en parkeerplek (alleen-lezen).
  2. De gebruiker tikt "Rit afronden bevestigen"; state `Submitting` (een tweede bevestiging wordt genegeerd).
  3. De app stuurt `PATCH /rides/{id}/finish` met `RideFinishRequest(distanceM, avgAcceleration, avgDeceleration, latitude, longitude)`.
  4. De server valideert, berekent de bonuspunten, zet de rit en de reservering op COMPLETED en bewaart de parkeerlocatie als huidige locatie van de auto. Antwoord 200 `Ride`.
  5. S07b (`Done`) toont auto, beëindigd, status "Afgerond", afstand en bonuspunten.
  6. "Sluiten" zet de state op `NoActiveRide`; `onFinished` leidt naar tab Ritten (S06).
- **Alternatief en fout:**
  - "Annuleren" in S07a: terug naar S07 (niet tijdens `Submitting`).
  - `Failed`: de dialoog blijft staan en opnieuw bevestigen kan.

| Situatie | Server | Melding |
|---|---|---|
| Rit al afgerond | 409 | "Deze rit is al afgerond." |
| Ongeldige waarden of coördinaten, andere gebruiker, onbekende rit | 400, 403, 404 | "Rit afronden is mislukt, probeer het opnieuw." |
| 401, netwerkfout | 401 | Standaardmeldingen |

- **Post:** rit COMPLETED met `bonusPoints`; reservering COMPLETED (niet meer te starten of annuleren); auto op de parkeerlocatie; `GET /rides/active` geeft 204.
- **API:** `PATCH /rides/{id}/finish` (token), body `RideFinishRequest` → 200 `Ride` (endTime, status, distanceM, bonusPoints). Sequentiediagram: `diagrams/sequence/FinishRide.puml`.
- **Businessregels:**
  - Bonuspunten = volle kilometers, alleen bij een rustige rit (gem. acceleratie < 2,78 m/s² én gem. vertraging < 3,43 m/s²); anders 0.
  - Afstand 0 t/m 6000 km; waarden eindig en niet negatief; geldige coördinaten.
  - Alleen de eigenaar kan afronden, en maar één keer.
- **Tests:** `ActiveRideViewModelTest`; server `BonusPointsTest`, `RideTest` (afronden, 400, 403, 404, 409, 401, parkeerlocatie, reservering COMPLETED). UI-test: geen.

## Bijlage: Rittenhistorie bekijken

- **Scherm:** S09 `RideHistoryScreen`, `RideHistoryViewModel` (via Account → Rittenhistorie).
- **Pre:** ingelogd.
- **Hoofdscenario:**
  1. De app laadt parallel `GET /rides` en `GET /reservations`.
  2. Alleen ritten met status COMPLETED tellen mee.
  3. Via de reservering volgt `GET /cars/{id}` voor naam en kenteken.
  4. Het scherm toont het aantal ritten, de totale afstand en kaarten met de nieuwste bovenaan (auto, bonuspunten, datum, tijden, afstand, duur).
- **Alternatief en fout:**
  - Geen afgeronde ritten: Empty, "Je hebt nog geen ritten gereden".
  - Fout bij ritten of reserveringen: Error met "Opnieuw proberen" (standaardmeldingen).
  - Een auto die niet laadt geeft lege naam en kenteken ("Onbekende auto"), geen Error voor het hele scherm.
- **Post:** geen.
- **API:** `GET /rides` (token) → `List<Ride>` (eigen ritten, nieuwste eerst), `GET /reservations` (token), `GET /cars/{id}`. Sequentiediagram: `diagrams/sequence/MyOverview.puml`.
- **Businessregels:** totale afstand = som van `distanceM`; duur en gem. snelheid worden in de app berekend uit start, einde en afstand.
- **Tests:** `RideHistoryViewModelTest`, `UiStateTest`, `MapperTest`; server `RideTest` (ritoverzicht 200/401). UI-test: geen.

## Bijlage: Ritdetails bekijken

- **Scherm:** dialoog in `RideHistoryScreen` (`selectedRideId`).
- **Pre:** **Rittenhistorie bekijken** toont minstens één rit.
- **Hoofdscenario:**
  1. De gebruiker tikt op een rit.
  2. De dialoog toont auto, kenteken, status "Afgerond", datum, start en einde, duur, afstand, gem. snelheid, gem. acceleratie, gem. vertraging en bonuspunten.
  3. "Sluiten" sluit de dialoog.
- **Alternatief en fout:** geen.
- **Post:** geen.
- **API:** geen (dezelfde `Ride`; alleen schermstate).
- **Businessregels:** gem. snelheid en duur worden in de app berekend.
- **Tests:** geen specifieke test; de mapping is gedekt door `MapperTest`.

## Bijlage: Route openen

- **Scherm:** S06 en S07 (knop "Route" in het wireframe).
- **Doel:** navigatie naar de auto in Google Maps.
- **Status:** werkt. De knop haalt via `GET /cars/{carId}/maps` de Google Maps-link op en opent die in de maps-app of browser (`OpenUrlEffect`). Fouten: 404 geen locatie bekend (`route_error_no_location`), geen app om te openen (`route_error_open`); S06 toont ze in een dialoog, S07 onder de knop. Alleen op Android bekeken. Sequentiediagram: `diagrams/sequence/OpenRoute.puml`.
- **Tests:** server `MapTest` (maps-URL, 401, 400, 404); UI-test `MyReservationsScreenTest` (Route-knop met het id van de auto).

---

# Demo voor het filmpje

## Voorgestelde volgorde

1. **Inloggen** met een seed-gebruiker (zie testdata).
2. **Auto reserveren:** open een auto, tik "Huren" en kies een starttijd over ongeveer 2 minuten en een eindtijd daarna (de datum- en tijdkiezer werkt op minuten). Bevestig.
3. **Bevestiging bekijken:** toon de dialoog en kies "Naar mijn ritten".
4. **Reserveringen bekijken:** toon de nieuwe reservering in S06.
5. **Reservering annuleren (optioneel):** maak hiervoor een aparte tweede reservering (of annuleer een seed-reservering in 2099, zie testdata); annuleer de reservering die je daarna wilt starten niet.
6. **Wachten** tot "Start rit" bij de eerste reservering verschijnt.
7. **Rit starten:** tik "Start rit"; S07 opent.
8. **Lopende rit bekijken:** toon S07.
9. **Rit afronden:** "Rit afronden", S07a, bevestigen, S07b, "Sluiten" (terug in S06).
10. **Rittenhistorie bekijken** (Account → Rittenhistorie) en **Ritdetails bekijken** door op een rit te tikken.

## Testdata

- **Seed-gebruikers** (`server/resources/data/seed/users.sql`): `eigenaar1@carshare.nl`, `eigenaar2@carshare.nl`, `eigenaar3@carshare.nl` en `eigenaar4@carshare.nl`, allemaal met wachtwoord `Welkom123!`. De seed wordt bij elke start van de server opnieuw geladen (zie `.claude/database.md`).
- **Eigen auto reserveren mag niet** (403): kies een auto die niet van de ingelogde gebruiker is. Eigenaren in `car.sql`: gebruiker 1 heeft auto 1, 4 en 8; gebruiker 2 heeft auto 2, 5 en 7; gebruiker 3 heeft auto 3 en 6. Gebruiker 3 kan dus bijvoorbeeld auto 1 (BMW M235I) reserveren.
- **Rittenhistorie met bonuspunten:** gebruiker 3 (`eigenaar3@carshare.nl`) heeft een seed-rit op reservering 1 (auto 1): 48,25 km en 48 bonuspunten. Gebruiker 1 heeft een seed-rit (auto 2, reservering 2) met 0 bonuspunten (te hard accelereren en remmen). Gebruiker 2 en 4 hebben geen seed-ritten. Een demo als gebruiker 3 toont dus een rit met bonuspunten in S09 en S09a.
- **Seed-reserveringen in 2099** (reservering 4 van gebruiker 3, 5 van gebruiker 1, 6 van gebruiker 4, die laatste PENDING) liggen ver in de toekomst: ze zijn alleen te annuleren, niet te starten (start pas binnen de periode).

## De wachtstap bij "Rit starten"

De server eist bij reserveren een starttijd in de toekomst (`start > nu`, anders 400) en de app toont "Start rit" pas binnen de periode (`start ≤ nu ≤ einde`). Een reservering kan dus niet op hetzelfde moment worden gemaakt en gestart; kies een starttijd over ongeveer 2 minuten en wacht (de knop verschijnt vanzelf, `canStart` tikt mee met de tijd). Monteer de wachttijd weg in het filmpje of vul hem met **Reserveringen bekijken** en **Reservering annuleren**.

## Navigatie

S07 is alleen bereikbaar via S06 ("Start rit" of "Bekijken" bij de lopende rit); er is geen andere ingang (`App.kt`). S09 bereik je via Account → Rittenhistorie.

## Wat niet (volledig) te demonstreren is

- **Bonuspunten bij een verse rit:** `RideTracker` meet met GPS alleen zolang S07 open staat (alleen Android bekeken); wie de rit niet echt rijdt, krijgt afstand 0 en dus 0 bonuspunten. Voor bonuspunten zonder te rijden: de seed-rit van gebruiker 3, of de backend-demo met echte waarden via HTTP-requests.
- **Foto maken op iOS:** niet geïmplementeerd; foto's maken kan alleen op Android (bekijken werkt op beide), zie `decisions.md`.

---

# Hiaten en aandachtspunten

- **Route-knop (**Route openen**):** werkt sinds `feature/car-location-route`.
- **Ritmeting:** `RideTracker` berekent snelheid, afstand, rijtijd, gemiddelde acceleratie en vertraging en de parkeerplek uit de GPS-posities, maar alleen zolang S07 open staat (op de achtergrond wordt niet gemeten). Alleen op Android bekeken.
- **Foto's:** maken met de camera alleen op Android, uploaden en tonen (Coil) werkt; op iOS alleen bekijken.
- **UI-tests:** Compose UI-tests staan in `shared/test@jvm/ui/screens` (worden nog aangevuld), naast unit- en ViewModel-tests in `shared/test`.
- **Ongetest:** de dialoog S09a, de navigatie na S03a en de terugkeer van S07b naar S06 (alleen handmatig te controleren).
- **Navigatie naar S07:** "Bekijken" en "Start rit" leiden beide naar S07 zonder rit-id; S07 haalt de lopende rit zelf op via `/rides/active`.

## Open vragen met aanbeveling

1. **Bonuspunten in het filmpje?** `RideTracker` meet alleen tijdens echt rijden met S07 open. Aanbeveling: een korte echte rit opnemen; anders de backend-demo met echte waarden via HTTP-requests en in S09 de seed-rit van gebruiker 3.
2. ~~**Route-knop implementeren of schrappen?**~~ Opgelost: **Route openen** werkt (Android) en staat in het use case diagram.
3. **Generieke melding bij 403, 404 en 422 bij reserveren?** Aanbeveling: laten staan; de UI voorkomt deze situaties grotendeels. Als bewuste keuze in het document vermelden.
4. **Hoeveel scenario's per use case in het document en filmpje?** Aanbeveling: in het document de korte beschrijving (met één foutscenario) en de bijlage; in het filmpje het hoofdscenario plus één foutscenario per use case (bv. overlap 409 bij reserveren, annuleren na de starttijd); de docent hierover kort bevragen.
5. **Uitbreiden met de rest van de app:** de use cases en user stories voor Verhuurder, zoeken, account, enz. komen van de teamgenoten die die schermen bouwen. Aanbeveling: dezelfde naamgeving (use cases met alleen de naam, user stories als `US-<naam>`, zonder nummers) en hetzelfde korte plus bijlage-sjabloon aanhouden, zodat het ontwikkeldocument uniform blijft.
