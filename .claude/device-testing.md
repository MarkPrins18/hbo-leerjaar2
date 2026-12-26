# Testen op een toestel (tablet / emulator)

De app praat met `DEFAULT_BASE_URL` in `shared/src/api/ApiClient.kt` (nu `LOCAL_BASE_URL` = `http://localhost:8080`). Op Android stuurt `adb reverse` localhost:8080 van het toestel door naar de pc: werkt voor emulator én tablet via USB, zonder firewallwijziging. De iOS-simulator bereikt `localhost` direct.

## Stappen
1. **Server starten** (eigen terminal, blijft draaien): `.\kotlin.bat run -m server` (macOS/Linux: `./kotlin run -m server`).
   - Verplicht: omgevingsvariabele `JWT_SECRET` (minstens 32 tekens), anders start de server niet. `DB_PASSWORD` moet gelijk zijn aan het wachtwoord waarmee het H2-bestand is aangemaakt.
   - Optioneel: `RDW_APP_TOKEN` (RDW-import), `GEMINI_API_KEY` (`/cost-data`, `/fuel-cost`, `/tco`). Zie README.
   - **Waar de waarden staan:** in de IntelliJ-runconfiguratie `server` (type Amper.Run), in `.idea/workspace.xml` onder `RunManager` → `<configuration name="server">` → `<envs>`. Nu staan daar `DB_PASSWORD`, `GEMINI_API_KEY` en `RDW_APP_TOKEN`; `JWT_SECRET` staat er niet. `.idea/` staat in `.gitignore` en wordt niet getrackt.
   - **Alleen lezen. Nooit wijzigen, nooit tonen, loggen of naar een ander bestand kopiëren; alleen als omgevingsvariabele aan het serverproces meegeven.** Ook niet in rapporten, commits of commandoregels met de waarde erin.
   - Agent (PowerShell, alles in één commando want de shell-state blijft niet bewaard; met `run_in_background`):
     ```powershell
     [xml]$ws = Get-Content .idea\workspace.xml -Raw
     $server = $ws.project.component | Where-Object name -eq 'RunManager' | ForEach-Object { $_.configuration } | Where-Object name -eq 'server'
     foreach ($e in $server.envs.env) { Set-Item -Path "env:$($e.name)" -Value $e.value }
     if (-not $env:JWT_SECRET) { $env:JWT_SECRET = -join ((48..57) + (65..90) + (97..122) | Get-Random -Count 48 | ForEach-Object { [char]$_ }) }
     .\kotlin.bat run -m server
     ```
     Zet alleen de omgeving van dit proces; er wordt niets getoond of weggeschreven. Een `Write-Output`/`echo` van `$env:...` of `$e.value` is verboden.
   - Ontbreekt een variabele: `JWT_SECRET` → tijdelijke willekeurige waarde alleen voor dat proces (regel hierboven; tokens zijn na een herstart ongeldig, dus opnieuw inloggen) en meld dat aan de gebruiker. `DB_PASSWORD` → niet raden; stoppen en het de gebruiker vragen. Optionele variabelen → weglaten en melden welke functies dan niet werken. Nooit zelf iets in de runconfiguratie of `.idea/` zetten.
   - Check: `http://localhost:8080/swagger` op de pc.
   - **Na een build herstarten:** heeft `.\kotlin.bat build` wijzigingen in `server` of `contracts`, herstart dan de draaiende server (of stop hem vóór het bouwen). De build overschrijft de jars (`build/tasks/_server_jarJvm/server-jvm.jar`, `_contracts_jarJvm/contracts-jvm.jar`) onder het draaiende proces. Herkenning: `NoClassDefFoundError`/`ClassNotFoundException` op bv. `services.CarService$getCarsByOwner$1` in de serverlog; de app krijgt een algemene 500 ("Er ging iets mis op de server") terwijl al geladen endpoints wel werken.
2. **Tablet aansluiten**: Ontwikkelaarsopties → USB-foutopsporing aan, USB-kabel erin, op de tablet "USB-foutopsporing toestaan" bevestigen.
3. **Poort doorsturen**: `scripts\android-device.bat` (macOS/Linux: `sh scripts/android-device.sh`). Toont `adb devices` en zet `adb reverse tcp:8080 tcp:8080` op elk verbonden toestel; met een serial als argument alleen op dat toestel. **Opnieuw draaien na elke keer aansluiten** of na herstart van emulator/adb. `unauthorized` = toestemming op het toestel nog niet bevestigd.
4. **App installeren en starten**: `.\kotlin.bat run -m androidApp -d <serial>` (serial uit `adb devices`).
   - Zonder `-d` neemt Amper het **eerste** toestel uit `adb devices` dat de `minSdk` aankan (tablet of emulator, volgorde niet gegarandeerd). Is er geen, dan maakt/start Amper een eigen emulator (AVD). Met tablet én emulator aangesloten dus altijd `-d` meegeven.
   - Met `-d` moet de serial exact kloppen, anders een foutmelding.
5. **Testen** met `adb -s <serial>` (adb staat in `%LOCALAPPDATA%\Android\Sdk\platform-tools` als het niet in PATH staat):
   - Invoer: `adb -s <serial> shell input tap <x> <y>`, `... input text "tekst"`, `... input keyevent KEYCODE_BACK`.
   - Schermstructuur: `adb -s <serial> shell uiautomator dump /sdcard/ui.xml` en `adb -s <serial> pull /sdcard/ui.xml` (bevat teksten en `bounds` voor de tap-coördinaten).
   - Screenshot: `adb -s <serial> exec-out screencap -p > screen.png` (in PowerShell via `cmd /c "adb ... > screen.png"`, anders raakt de PNG beschadigd).
   - Scherm draaien: `adb -s <serial> shell cmd window user-rotation lock 1` (liggend) of `lock 0` (staand, natuurlijke stand); terugzetten met `... user-rotation free`. Zet de stand vast tijdens een test, anders draait de sensor hem terug. `settings put system user_rotation` werkt op de tablet (OnePlus OPD2481) niet.
   - App-data wissen: `adb shell pm clear nl.carsharing.app` geeft een `SecurityException`. Wel: eerst `adb -s <serial> shell am force-stop nl.carsharing.app`, dan `adb -s <serial> shell run-as nl.carsharing.app rm -f shared_prefs/nl.carsharing.app_preferences.xml databases/carsharing.db databases/carsharing.db-shm databases/carsharing.db-wal databases/carsharing.db.lck` (glob werkt niet via `run-as`, bestanden expliciet noemen). Wist thema/taal en de login (multiplatform-settings) en de laatste zoekopdracht (Room).
   - Herstart-test: `am force-stop nl.carsharing.app` en opnieuw starten. Thema/taal, laatste zoekopdracht en de login blijven (het token is na 60 minuten verlopen; een herstarte server geeft ook 401).
   - Opruimen: `adb -s <serial> reverse --remove-all`.

## Render (online backend)
Vul bij deployen de https-URL van Render in bij `DEFAULT_BASE_URL` in `ApiClient.kt`. Dan zijn `adb reverse` en de lokale server niet nodig, en geldt de cleartext-uitzondering (`androidApp/res/xml/network_security_config.xml`, alleen `localhost`/`10.0.2.2`) niet.

## Valkuilen emulator
- **Install hangt** (`ddmlib.ShellCommandUnresponsiveException` na ~5 min): de AVD (bv. `Pixel_8`) is gestart vanaf een verouderde quickboot-snapshot (`~/.android/avd/Pixel_8.avd/snapshots/default_boot`); system_server/zygote hangen en `pm install` reageert niet. Oplossing: cold boot met `%LOCALAPPDATA%\Android\Sdk\emulator\emulator.exe -avd Pixel_8 -no-snapshot-load` (of Device Manager → "Cold Boot Now"). Zonder `-no-snapshot-save` wordt daarbij een verse snapshot bewaard. Daarna `scripts\android-device.bat` en `.\kotlin.bat run -m androidApp -d emulator-5554`.
- **Tijden:** cold boot ~3,5 min; eerste run ~7 min, volgende runs ~70 s.
- **Groot image:** alleen zonder `-d` en zonder draaiend toestel maakt Amper zelf een AVD en pakt een API 37-image (~5,6 GB) uit zonder voortgangsmelding. Niet afbreken. Met `-d` gebeurt dit niet.
