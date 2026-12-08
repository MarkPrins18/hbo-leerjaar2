# Use cases: reserveren en ritten (S03, S06, S07, S09)

Bron voor het ontwikkeldocument en het filmpje van de school ("use cases zijn de rode draad", zie `informatie/requirements.md`). Beschrijft het werkelijke gedrag van de app (`shared/src/ui/viewmodels/`, `shared/src/api/`) en de server (`server/src/routes|services`). Het diagram staat in `diagrams/usecases/UseCases.puml`; de sequentiediagrammen in `diagrams/sequence/` (backend #9, #11, #13).

## Leeswijzer

**Gemeenschappelijke voorwaarde (pre):** de gebruiker is ingelogd en heeft een Bearer-token. Alle calls staan achter `requireAuthentication`; zonder geldig token antwoordt de server 401.

**Standaardmeldingen** (`LoadState.kt`, `strings.xml`), in de beschrijvingen kort "standaardmeldingen":

| Situatie | Melding (NL) |
|---|---|
| 401 | "Je sessie is verlopen, log opnieuw in" |
| 404 bij laden | "Niet gevonden" |
| Netwerkfout (`IOException`) | "Geen verbinding, controleer je internet" |
| Andere status of fout | "Er ging iets mis op de server, probeer het later opnieuw" |

Bij laden toont het scherm Loading en bij een fout Error met "Opnieuw proberen". Foutcodes van de server zijn exceptions uit `services/Exception.kt`, afgehandeld in `StatusPages.kt`.

**Sjabloon per use case:** scherm, actor, doel, pre, hoofdscenario, alternatief/fout, post, API (= request-flow), businessregels, tests.

## Overzicht

| UC | Naam | Scherm | Actor | Architecturally relevant |
|---|---|---|---|---|
| UC-01 | Auto reserveren | S03 | Huurder | Ja (backend #9) |
| UC-02 | Bevestiging bekijken | S03a | Huurder | Nee, onderdeel van UC-01 |
| UC-03 | Mijn reserveringen en lopende rit bekijken | S06 | Huurder | Ja (#13) |
| UC-04 | Reservering annuleren | S06 | Huurder | Ja (#9) |
| UC-05 | Rit starten | S06 → S07 | Huurder | Ja (#11) |
| UC-06 | Lopende rit bekijken | S07 | Huurder | Ja (#13) |
| UC-07 | Rit afronden en resultaat bekijken | S07, S07a, S07b | Huurder | Ja (#11, #12) |
| UC-08 | Rittenhistorie bekijken | S09 | Huurder | Ja (#13) |
| UC-09 | Ritdetails bekijken | S09a | Huurder | Nee, onderdeel van UC-08 |
| UC-10 | Route naar auto openen | S06, S07 | Huurder | Nee, nog niet werkend |

---

## UC-01 Auto reserveren

- **Scherm:** S03 `ReservationScreen`, `ReservationViewModel`. Komt vanuit S02 (Huren); niet ingelogd gaat via S04 en daarna terug naar S03.
- **Actor:** Huurder.
- **Doel:** een auto reserveren voor een periode, met totaalprijs.
- **Pre:** ingelogd; auto bestaat en is niet van de huurder; de auto heeft huurvoorwaarden (prijs per dag).
- **Hoofdscenario:**
  1. De app laadt parallel de auto en de huurvoorwaarden (Loading).
  2. Het scherm toont auto, kenteken en prijs per dag.
  3. De gebruiker vult starttijd en eindtijd in.
  4. "Reservering bevestigen" is actief zolang beide tijden gevuld zijn, eind > start en er niet al verstuurd wordt (`canConfirm`).
  5. De gebruiker bevestigt; de app zet `submitting` en stuurt `POST /reservations`.
  6. De server valideert, controleert overlap, berekent de prijs en antwoordt 201 met de `Reservation` (status CONFIRMED, `totalPrice`).
  7. De app toont dialoog S03a (UC-02).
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
  - `GET /cars/{id}` → `Car`
  - `GET /cars/{id}/rental-terms` → `RentalTerms` (alleen `pricePerDay` gebruikt)
  - `POST /reservations`, body `ReservationRequest(carId, startTime, endTime)` → 201 `Reservation`
  - Het user-id komt uit het token, nooit uit de body. Sequentiediagram: `diagrams/sequence/ReserveCar.puml`.
- **Businessregels:** start in de toekomst; eind > start; maximaal 30 dagen; prijs = prijs per dag × begonnen dagen (minimaal 1, afgerond op centen); geen overlap met actieve reserveringen (een geannuleerd blok is opnieuw te reserveren); eigen auto reserveren mag niet.
- **Tests:** app `ReservationViewModelTest`, `UiStateTest`; server `ReservationTest` (unit en e2e). UI-test: geen.

## UC-02 Bevestiging bekijken (S03a)

- **Scherm:** dialoog in `ReservationScreen`; `ReservationUiState.Success.confirmation`.
- **Actor:** Huurder.
- **Doel:** de gemaakte reservering controleren.
- **Pre:** UC-01 is geslaagd.
- **Hoofdscenario:**
  1. De dialoog toont auto (kenteken), van, tot, status "Bevestigd" en totaalprijs.
  2. "Naar mijn ritten": de app gaat terug en wisselt naar tab Ritten (S06).
  3. "Sluiten" (of buiten de dialoog tikken): de bevestiging wordt gewist en de app gaat terug naar S02.
- **Alternatief en fout:** geen.
- **Post:** reservering blijft bestaan; zichtbaar in S06.
- **API:** geen extra call (gegevens uit de POST-response en de geladen auto).
- **Businessregels:** de prijs is die van de server.
- **Tests:** `ReservationViewModelTest` ("de bevestiging sluiten haalt de bevestiging weg"); navigatie ongetest.

## UC-03 Mijn reserveringen en lopende rit bekijken

- **Scherm:** S06 `MyReservationsScreen`, `MyReservationsViewModel` (tab Ritten).
- **Actor:** Huurder.
- **Doel:** overzicht van eigen reserveringen met status en een eventuele lopende rit.
- **Pre:** ingelogd (anders eerst S04 met redirect).
- **Hoofdscenario:**
  1. De app laadt parallel `GET /reservations` en `GET /rides/active` (Loading).
  2. Per unieke auto volgt `GET /cars/{id}` voor de naam.
  3. De lijst wordt gesorteerd voor weergave (`sortedForDisplay`).
  4. Bij een lopende rit staat bovenaan "Lopende rit" met auto, "Gestart om hh:mm", "Bezig" en "Bekijken" (→ S07).
  5. Elke kaart toont auto, statuschip, periode en prijs, met knoppen volgens UC-04 en UC-05.
  6. Bij terugkeer naar het scherm ververst `reload()` stil: de oude lijst blijft staan, ook bij een fout.
- **Alternatief en fout:**
  - Geen reserveringen en geen rit: Empty, "Nog geen reserveringen".
  - Wel een rit, geen reserveringen: gewoon Success.
  - 204 op `/rides/active`: geen lopende rit (geen fout).
  - Laadfout: Error met "Opnieuw proberen" (standaardmeldingen).
  - Een auto die niet laadt geeft een lege naam (scherm toont "Onbekende auto"), geen Error voor het hele scherm.
- **Post:** geen wijziging.
- **API:** `GET /reservations` → `List<Reservation>`; `GET /rides/active` → 200 `Ride` of 204; `GET /cars/{id}` → `Car`. Sequentiediagram: `diagrams/sequence/MyOverview.puml`.
- **Businessregels:** alleen eigen reserveringen; statussen PENDING, CONFIRMED, CANCELLED, COMPLETED; de server sorteert op starttijd.
- **Tests:** `MyReservationsViewModelTest`, `MapperTest`; server `ReservationTest` (eigen lijst, lege lijst, 401), `RideTest` (actieve rit 200/204/401).

## UC-04 Reservering annuleren

- **Scherm:** S06.
- **Actor:** Huurder.
- **Doel:** een reservering laten vervallen.
- **Pre:** eigen reservering, open (PENDING of CONFIRMED) en `now < start` (`canCancel`).
- **Hoofdscenario:**
  1. "Annuleren" staat alleen bij open reserveringen vóór de starttijd.
  2. De gebruiker tikt erop; `busyReservationId` wordt gezet (knoppen uit, een tweede actie wordt genegeerd).
  3. De app stuurt `PATCH /reservations/{id}/cancel`; de server antwoordt 200 met status CANCELLED.
  4. De app vervangt de kaart door het antwoord (chip "Geannuleerd", geen knoppen) en sorteert opnieuw.
- **Alternatief en fout:**

| Situatie | Server | Melding |
|---|---|---|
| Al geannuleerd/afgerond, starttijd verstreken, andere gebruiker, 422 | 409, 403, 422 | "Annuleren is niet meer mogelijk voor deze reservering." |
| Onbekend id | 404 | Standaard servermelding |
| 401, netwerkfout | 401 | Standaardmeldingen |

  De fout is een eenmalige `actionError`; de lijst blijft ongewijzigd.
- **Post:** reservering CANCELLED; tijdsblok weer vrij.
- **API:** `PATCH /reservations/{id}/cancel` zonder body → 200 `Reservation`. (Geen sequentiediagram in de repo.)
- **Businessregels:** alleen vóór de starttijd, alleen eigen reservering, alleen PENDING of CONFIRMED. De server beslist; de app verbergt alleen de knop.
- **Tests:** `MyReservationsViewModelTest`, `MapperTest` (`canCancel`-grenzen); server `ReservationTest` (eigen, 403, 404, al geannuleerd 409, na start 409, e2e 200/401/403). UI-test: geen.

## UC-05 Rit starten

- **Scherm:** S06 → S07.
- **Actor:** Huurder.
- **Doel:** de rit beginnen binnen de gereserveerde periode.
- **Pre:** eigen reservering, CONFIRMED en `start ≤ nu ≤ einde` in de app (`canStart`); op de server `start ≤ nu < einde`; de auto wordt niet al door een andere rit gebruikt.
- **Hoofdscenario:**
  1. "Start rit" staat alleen bij een bevestigde reservering binnen de periode en verschijnt of verdwijnt mee met de tijd.
  2. De gebruiker tikt erop; `busyReservationId` wordt gezet.
  3. De app stuurt `POST /reservations/{id}/rides`; de server maakt de rit (201, IN_PROGRESS, `startTime = nu`).
  4. De app zet `rideStarted` en navigeert naar S07; `onNavigated` zet de vlag terug.
- **Alternatief en fout:**

| Situatie | Server | Melding |
|---|---|---|
| Niet CONFIRMED, buiten periode, auto al in gebruik, andere gebruiker, 422 | 409, 403, 422 | "Je kunt deze rit nu niet starten." |
| Reservering onbekend | 404 | Standaard servermelding |
| 401, netwerkfout | 401 | Standaardmeldingen |

- **Post:** rit IN_PROGRESS; `GET /rides/active` geeft die terug.
- **API:** `POST /reservations/{id}/rides` zonder body → 201 `Ride`. Sequentiediagram: `diagrams/sequence/StartRide.puml`.
- **Businessregels:** start alleen binnen de reserveringsperiode, alleen bij CONFIRMED, één lopende rit per auto.
- **Tests:** `MyReservationsViewModelTest`, `MapperTest` (`canStart`-grenzen); server `RideTest` (start, 403, 404, 409, e2e 401/403/409). UI-test: geen.

## UC-06 Lopende rit bekijken

- **Scherm:** S07 `ActiveRideScreen`, `ActiveRideViewModel`, `RideTracker`.
- **Actor:** Huurder.
- **Doel:** de lopende rit en de meetwaarden volgen.
- **Pre:** er loopt een rit (via "Start rit" of "Bekijken" in S06).
- **Hoofdscenario:**
  1. De app laadt `GET /rides/active`, daarna `GET /reservations` (reservering van de rit) en `GET /cars/{carId}`.
  2. Het scherm toont snelheidsmeter, rijtijd, totale tijd, afstand, gem. snelheid (uit `RideTracker.stats`), een kaart met auto, kenteken, starttijd en einde van de reservering, en "Rit afronden".
- **Alternatief en fout:**
  - 204: `NoActiveRide`, "Je hebt geen lopende rit".
  - Reservering niet gevonden: "De reservering van deze rit is niet gevonden."
  - Andere laadfouten: standaardmeldingen met "Opnieuw proberen".
- **Post:** geen.
- **API:** `GET /rides/active` (200 `Ride` of 204), `GET /reservations`, `GET /cars/{id}`.
- **Businessregels:** de server levert alleen de IN_PROGRESS-rit van de ingelogde gebruiker.
- **Tests:** `ActiveRideViewModelTest`; server `RideTest` (200/204/401).

## UC-07 Rit afronden en resultaat bekijken (S07a, S07b)

- **Scherm:** S07, S07a (dialoog), S07b (dialoog).
- **Actor:** Huurder; de meetwaarden komen van `RideTracker`.
- **Doel:** de rit afsluiten en bonuspunten krijgen.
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
- **API:** `PATCH /rides/{id}/finish`, body `RideFinishRequest` → 200 `Ride` (endTime, status, distanceM, bonusPoints). Sequentiediagram: `diagrams/sequence/FinishRide.puml`.
- **Businessregels:**
  - Bonuspunten = volle kilometers, alleen bij een rustige rit (gem. acceleratie < 2,78 m/s² én gem. vertraging < 3,43 m/s²); anders 0.
  - Afstand 0 t/m 6000 km; waarden eindig en niet negatief; geldige coördinaten.
  - Alleen de eigenaar kan afronden, en maar één keer.
- **Tests:** `ActiveRideViewModelTest`; server `BonusPointsTest`, `RideTest` (afronden, 400, 403, 404, 409, 401, parkeerlocatie, reservering COMPLETED). UI-test: geen.

## UC-08 Rittenhistorie bekijken

- **Scherm:** S09 `RideHistoryScreen`, `RideHistoryViewModel` (via Account → Rittenhistorie).
- **Actor:** Huurder.
- **Doel:** afgeronde ritten overzien.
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
- **API:** `GET /rides` → `List<Ride>` (eigen ritten, nieuwste eerst), `GET /reservations`, `GET /cars/{id}`.
- **Businessregels:** totale afstand = som van `distanceM`; duur en gem. snelheid worden in de app berekend uit start, einde en afstand.
- **Tests:** `RideHistoryViewModelTest`, `UiStateTest`, `MapperTest`; server `RideTest` (ritoverzicht 200/401). UI-test: geen.

## UC-09 Ritdetails bekijken (S09a)

- **Scherm:** dialoog in `RideHistoryScreen` (`selectedRideId`).
- **Actor:** Huurder.
- **Doel:** de gegevens van één rit zien.
- **Pre:** UC-08 toont minstens één rit.
- **Hoofdscenario:**
  1. De gebruiker tikt op een rit.
  2. De dialoog toont auto, kenteken, status "Afgerond", datum, start en einde, duur, afstand, gem. snelheid, gem. acceleratie, gem. vertraging en bonuspunten.
  3. "Sluiten" sluit de dialoog.
- **Alternatief en fout:** geen.
- **Post:** geen.
- **API:** geen (dezelfde `Ride`; alleen schermstate).
- **Businessregels:** gem. snelheid en duur worden in de app berekend.
- **Tests:** geen specifieke test; de mapping is gedekt door `MapperTest`.

## UC-10 Route naar auto openen

- **Scherm:** S06 en S07 (knop "Route" in het wireframe).
- **Actor:** Huurder.
- **Doel:** navigatie naar de auto in Google Maps.
- **Status:** niet werkend. `onRoute` is `null` in `shared/src/App.kt` (TODO), dus de knop wordt niet getoond. De app roept `GET /cars/{carId}/maps` niet aan, hoewel de backend dat endpoint heeft. Niet in het filmpje opnemen.
- **Tests:** geen.

---

## Hiaten en aandachtspunten

- **Route-knop (UC-10):** verborgen, zie hierboven.
- **Sensorwaarden nul:** `RideTracker` levert overal 0 (snelheid, tijden, afstand, acceleratie, vertraging, coördinaten). Het afrondverzoek stuurt nulwaarden en de bonuspunten zijn in een demo 0. Het wireframe toont voorbeeldwaarden (bv. 42,3 km en +12).
- **Foto's:** `PhotoListRow` toont een placeholder; de app roept `GET /cars/{id}/photos` niet aan.
- **UI-tests ontbreken** (geen `androidTest`); alleen unit- en ViewModel-tests in `shared/test`. De eis is minimaal 3 UI-tests voor deel 2.
- **Ongetest:** de dialoog S09a, de navigatie na S03a en de terugkeer van S07b naar S06 (alleen handmatig te controleren).
- **Navigatie naar S07:** "Bekijken" en "Start rit" leiden beide naar S07 zonder rit-id; S07 haalt de lopende rit zelf op via `/rides/active`.

### Open vragen met aanbeveling

1. **Bonuspunten in het filmpje terwijl `RideTracker` nul levert?** Aanbeveling: eerst GPS en accelerometer koppelen (les 13); anders de backend-demo met echte waarden via HTTP-requests tonen en in S09 ritten met bonuspunten uit de seeddata.
2. **Route-knop implementeren of schrappen?** Aanbeveling: UC-10 niet opnemen tot het werkt en in het ontwikkeldocument als "gepland" noemen.
3. **Generieke melding bij 403, 404 en 422 bij reserveren?** Aanbeveling: laten staan; de UI voorkomt deze situaties grotendeels. Als bewuste keuze in het document vermelden.
4. **Hoeveel scenario's per use case in het document en filmpje?** Aanbeveling: één vast sjabloon voor alle, in het filmpje het hoofdscenario plus één foutscenario per use case (bv. overlap 409 bij reserveren, annuleren na de starttijd); de docent hierover kort bevragen.
5. **User stories ontbreken in de repo** (`requirements.md`). Aanbeveling: afleiden uit deze use cases ("Als huurder wil ik … zodat …", één per UC) met dezelfde nummering.
