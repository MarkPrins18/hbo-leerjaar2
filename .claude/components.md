# Voorbeelddata en invoervelden (app, `shared`)

## 1. Voorbeelddata (sample data)

- Alle voorbeelddata staat in `shared/src/sample/` (package `nl.carsharing.app.sample`): **één bestand per feature, één `internal object` per bestand**.
  - `SampleCars`: `yarisCar` (`contracts` `ICECar`, de bron van de Yaris), `yaris`, `tesla`, `nexo` (`CarDetail`), `yarisLocation` (`LocationResponse`), `yarisTerms` (`contracts` `RentalTerms`, de bron), `terms`, `teslaTerms` (`RentalTermsDetail`), `termsForm` (`RentalTermsForm`), `all` (`CarListItem`, zoeklijst), `myCars` (`MyCarItem`), `detailsForm` (`CarDetailsForm`), `importForm` (`CarImportForm`).
  - `SampleCarCosts`: `tco` (`TcoDetail`), `fuelCost` (`FuelCostDetail`), via de mappers uit een response.
  - `SampleSearch`: `lastSearch`.
  - `SampleAccount`: `account` (`AccountSummary`), `password` (voldoet aan alle regels), `registerForm`, `completeRegisterForm` (`RegisterForm`).
  - Nieuwe feature → nieuw bestand `Sample<Feature>.kt` met `object Sample<Feature>`.
- **Eén definitie per entiteit.** Een auto, kenteken of adres staat er één keer; afgeleide vormen (lijstitem, formulier, kosten) bouw je vanuit de bron, liefst met de echte mapper (`yarisCar.toCarDetail()`, `yarisCar.toCarDetailsForm(",")`, `yaris.licensePlate`). Alleen als een mapping meer dan een paar regels is: literal, maar verwijs naar gedeelde waarden.
- **Geen voorbeelddata** in `ui/models/` of in schermbestanden (`private val sampleX`). Previews gebruiken `SampleCars.yaris` enz.; een variant maak je met `.copy(...)` op een bestaand object, niet met een nieuwe kopie van dezelfde auto.
- `sample/` is voor **previews**. ViewModels halen data uit een repository (`api.md`, `uistate.md`); een ViewModel gebruikt `sample/` alleen zolang zijn feature nog niet is omgezet (`// TODO backend`). Alle car-ViewModels zijn omgezet.
- Preview-helpers die `PalettePreview` gebruikt: `<Naam>PreviewSingle(…, modifier: Modifier = Modifier)` tekent geen eigen telefoonkader; de aanroeper geeft het kader mee (`PalettePreview`, `PhonePreviewRow`). Helpers die alleen in het eigen bestand gebruikt worden zijn `private`.
- Meer telefoons naast elkaar in één preview: `PhonePreviewRow { phone -> XPreviewSingle(modifier = phone) … }` uit `ui/theme/PhonePreviewRow.kt`, met `@Preview(widthDp = 384 * aantal, heightDp = 824)`. Geen eigen `Row` of `.width(360.dp)`-kader per scherm; ook één telefoon gaat via `PhonePreviewRow` (`@Preview(widthDp = 384, …)`).
- Dialoog of sheet (`AppDialog`): het stateful Screen toont hem naast de `<Naam>Content`, niet via de Content (`MyCarsScreen`). Een dialoog is een eigen venster, dus de plek in de compositie maakt niet uit; de Content houdt zo alleen de parameters van de pagina zelf. Een preview tekent de inhoud (`…Content(…)` in `ColumnScope`) in `DialogPreviewFrame`, omdat een Dialog-venster niet in een preview verschijnt.
- Nederlandse domeinwaarden zoals kleur (`"Wit"`) of adres zijn **data** (zoals de server ze levert), geen UI-teksten: niet naar `strings.xml`.
- **String-keys:** `<scherm>_<wat>` voor tekst van één scherm; een tekst of formaat dat meer schermen delen krijgt een key zonder schermprefix en bestaat één keer: knoppen `common_ok`/`common_cancel`/`common_close`/`common_save`, statussen `status_*`, foutteksten `error_*` (`api.md` sectie 3), formaten `range` (`%1$s – %2$s`; zonder spaties `range_compact`, alleen voor de prijslegenda van de kaart), `coordinates`, `price_amount`, datums `weekdays`/`months`/`date_weekday`/`date_weekday_time` (`ui/util/Formatting.kt`). Eerst zoeken of de tekst al bestaat. Dezelfde tekst met een andere rol (tabnaam vs. schermtitel) mag een eigen key houden.

## 2. Invoervelden

Elk invoerveld loopt via `ui/components/CompactTextField.kt` (of een wrapper). Geen `TextField`/`OutlinedTextField` van Material.

| Component | Waarvoor | Placeholder |
|---|---|---|
| `CompactTextField` | Basisveld (BasicTextField, compacte rand) | ja, `placeholder: String = ""` |
| `TextFormRow` (`FormRow.kt`) | Label links + tekstveld; `number = true` → `NumberField` | ja, doorgegeven |
| `NumberField` (`FormRow.kt`) | Numeriek toetsenbord (Decimal) | ja, doorgegeven |
| `DateTimeField` | Datum/tijd via picker | vast: `date_time_placeholder` (formaat) |
| `TimeField` (`DateTimeField.kt`) | Alleen tijd via de M3-`TimePicker` (`LocalTime?`), met `onClear` | vast: `time_placeholder` (formaat) |
| `PasswordField` | Wachtwoord met oogje; tonen/verbergen houdt het veld zelf bij | **nee** |
| `DropdownField` | Keuzelijst (readOnly) | **nee** |

- **Placeholder** = grijze voorbeeldtekst (`onSurfaceVariant`), alleen zichtbaar zolang het veld leeg is; verdwijnt zodra je typt. Het is geen standaardwaarde: de state blijft `""`.
- Elk vrij tekst-/getalveld krijgt een placeholder. Waarde uit de wireframe (`diagrams/wireframes/Sxx_*.puml`); toont de wireframe een leeg veld, kies een realistisch voorbeeld (liefst gelijk aan de voorbeelddata).
- **Standaard per soort veld** (projectkeuze; altijd een voorbeeldwaarde, behalve bij pickers):
  | Soort | Placeholder | Voorbeeld (NL / EN) |
  |---|---|---|
  | Getal, bedrag | voorbeeldwaarde zonder eenheid (die staat in het label), decimaal met het teken van de taal | `45,00` / `45.00`, `15000` |
  | Tekst (merk, adres, omschrijving) | voorbeeldwaarde uit wireframe/voorbeelddata | `Toyota`, `Hoofdstraat 1, Breda`, `Kaart laadt niet bij Route` |
  | E-mailadres | voorbeeldadres | `jan@voorbeeld.nl` / `jan@example.com` |
  | Meerregelig (stappen) | genummerde voorbeeldregels met `\n` | `1. Rit gestart\n2. …` |
  | Datum/tijd, tijd (picker) | het formaat | `dd-mm-jjjj uu:mm`, `uu:mm` |
  | Wachtwoord, dropdown, chips | geen | |
- **Sleutel:** label-sleutel `x` → `x_placeholder` (bv. `form_brand` → `form_brand_placeholder`, `home_search_placeholder`). Twee velden onder één label: eigen sleutel per veld (`form_seats_placeholder`, `form_doors_placeholder`). Wisselt het label per type (aandrijving), dan staan label en placeholder als property op het enum, één bron per begrip (`DriveType.capacityLabel`/`capacityPlaceholder`; vanaf een `EnergyType` via `energy.drive`). Geen `when`-helpers in het scherm en geen keuze op een eenheid-tekst uit een response (`"kWh"`): de prijslabel op S13 is `energyType.drive.priceLabel`. Een enum uit `contracts` kan geen `StringResource` bevatten: zijn label is een extension in `ui/models/` (`VehicleType.label` in `CarForm.kt`).
- **`values/` vs `values-en/`:**
  - Taalonafhankelijk (kenteken `AB-123-C`, gehele getallen `2021`/`15000`, merk/model `Toyota`/`Yaris`, `1.5 Hybrid`) → **alleen** `values/strings.xml`.
  - Taalafhankelijk (decimaal `3,8` ↔ `3.8`, kleur `Wit` ↔ `White`, alles met woorden) → in **beide** `values/` en `values-en/`.
- Gebruik: `placeholder = stringResource(Res.string.x_placeholder)`.

### Veldfouten
De app controleert een formulier per veld met dezelfde grenzen als de server, zodat de gebruiker ziet wélk veld fout is in plaats van alleen `error_invalid_input` (400). Toegepast op elk formulier met invoer die de server controleert: AddCar, EditCar, RentalTerms, Register en het e-mailadres wijzigen in Account (projectkeuze).
- **Grenzen:** `ui/models/CarFormValidation.kt` is een kopie van `server/src/services/CarValidation.kt` (kenteken, lengtes, bouwjaar 1900 t/m volgend jaar, stoelen, deuren, gewicht, verbruik, CO2, wegenbelasting, capaciteit per aandrijving; huurprijs 0,01 t/m 999.999,99, locatie max. 255, tijdvenster beide of geen en eind na begin; e-mailpatroon en max. 255; wachtwoordregels `PasswordRequirement`). Wijzig je een grens op de server, wijzig hem dan hier ook. Niet in `contracts`: die bevat alleen `@Serializable` klassen (`CLAUDE.md`).
- **Formulier:** een `data class` met alleen invoervelden in `ui/models/` (`CarForm.kt`: auto's en `RentalTermsForm`; `AccountForm.kt`: login, registreren, de Account-dialogen), `@Serializable` als hij in de `SavedStateHandle` gaat (nooit met een wachtwoord). Mapping van/naar `contracts` in `CarMappers.kt`, getallen met `toDecimalOrNull()` en het decimaalteken via `parametersOf` (`koin.md` stap 5).
- **Model:** `FieldError` (`Required`, `NotANumber`, `Negative`, `LicensePlate`, `Email`, `TimeIncomplete`, `TimeOrder`, `TooLong(max)`, `OutOfRange(min, max)`); per formulier een `errors()` die een data class met een `FieldError?` per veld geeft (`CarImportErrors`, `CarDetailsErrors`, `RentalTermsErrors`, `EmailErrors`) met `none`. De UiState houdt `val errors = form.errors(…)` en `canSubmit`/`canSave` gebruikt `errors.none`.
- **Leeg:** een veld dat nog leeg is (nieuw formulier) is geen fout; de knop blijft uit via `isComplete`. Bij bewerken is een leeggemaakt veld `Required` als het een waarde had: de server kan een veld niet leegmaken.
- **Tonen** (compact, geen extra kader): `TextFormRow(…, error = errors.x?.text())` geeft het veld een rode rand (`isError` op `CompactTextField`/`NumberField`) en een korte regel eronder (`FieldErrorText`, bodySmall, `errorText`). Twee velden onder één label (stoelen/deuren): `isError` per veld, één `error` op de `FormRow`. Een veld zonder `TextFormRow`: `CompactTextField(isError = …)` + `FieldErrorText`. De tekst komt van `FieldError.text()` (`ui/util/Formatting.kt`); getallen met het decimaalteken van de taal.
- De serverfout (`submit`) blijft de vangnet-melding onder de knop.
- Wachtwoordregels tonen als `PasswordChecklist`, niet als veldfout; ze tellen mee in `isComplete`.
- Geen placeholder voor wachtwoorden en dropdowns.
- Eén keuze uit een paar opties als chips (aandrijving in AddCar, soort probleem in de meldingsdialoog van Account): `ChoiceChips(options, selected, onSelect) { label }` uit `Chip.kt`. Die geeft elke chip `selectable(role = Role.RadioButton)` in een `selectableGroup()`, zodat een schermlezer "keuzerondje, geselecteerd" zegt. Niet zelf `Chip` + `clickable`: dan mist de keuze-semantiek.

## 3. Auto-waarden tonen

- Verbruik en capaciteit met eenheid: `car.consumptionText()` (`null` zonder verbruik) en `car.capacityText()` uit `ui/util/Formatting.kt`. Niet zelf `energyType.consumptionUnit` + `formatDecimal` combineren.
- Laadscherm: `LoadingIndicator`, `LoadError(message, onRetry)` en per blok `LoadStateContent(state) { … }` uit `ui/components/LoadFeedback.kt`; actie-status: `SubmitFeedback(status)` uit `SubmitFeedback.kt` (`uistate.md`).

## 4. Nog te migreren

De schermen van teamgenoten die nog **eigen `private val sampleX`** of velden **zonder placeholder** hebben: geen meer (Account, Login, Register en RentalTerms zijn omgezet). Nieuwe schermen volgen dit document.
