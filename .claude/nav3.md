# Navigatie (Navigation 3)

## Opbouw
- `shared/src/navigation/Routes.kt`: elke bestemming is een `@Serializable` `data object`/`data class` in `sealed interface Route : NavKey` (argument bv. `data class CarDetail(val carId: Int)`). `carSharingSavedStateConfig` (`subclassesOfSealed<Route>()`) registreert alle routes, zodat de stacks ook op iOS opgeslagen en hersteld worden.
- `shared/src/App.kt`: alle stacks, de navigatiefuncties, één `entryProvider { entry<Route.X> { … } }` en `NavDisplay(entries = …)`.

## Stacks
- `authStack` (start `Route.Login`): Login en Register.
- `tabStacks: Map<NavigationTab, NavBackStack>`: per tab een eigen `rememberNavBackStack(carSharingSavedStateConfig, <root>)`. Roots: Search → `Route.Search`, Rides → `Route.Rides`, Account → `Route.Account`.
- Actieve stack: `loggedIn` en `currentTab` (beide `rememberSaveable`). Niet ingelogd → `authStack`, anders `tabStacks.getValue(currentTab)`.
- Elke stack wordt altijd gedecoreerd via `rememberStackEntries` (`rememberDecoratedNavEntries` met een eigen `rememberSaveableStateHolderNavEntryDecorator` + `rememberViewModelStoreNavEntryDecorator`), ook als hij niet zichtbaar is. Uitzondering: `authStack` krijgt na inloggen een lege lijst, zodat de decorators Login/Register als gepopt zien en hun state en ViewModels (incl. wachtwoord) wissen. `NavDisplay` krijgt: niet ingelogd → auth-entries; tab Search → Search-entries; andere tab → Search-entries + entries van die tab.
- Waarom: geef je `NavDisplay` alleen de actieve `backStack`, dan zien de decorators de entries van de verlaten tab als gepopt en wissen ze `rememberSaveable`-state en ViewModels (getest op tablet: kenteken in AddCar, zoekterm op Zoeken en verwijderde auto op Mijn auto's waren weg na een tabwissel). Eigen decorators per stack: dezelfde route in twee stacks deelt geen state.

## Gedrag
- Inloggen/registreren: `showFirstTab` zet `loggedIn = true` en `currentTab = Search` en snoeit `authStack` terug tot Login (later uitloggen landt op Login). Terug gaat dus niet naar login.
- Tab-klik (`onTabClick`): andere tab → `currentTab` wisselen; de stack van die tab blijft bewaard. Dezelfde tab nogmaals → terug naar de root van die tab.
- `navigate(route)`: voegt toe aan de actieve stack, niet als dezelfde route er al bovenop staat.
- `goBack`: pop; op de root van Rides/Account → naar de Search-tab.
- Systeem-terug op de root van Rides/Account: Search-entries liggen eronder, dus `NavDisplay` roept `onBack` (`goBack`) aan, die naar Search wisselt. Op de root van Search handelt `NavDisplay` niets af (app naar achtergrond).
- Entry-lambdas lezen de stack via `currentStack()`, omdat ze een recompositie kunnen overleven.

## Bron
De slides (`informatie/slides-p2.md`, Navigation 3, dia 11-24) behandelen alleen één back stack. Het patroon met een stack per tab, gedecoreerde entries per stack en Search onder de andere tabs komt uit android nav3-recipes `multiplestacks/` (`informatie/voorbeelden.md`). Waarom afgeweken: tabs onthouden waar je was, inclusief schermstate.

## Nieuw scherm toevoegen
1. Route in `Routes.kt`: `@Serializable data object X : Route` of `data class X(val carId: Int) : Route`. Het scherm komt op de stack van de tab waar je vandaan navigeert.
2. Scherm in `ui/screens/<Naam>Screen.kt` (zie *Schermen*).
3. In `App.kt`: `entry<Route.X> { route -> XScreen(carId = route.carId, onBack = goBack, onTabClick = onTabClick) }`.
4. Vanaf een ander scherm: callback invullen met `navigate(Route.X)`; terug met `goBack`. Niet rechtstreeks `add`/`removeLastOrNull` op een stack. Bewuste uitzondering: `onCarCreated` vervangt `AddCar` door `EditCar`, zodat terug niet naar het lege formulier gaat.
5. Nieuwe tab-root: ook een waarde in `NavigationTab` (`ui/components/BottomNavigationBar.kt`) een entry in `tabStacks` en in `tabEntries`.

## Schermen
- Schermen kennen de back stack niet: ze krijgen callbacks (`onBack`, `onTabClick`, `onCarClick`, …) die `App.kt` invult.
- Bottom bar en titelbalk via `ScreenScaffold(title, selectedTab, onTabClick, onBack = …)` uit `ui/components/ScreenScaffold.kt`; het scherm geeft zelf zijn `selectedTab` op.
- Route-argumenten (bv. `carId`) gaan als parameter naar het scherm.
- ViewModel: `koinViewModel()` als laatste default-parameter van het scherm, niet in `entry<…>`; met argument `koinViewModel { parametersOf(carId) }`. Zie `koin.md` en `uistate.md`. `rememberViewModelStoreNavEntryDecorator()` koppelt de ViewModel aan de entry.
- `@Preview` op de stateless `<Naam>Content`, zonder Koin.
- Teksten via `stringResource(Res.string.x)`, in `composeResources/values/strings.xml` én `values-en/strings.xml`.
