# TODO

- **Accountacties zonder backend**: e-mailadres wijzigen, wachtwoord wijzigen, probleem melden en account verwijderen hebben nog geen endpoint (`// TODO backend` in `AccountViewModel`); "account verwijderen" logt alleen uit. Endpoints bouwen of de knoppen verbergen.
- **Thema en taal onbereikbaar als het account niet laadt**: het foutscherm van `AccountScreen` toont alleen opnieuw proberen en uitloggen.
- **Kaart en locatie op iOS (op een Mac, na de eerste build)**: in de Info.plist die Amper voor `iosApp` gebruikt (locatie controleren na de eerste build op de Mac) de sleutel `NSLocationWhenInUseUsageDescription` toevoegen (bv. "We gebruiken je locatie om auto's bij jou in de buurt en de afstand te tonen."); in Xcode *Other Linker Flags* `-l"c++" -lz -framework CoreFoundation -framework CoreGraphics -framework CoreText -framework Foundation -framework ImageIO -framework Metal -framework QuartzCore` en deployment target iOS 15.5 (zie `OTHER_LDFLAGS` in `iosApp/module.xcodeproj/project.pbxproj` van de docentdemo `demo-maplibre-compose`, en `voorbeelden.md` → *Kaart en locatie*). Daarna kaart, clusters en de locatievraag (S01a) testen.
- **Kaart (S01 variant B) testen op een toestel**: tegels laden, clusters, tik op stip/cluster, locatievraag S01a (Doorgaan/Niet nu/weigeren, en na herstart niet opnieuw), systeemvraag wegtikken (buiten het venster), "Alleen deze keer" laten verlopen en daarna [Mijn locatie] (moet opnieuw vragen, geen S01b), twee keer weigeren → S01b → Instellingen → terug met toestemming (stip, opnieuw zoeken), GPS uit, eigen stip, opnieuw zoeken na de eerste GPS-positie. De Vulkan-runtime werkt niet op een 32-bits x86-emulator.
- **Testen op een toestel na de update naar Toolchain 0.15.0**: tijdkiezer (`DateTimeField.kt`), tekstvelden en de taalkeuze op het accountscherm (`LocalLocale` in `App.kt`). iOS bouwen op een Mac.

## Mogelijke verbeterpunten

- `RideRepository.rideChanges` en `ReservationRepository.reservationChanges` kunnen `SharedFlow<Unit>` worden: geen collector gebruikt het id.
- `LastSearchDao.getLastSearch()` geeft een `Flow`, maar de enige aanroeper doet `.first()`: een gewone `suspend fun` is genoeg.
