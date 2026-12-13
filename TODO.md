# TODO

- **Inloggen blijft niet bewaard na een herstart van de app**: het JWT-token staat alleen in het geheugen (`Session`, `shared/src/api/`); na het stoppen van de app moet je opnieuw inloggen. Let op: opslaan van het token is een beveiligingskeuze, eerst voorleggen (zie `.claude/room.md` §1: key-value, geen Room).
- **Accountscherm toont voorbeelddata**: er staat "jan@voorbeeld.nl" in plaats van het e-mailadres van de ingelogde gebruiker (`shared/src/ui/screens/AccountScreen.kt`).
