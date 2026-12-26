# Navigatie (Navigation 3)

## Opbouw
- `shared/src/navigation/Routes.kt`: elke bestemming is een `@Serializable` `data object`/`data class` in `sealed interface Route : NavKey` (argument bv. `data class CarDetail(val carId: Int)`). `carSharingSavedStateConfig` (`subclassesOfSealed<Route>()`) registreert alle routes, zodat de stacks ook op iOS opgeslagen en hersteld worden.
- `shared/src/App.kt`: alle stacks, de navigatiefuncties, één `entryProvider { entry<Route.X> { … } }` en `NavDisplay(entries = …)`.

## Stacks
- `tabStacks: Map<NavigationTab, NavBackStack>`: per tab een eigen `rememberNavBackStack(carSharingSavedStateConfig, tab.root)`. Er is geen aparte login-stack: Login/Register komen bovenop de actieve stack.
- Actieve stack: `currentTab` (`rememberSaveable`) → `tabStacks.getValue(currentTab)`. `loggedIn` = `Session.token != null` (`collectAsStateWithLifecycle`), één bron van waarheid; bepaalt alleen of Login ertussen komt. Lambdas lezen `isLoggedIn()` (`session.token.value`).
- Elke stack wordt altijd gedecoreerd via `rememberStackEntries` (`rememberDecoratedNavEntries` met een eigen `rememberSaveableStateHolderNavEntryDecorator` + `rememberViewModelStoreNavEntryDecorator`), ook als hij niet zichtbaar is. `NavDisplay` krijgt: tab Search → Search-entries; andere tab → Search-entries + entries van die tab.
- Valkuil: `rememberViewModelStoreNavEntryDecorator()` maakt via `rememberViewModelStoreProvider` een provider met `currentCompositeKeyHashCode` als sleutel; gaat die groep uit de compositie, dan wist hij al zijn ViewModels. Roep `rememberStackEntries` dus altijd onvoorwaardelijk en in vaste volgorde aan, niet in een `if` of `key(...)`, anders verlies je ViewModels of krijg je nieuwe. Schermstate wissen gaat via een lege stack (zie *Gedrag*), niet via een `key(...)` om de decorators: die wist de state terwijl de entry nog in de exit-animatie staat.
- Waarom: geef je `NavDisplay` alleen de actieve `backStack`, dan zien de decorators de entries van de verlaten tab als gepopt en wissen ze `rememberSaveable`-state en ViewModels (getest op tablet: kenteken in AddCar, zoekterm op Zoeken en verwijderde auto op Mijn auto's waren weg na een tabwissel). Eigen decorators per stack: dezelfde route in twee stacks deelt geen state.

## Navigatiekaart (S00)
- Search (openbaar): `Search` (S01) → `CarDetail(carId)` (S02) → [Huren] `Reservation(carId)` (S03, login nodig).
- Rides (login): `Rides` = `MyReservationsScreen` (S06) → [Start rit]/banner [Bekijken] `ActiveRide` (S07).
- Account (login): `Account` = `AccountScreen` (S08): [Jouw auto's] → `MyCars` (S10) → `AddCar`/`EditCar(carId)` (S11), `RentalTerms(carId)` (S12, [Opslaan] = `goBack` naar S10), `CarCost(carId)` (S13); [Rittenhistorie] → `RideHistory` (S09); [Uitloggen] en S08a3 [Verwijderen] → `logout` (naar S01).
- Dialogen en bottom sheets (S03a, S07a/b, S08a/a1/a2/a3, S08b, S08c taal, S08d thema, S09a, S10a) zijn state in het scherm, geen routes.

## Gedrag
- Login (S00): Zoeken is openbaar. `navigateLoggedIn(route)` (bij [Huren]) en een tik op tab Ritten/Account zonder login zetten `Route.Login(redirect)` bovenop de actieve stack; `redirect` is de gewenste route of tab-root. Terug vanaf Login/Register = gewoon pop, dus terug naar waar je was, niet ingelogd.
- `onLoggedIn` (Login én Register, want registreren logt in): haalt Login/Register van de stack (terug komt dus niet meer op Login, en de decorators wissen hun state en ViewModels incl. wachtwoord), (het token staat dan al in `Session`, dus `loggedIn` is true) en gaat naar `redirect`: tab-root → `showTabRoot(tab)`, anders `navigate(redirect)` (Reservation op de Search-stack).
- Verlopen sessie (401, `Session.expire()`): `Route.Login(redirect = huidig scherm, expired = true)` komt bovenop de actieve stack, met de melding dat de sessie is verlopen. De schermen eronder blijven in hun stack (state en ViewModels blijven), maar gaan niet naar `NavDisplay`, zodat ook het teruggebaar ze niet toont. Zelfde gebruiker (`Session.userId` = `expiredUserId`) → terug op hetzelfde scherm; ViewModels die met het token laden herladen via `Session.nextLogins`. Andere gebruiker, of terug zonder in te loggen → `clearLoggedInScreens()`.
- Uitloggen (`logout`, S08 → S01): `Session.clear()` (token wissen, dus `loggedIn` false), Search terug naar zijn root, `clearLoggedInStacks()`.
- Niet ingelogd (na process death leest `Session` het bewaarde token en blijven de herstelde stacks staan; zonder leesbaar token geldt): een `LaunchedEffect(loggedIn)` roept `clearLoggedInScreens()` aan: `Reservation` van de Search-stack en `clearLoggedInStacks()`. Schermen die login vragen blijven zo nooit zonder token staan.
- `clearLoggedInStacks()` maakt de stacks van Rides en Account **leeg** en wisselt naar Search. `showTab(tab)` (tab-klik, `showTabRoot`) zet de root er pas weer op als de tab getoond wordt. Waarom leeg en niet terug naar de root: alleen een key die van de stack gaat telt voor `rememberDecoratedNavEntries` als pop; pas dan wissen de decorators `rememberSaveable`-state (scroll, open dialoog) en ViewModels, zodat de volgende gebruiker een vers scherm krijgt. De root laten staan of `clear()` + `add(root)` in één snapshot telt niet als pop: de oude state blijft. De pop volgt pas als de entry ook uit de compositie is (na de exit-animatie), dus geen root terugzetten in dezelfde frame.
- Search-root (zoekterm, filters) blijft bij uitloggen bewaard: openbaar scherm zonder accountgegevens, en hij staat in beeld na uitloggen. Schermen erboven (CarDetail, Reservation) gaan wel van de stack en worden dus gewist.
- Tab-klik (`onTabClick`): andere tab → `showTab(tab)` (root erop als de stack leeg is, `currentTab` wisselen); de stack van die tab blijft bewaard. Dezelfde tab nogmaals → terug naar de root van die tab.
- `navigate(route)`: voegt toe aan de actieve stack, niet als dezelfde route er al bovenop staat.
- `goBack`: pop; op de root van Rides/Account → naar de Search-tab.
- Cross-tab: `showTabRoot(tab)` zet de stack van `tab` terug naar de root en wisselt erheen. S03a [Naar mijn ritten] = `goBack()` (Reservation van de Search-stack af, Zoeken toont weer CarDetail) + `showTabRoot(Rides)`. S07b [Sluiten] = `showTabRoot(Rides)`.
- Systeem-terug op de root van Rides/Account: Search-entries liggen eronder, dus `NavDisplay` roept `onBack` (`goBack`) aan, die naar Search wisselt. Op de root van Search handelt `NavDisplay` niets af (app naar achtergrond).
- Entry-lambdas lezen de stack via `currentStack()`, omdat ze een recompositie kunnen overleven.

## Bron
De slides (`informatie/slides-p2.md`, Navigation 3, dia 11-24) behandelen alleen één back stack. Het patroon met een stack per tab, gedecoreerde entries per stack en Search onder de andere tabs komt uit android nav3-recipes `multiplestacks/` (`informatie/voorbeelden.md`). Waarom afgeweken: tabs onthouden waar je was, inclusief schermstate.
Login bovenop de stack met een doel-route (`Login(redirect)`, na inloggen Login eraf en door naar het doel) komt uit android nav3-recipes `conditional/`. Waarom: S00 maakt Zoeken openbaar en vraagt pas login bij [Huren] of tab Ritten/Account.

## Nieuw scherm toevoegen
1. Route in `Routes.kt`: `@Serializable data object X : Route` of `data class X(val carId: Int) : Route`. Het scherm komt op de stack van de tab waar je vandaan navigeert.
2. Scherm in `ui/screens/<Naam>Screen.kt` (zie *Schermen*).
3. In `App.kt`: `entry<Route.X> { route -> XScreen(carId = route.carId, onBack = goBack, onTabClick = onTabClick) }`.
4. Vanaf een ander scherm: callback invullen met `navigate(Route.X)`; terug met `goBack`. Niet rechtstreeks `add`/`removeLastOrNull` op een stack. Bewuste uitzondering: `onCarCreated` vervangt `AddCar` door `EditCar`, zodat terug niet naar het lege formulier gaat.
5. Nieuwe tab-root: ook een waarde in `NavigationTab` (`ui/components/BottomNavigationBar.kt`), in `NavigationTab.root` (`App.kt`), een entry in `tabStacks` en in `tabEntries`.
6. Login nodig: `navigateLoggedIn(Route.X)` in plaats van `navigate`.

## Schermen
- Schermen kennen de back stack niet: ze krijgen callbacks (`onBack`, `onTabClick`, `onCarClick`, …) die `App.kt` invult.
- Bottom bar en titelbalk via `ScreenScaffold(title, selectedTab, onTabClick, onBack = …)` uit `ui/components/ScreenScaffold.kt`; het scherm geeft zelf zijn `selectedTab` op.
- Route-argumenten (bv. `carId`) gaan als parameter naar het scherm.
- Zolang een scherm opslaat of verstuurt geeft het `busy = true` aan `ScreenScaffold`: terugpijl, onderbalk en systeem-terug (ook het teruggebaar) doen dan niets. Systeem-terug gaat in common code via `NavigationBackHandler` (`androidx.navigationevent.compose`, komt mee met `navigation3-ui`), alleen in de compositie zolang `busy`, zodat hij voorgaat op die van `NavDisplay`. Een verlopen sessie zet Login zelf op de stack en is dus niet geblokkeerd.
- Terug na opslaan (`onSaved = goBack`) laadt het vorige scherm niet opnieuw: zijn ViewModel leeft door. Verversen gaat via `CarRepository.carChanges` (`uistate.md` sectie 4), niet via navigatie-callbacks of resultaten tussen schermen.
- ViewModel: `koinViewModel()` als laatste default-parameter van het scherm, niet in `entry<…>`; met argument `koinViewModel { parametersOf(carId) }`. Zie `koin.md` en `uistate.md`. `rememberViewModelStoreNavEntryDecorator()` koppelt de ViewModel aan de entry.
- `@Preview` op de stateless `<Naam>Content`, zonder Koin.
- Teksten via `stringResource(Res.string.x)`, in `composeResources/values/strings.xml` én `values-en/strings.xml`.
