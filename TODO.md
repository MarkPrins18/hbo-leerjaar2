# TODO

- **Accountacties zonder backend**: e-mailadres wijzigen, wachtwoord wijzigen, probleem melden en account verwijderen hebben nog geen endpoint (`// TODO backend` in `AccountViewModel`); "account verwijderen" logt alleen uit. Endpoints bouwen of de knoppen verbergen.

## Mogelijke verbeterpunten

- `RideRepository.rideChanges` en `ReservationRepository.reservationChanges` kunnen `SharedFlow<Unit>` worden: geen collector gebruikt het id.
- `LastSearchDao.getLastSearch()` geeft een `Flow`, maar de enige aanroeper doet `.first()`: een gewone `suspend fun` is genoeg.
