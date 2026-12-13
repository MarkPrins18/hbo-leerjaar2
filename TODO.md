# TODO

- **Inloggen blijft niet bewaard na een herstart van de app**: het JWT-token staat alleen in het geheugen (`Session`, `shared/src/api/`); na het stoppen van de app moet je opnieuw inloggen. Let op: opslaan van het token is een beveiligingskeuze, eerst voorleggen (zie `.claude/room.md` §1: key-value, geen Room).
- **Accountscherm toont voorbeelddata**: alles komt uit de vaste `sampleAccount` in `shared/src/ui/screens/AccountScreen.kt` (`// TODO backend`): het e-mailadres "jan@voorbeeld.nl" in plaats van dat van de ingelogde gebruiker, "Mijn auto's (2)" (`carCount`), "Rittenhistorie (12)" en "Voltooide ritten" (`completedRides`) en het saldo 128 (`bonusPoints`). Nodig: een `AccountViewModel` die dit van de server laadt (`uistate.md`).
