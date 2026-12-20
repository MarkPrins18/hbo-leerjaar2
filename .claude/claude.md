# Car Sharing API

Schoolproject autodeelplatform: Ktor-API (`server`) + Compose-app (`shared`, Android/iOS), gedeelde contracten in `contracts`.

## Werkwijze
- Praat Nederlands. Code, identifiers en KDoc Engels; foutmeldingen naar de client Nederlands.
- Grotere wijzigingen: eerst voorstel, pas na akkoord aanpassen. Bij twijfel: vragen.
- Pragmatisch en simpel.
- Kotlin/Ktor/Compose-aanpak, in deze volgorde:
  1. Bestaande code in deze repo gaat voor.
  2. De slides, alleen het bestand van de module waaraan je werkt: `server` → `.claude/informatie/slides-p1.md` (Ktor), `shared`/app → `.claude/informatie/slides-p2.md` (Compose). *Uit de slides* is de lesstof en heeft voorrang; *Uit de gastles* komt daarna (zie de leeswijzer bovenaan `slides-p2.md`).
  3. Alleen als de slides het niet behandelen of een aanvulling aantoonbaar een beter resultaat geeft: *Aanvulling* in het slides-bestand en de voorbeelden in `voorbeelden.md`. Noem dan de bron en waarom je afwijkt van de slides.
  4. Niet gevonden → zoek in de repo's uit `voorbeelden.md` en vul het voorbeeld aan (met bron).
- Eisen school: `requirements-kort.md` (lees vóór een nieuwe feature); details/letterlijk: `requirements.md` (leidend).
- Weinig commentaar. `//check`, `//remove` en `//rename` zijn notities: laten staan.
- Na een wijziging: `./kotlin build` (Windows: `.\kotlin.bat build`), geen Gradle. Op Windows slaat dit iOS over (`iosApp` bouwt alleen op macOS).
- Werk altijd via subagents: de hoofdagent verdeelt en coördineert alleen. Bouwen, testen, mergen en de build-controle gaan ook naar subagents. Korte vragen zonder codewijziging mag je direct beantwoorden. Worktree-agents kunnen van een oudere commit starten: laat de integrator cherry-picken op de doelbranch.

## Regels
- Alleen Kotlin stdlib, geen `java.*` (uitzonderingen staan in `.claude/decisions.md`). Server: geen DI-library; dependencies via constructors vanuit `Routing.kt`. App (`shared`): Koin volgens `.claude/koin.md`.
- Route → Service → Repository. Routes kennen alleen services.
- Validatie in `services/CarValidation.kt`.
- Fouten: gooi alleen exceptions uit `services/Exception.kt` (niet Ktor's); `StatusPages.kt` handelt ze af, nooit zelf foutcodes responden.
- Repository-functies zijn `suspend` met `suspendTransaction`; ids zijn `Int`.
- Auth: `requireAuthentication { }` + `call.authenticatedUserId()` (`Authentication.kt`); nooit een user-id uit de request.
- Eigendomscontrole in de service: geef `userId` door, gooi `ForbiddenException` als het niet klopt.

## Modules
- `contracts`: alleen `@Serializable` klassen (`contracts.models`/`requests`/`responses`), geen logica, geen server-only velden.
- `shared`: alleen common code (geen `src@android`/`src@ios`, geen expect/actual). Compose-UI (Android+iOS), zoals de demo's van de docent. Schermen: `ui/screens/<Naam>Screen.kt` met `@Preview`; theme `ui/theme/`; HTTP-client `api/`; Koin-modules per feature in `dependencies/`. Teksten in `composeResources/values/strings.xml` (NL) én `values-en/` (EN) via `stringResource(Res.string.x)`, nooit hard; taalonafhankelijke format-/eenheidstrings (alleen placeholders, eenheden of symbolen) alleen in `values/`.
- `androidApp` / `iosApp`: alleen het startpunt dat `App()` toont, plus platformcode die `shared` niet gedeeld kan doen (taal-override, systeembalken), via `PlatformSettings` meegegeven aan `App()`.

## Lees eerst
- `.claude/decisions.md` vóór wijzigingen aan RDW-import, mappers of datamodellen.
- `.claude/testing.md` vóór tests schrijven.
- `.claude/database.md` vóór wijzigingen aan tabellen of seeddata.
- `.claude/koin.md` vóór Koin, ViewModels of `dependencies/` aanpassen.
- `.claude/uistate.md` vóór ViewModels of schermen met state.
- `.claude/api.md` vóór repositories, endpoints of foutmeldingen van requests in de app.
- `.claude/nav3.md` vóór navigatie, routes of nieuwe schermen aanpassen.
- `.claude/device-testing.md` vóór testen op een toestel (tablet/emulator) of het serveradres aanpassen.
- `.claude/components.md` vóór invoervelden, placeholders of voorbeelddata (sample data) aanpassen.
- `.claude/room.md` vóór lokale opslag (Room) toevoegen of aanpassen.
