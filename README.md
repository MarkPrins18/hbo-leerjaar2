# Kotlin KTOR

![Tests](https://github.com/MarkPrins18/hbo-leerjaar2/actions/workflows/test.yml/badge.svg?branch=main)

This project was created using the [Ktor Project Generator](https://start.ktor.io).

Here are some useful links to get you started:

* [Ktor Documentation](https://ktor.io/docs/home.html)
* [Ktor GitHub page](https://github.com/ktorio/ktor)
* [Ktor Slack chat](https://app.slack.com/client/T09229ZC6/C0A974TJ9). [Request an invite](https://surveys.jetbrains.com/s3/kotlin-slack-sign-up).

## Features

Here's a list of features included in this project:

| Name                                                                                  | Description                                                                        |
|---------------------------------------------------------------------------------------|------------------------------------------------------------------------------------|
| [Content Negotiation](https://start.ktor.io/p/io.ktor/server-content-negotiation)     | Provides automatic content conversion according to Content-Type and Accept headers |
| [kotlinx.serialization](https://start.ktor.io/p/io.ktor/server-kotlinx-serialization) | Handles JSON serialization using kotlinx.serialization library                     |
| [Exposed](https://start.ktor.io/p/org.jetbrains/server-exposed)                       | Adds Exposed database to your application                                          |
| [Status Pages](https://start.ktor.io/p/io.ktor/server-status-pages)                   | Provides exception handling for routes                                             |
| [JWT Authentication](https://start.ktor.io/p/io.ktor/server-auth-jwt)                 | Handles JSON Web Token (JWT) bearer authentication                                 |

## Modules

| Module       | Type        | Description                                                          |
|--------------|-------------|----------------------------------------------------------------------|
| `server`     | JVM (Ktor)  | The Web API: routes, services, repositories and database             |
| `contracts`  | KMP library | `@Serializable` contract classes (models, requests, responses)       |
| `shared`     | KMP library | Compose Multiplatform UI (Android and iOS)                           |
| `androidApp` | Android app | Android app (`nl.carsharing.app`) that starts `shared`               |
| `iosApp`     | iOS app     | iOS app that starts `shared`; can only be built on macOS with Xcode  |

## Android SDK

`shared` and `androidApp` need an Android SDK. Amper downloads missing SDK parts (build tools, platform) itself during
the first build; that build therefore takes longer and needs internet. This has not been verified on a machine without
any Android SDK (tested with an existing Android Studio SDK with accepted licenses in `%LOCALAPPDATA%\Android\Sdk`).
If the build fails there: install the SDK through Android Studio or accept the licenses with `sdkmanager --licenses`.
Whether this works on Linux is confirmed by the CI (ubuntu) on its first run.
Team agreement: everyone must be able to build the Android modules before anything is merged.

## Building & Running

To build or run the project, use one of the following tasks:

| Task             | Description       |
|------------------|-------------------|
| `./kotlin test`  | Run the tests     |
| `./kotlin build` | Build the project |
| `./kotlin run`   | Run the server    |

On Windows use `.\kotlin.bat` instead of `./kotlin`.

The server needs the environment variable `JWT_SECRET` (at least 32 characters) and refuses to start without it.
The tests use their own secret, so `./kotlin test` works without it.

```
export JWT_SECRET="<random string of at least 32 characters>"   # Windows PowerShell: $env:JWT_SECRET = "..."
./kotlin run
```

The external APIs use two optional environment variables:

| Variable         | Used for                                                              | Without it                                                       |
|------------------|-----------------------------------------------------------------------|------------------------------------------------------------------|
| `RDW_APP_TOKEN`  | RDW open data API, for `POST /cars/import`                            | Importing still works, but the RDW applies stricter rate limits  |
| `GEMINI_API_KEY` | Gemini API, fills in missing road tax and consumption for `/cost-data`, `/fuel-cost` and `/tco` | Those endpoints return 502 when Gemini is needed |

If the server starts successfully, you'll see the following output:

```
2024-12-04 14:32:45.584 [main] INFO  Application - Application started in 0.303 seconds.
2024-12-04 14:32:45.682 [main] INFO  Application - Responding at http://0.0.0.0:8080
```

The API documentation (Swagger UI) is available at `http://localhost:8080/swagger`.

After a build the debug APK of the Android app is at
`build/tasks/_androidApp_buildAndroidDebug/gradle-project-debug.apk`.

The database is reset and seeded again on **every server start**: accounts, cars, reservations and rides you added are
gone after a restart.

## App and local server

The server listens locally on `http://0.0.0.0:8080`. By default the app talks to `http://localhost:8080`
(`DEFAULT_BASE_URL` in `shared/src/api/ApiClient.kt`). On Android (emulator and tablet over USB)
`adb reverse tcp:8080 tcp:8080` forwards that to your PC: run `scripts\android-device.bat` (macOS/Linux:
`scripts/android-device.sh`) after every time you connect the device. The iOS simulator reaches `localhost` directly.

- Unencrypted HTTP is only allowed for `localhost` and `10.0.2.2`
  (`androidApp/res/xml/network_security_config.xml`).
- For an online backend (Render): put the https URL in `DEFAULT_BASE_URL`; `adb reverse` is then not needed.
- Steps for testing on a device: `.claude/device-testing.md` (Dutch).

## Using the app

1. **Start the server**: set `JWT_SECRET` and run `./kotlin run` (see above). Then start the Android app and, on a
   device or emulator, run the `adb reverse` script.
2. **Log in**: open the *Account* tab (or *Rides*) and log in with a test account, or register a new one.
3. **Search**: the *Search* tab shows the cars as a list or on a map, without logging in. Filter on price, distance and
   period, and tap a car for its details. Distance uses GPS when you allow it.
4. **Reserve**: in the car details tap *Rent*, choose a start and end time and tap *Confirm reservation*. The start must
   be in the future, a reservation lasts at most 30 days and you cannot rent your own car.
5. **Drive a ride**: open the *Rides* tab. *Start ride* only works during the reserved period, so for a demo reserve a
   start a few minutes from now and wait until it has passed. Keep the ride screen open while driving and tap
   *Finish ride* when you are done. A calm ride earns bonus points.
6. **Add your own car**: *Account* > *My cars* > *+ Add car* and enter a Dutch license plate (the data comes from the
   RDW, so this needs internet). Then add photos and set the location under *Edit* (renters only see the car once it has
   a location) and set the price and pick-up details under *Terms*. *Costs* shows the running costs (may need
   `GEMINI_API_KEY`).

## Test accounts

All seed accounts (`server/resources/data/seed/users.sql`) have the password `Welkom123!`.

| E-mail                  | Seeded cars |
|-------------------------|-------------|
| `eigenaar1@carshare.nl` | 3           |
| `eigenaar2@carshare.nl` | 3           |
| `eigenaar3@carshare.nl` | 2           |
| `eigenaar4@carshare.nl` | none        |

Every account can both rent and rent out.
