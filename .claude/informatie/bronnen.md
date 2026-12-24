# Bronnen

## Foto's maken en uploaden

Onderzocht op 2026-12-20. Alle pagina's zijn die dag opgehaald; citaten zijn letterlijk (Engels) en kort. Waar een bron iets *niet* zegt, staat dat er ook bij.

### Google (Android Developers)

1. **Camera intents** – https://developer.android.com/media/camera/camera-intents (opgehaald 2026-12-20)
   "To perform basic camera actions like capturing a photo or video using the device's default camera application, you don't need to integrate with a Camera library. Instead, use an `Intent`." En: "For basic camera actions, use an `Intent`. Otherwise, it is recommended to use the Camera2 and CameraX libraries for anything more complex than basic image or video capture."

2. **Choose a camera library** – https://developer.android.com/media/camera/choose-camera-library (opgehaald 2026-12-20)
   Opent met een verwijzing terug naar camera intents voor "basic camera actions". Daarna: "For most developers, CameraX is recommended." CameraX is dus het advies als je zelf een camera-UI bouwt, niet voor simpel een foto maken.

3. **Minimize your permission requests** – https://developer.android.com/privacy-and-security/minimize-permission-requests (opgehaald 2026-12-20)
   Onder "Take a photo": "In this situation, don't declare the `CAMERA` permission. Instead, invoke the `ACTION_IMAGE_CAPTURE` intent action." Met de waarschuwing dat je een `SecurityException` krijgt als je `CAMERA` wél declareert en die niet is toegekend.

4. **MediaStore.ACTION_IMAGE_CAPTURE** (API-referentie) – https://developer.android.com/reference/android/provider/MediaStore#ACTION_IMAGE_CAPTURE (opgehaald 2026-12-20)
   Zonder `EXTRA_OUTPUT` komt er "a small sized image" terug als Bitmap; "If the EXTRA_OUTPUT is present, then the full-sized image will be written to the Uri value of EXTRA_OUTPUT."

5. **ActivityResultContracts.TakePicture** (API-referentie) – https://developer.android.com/reference/androidx/activity/result/contract/ActivityResultContracts.TakePicture (opgehaald 2026-12-20)
   "An `ActivityResultContract` to take a picture saving it into the provided content-`Uri`. Returns `true` if the image was saved into the given `Uri`." Je moet zelf een content-Uri aanleveren (dus een `FileProvider`).

6. **Get a result from an activity** – https://developer.android.com/training/basics/intents/result (opgehaald 2026-12-20)
   "Google strongly recommends using the Activity Result APIs" i.p.v. `startActivityForResult()`. Ook: bij "memory-intensive operations such as camera usage" wordt je proces "almost certain" afgebroken, dus extra state zelf bewaren.

7. **Compose and other libraries – Activity Result** – https://developer.android.com/develop/ui/compose/libraries (opgehaald 2026-12-20)
   "The `rememberLauncherForActivityResult()` API allows you to get a result from an activity in your composable." Het voorbeeld laadt de gekozen foto met Coil. Waarschuwing: alleen `launch()` aanroepen vanuit een gebruikersactie (bijv. `onClick`) of een effect.

8. **Setting up file sharing (FileProvider)** – https://developer.android.com/training/secure-file-sharing/setup-sharing (opgehaald 2026-12-20)
   Een `FileProvider` heeft een `<provider>`-entry in het manifest en een XML-bestand met mappen nodig (`res/xml/...`). "The XML file is the only way you can specify the directories you want to share."

9. **Photo picker** – https://developer.android.com/training/data-storage/shared/photopicker (opgehaald 2026-12-20)
   "a browsable interface that presents users with their media library". De pagina noemt alleen kiezen uit de bibliotheek, geen nieuwe foto maken. Niet geschikt om een foto te maken.

10. **Loading images (Compose)** – https://developer.android.com/develop/ui/compose/graphics/images/loading (opgehaald 2026-12-20)
    "To load an image from the internet, there are several third-party libraries available". Het codevoorbeeld gebruikt Coil (`AsyncImage`); Coil en Glide staan erbij genoemd.

11. **Optimizing performance for images (Compose)** – https://developer.android.com/develop/ui/compose/graphics/images/optimization (opgehaald 2026-12-20)
    "use an image loading library such as Coil (for Kotlin-first and Compose projects) or Glide". Ook: "Prefer server-side resizing" en geef composables een vaste grootte, zodat de loader kan downsamplen.

12. **Loading large bitmaps efficiently** – https://developer.android.com/topic/performance/graphics/load-bitmap (opgehaald 2026-12-20)
    "To load UI images, use an image-loading library such as Coil or Glide instead of manual bitmap decoding." Wie zelf decodeert: `ImageDecoder` (API 28+) met `setTargetSize`, of op lagere API's `BitmapFactory` met `inJustDecodeBounds` + `inSampleSize`.

13. **Bitmap.compress** (API-referentie) – https://developer.android.com/reference/android/graphics/Bitmap (opgehaald 2026-12-20)
    "Write a compressed version of the bitmap to the specified outputstream." `quality`: "Hint to the compressor, 0-100."

14. **ImageDecoder** (API-referentie) – https://developer.android.com/reference/android/graphics/ImageDecoder (opgehaald 2026-12-20)
    "Added in API level 28". Decodeert JPEG/PNG/WEBP/HEIF naar Bitmap; `setTargetSize`/`setTargetSampleSize` voor kleiner decoderen. De pagina zegt **niets** over EXIF-oriëntatie.

15. **ExifInterface (AndroidX)** – https://developer.android.com/reference/androidx/exifinterface/media/ExifInterface (opgehaald 2026-12-20)
    "a class for reading and writing Exif tags". Heeft `TAG_ORIENTATION` en `getRotationDegrees()` ("Returns the rotation degrees for the current image orientation").

16. **Introducing the ExifInterface Support Library** (Android Developers Blog, 2016) – https://android-developers.googleblog.com/2016/12/introducing-the-exifinterface-support-library.html (via zoekresultaat, 2026-12-20)
    Uitleg van Google hoe je de oriëntatie uit EXIF leest en omzet naar 90/180/270 graden. Gebruikt een oude artifact-naam (`com.android.support`); de huidige is `androidx.exifinterface`.

### JetBrains (Kotlin Multiplatform / Compose Multiplatform)

17. **Use platform-specific APIs** – https://kotlinlang.org/docs/multiplatform/multiplatform-connect-to-apis.html (opgehaald 2026-12-20)
    "Before writing code that uses a platform-specific API, check whether you can use a multiplatform library instead." Alternatieven: expect/actual ("most useful for simple cases"), of een interface in common code met de implementatie via "Different entry points" ("If you control the entry points, you can construct implementations of each platform artifact without using expected and actual declarations") of via DI (Koin). Over camera zegt de pagina niets.

18. **klibs.io – FAQ** – https://klibs.io/faq (opgehaald 2026-12-20)
    Beheerd door "the Kotlin Websites team at JetBrains", maar beschrijft zichzelf als "a search platform and catalog" en "only a discovery tool". Volgens de pagina betekent een vermelding dus geen aanbeveling. De ranking telt "popularity" mee.

19. **Kotlin/KMP-App-Template** (officieel JetBrains-template) – https://github.com/Kotlin/KMP-App-Template (opgehaald 2026-12-20)
    Gebruikt Ktor "for networking", Coil "for image loading", Koin "for dependency injection", maar zegt erbij dat dit geen "strong recommendation for these specific libraries over the available alternatives" is.

20. **Integration with the UIKit framework** – https://kotlinlang.org/docs/multiplatform/compose-uikit-integration.html (opgehaald 2026-12-20)
    Camerapreview op iOS met `AVCaptureSession` in een `UIKitView`, plus een voorbeeld dat een foto maakt (`AVCapturePhotoOutput`). Waarschuwing: zonder `NSCameraUsageDescription` in `Info.plist` crasht de app. Een algemene camera-aanpak voor Compose Multiplatform raadt de pagina niet aan.

21. **compose-multiplatform/examples/imageviewer – PlatformCamera.android.kt** – https://github.com/JetBrains/compose-multiplatform/blob/master/examples/imageviewer/shared/src/androidMain/kotlin/example/imageviewer/view/PlatformCamera.android.kt (opgehaald 2026-12-20)
    JetBrains' eigen voorbeeldapp gebruikt op Android CameraX + Accompanist Permissions (`CAMERA` + locatie), ±275 regels, in `androidMain` (expect/actual). Op iOS gebruikt de app AVFoundation (zie bron 20).

22. **Integration with SwiftUI** – https://kotlinlang.org/docs/multiplatform/compose-swiftui-integration.html (opgehaald 2026-12-20)
    Laat zien hoe je platformcode als parameter aan het Kotlin-entrypoint meegeeft ("add an argument to your entry point function"). Dit is hetzelfde patroon als `PlatformSettings` → `App()`.

### Apple

23. **UIImagePickerController** – https://developer.apple.com/documentation/uikit/uiimagepickercontroller (opgehaald 2026-12-20 via de JSON-variant, de HTML-pagina gaf een verbindingsfout)
    "A view controller that manages the system interfaces for taking pictures, recording movies, and choosing items from the user's media library." "A sourceType of camera provides a user interface for taking a new picture". Voor een volledig eigen camera: "To perform fully customized image or movie capture, instead use the AVFoundation framework".

24. **PHPickerViewController** – https://developer.apple.com/documentation/photosui/phpickerviewcontroller (opgehaald 2026-12-20 via JSON)
    "A view controller that provides the user interface for choosing assets from the photo library." Alleen kiezen uit de bibliotheek, geen camera. Het is "an alternative to UIImagePickerController" voor de bibliotheek.

25. **NSCameraUsageDescription** – https://developer.apple.com/documentation/bundleresources/information-property-list/nscamerausagedescription (opgehaald 2026-12-20 via JSON)
    "This key is required if your app uses APIs that access the device's camera."

26. **Requesting authorization to capture and save media** – https://developer.apple.com/documentation/avfoundation/requesting-authorization-to-capture-and-save-media (opgehaald 2026-12-20 via JSON)
    "the user must explicitly grant permission for each app to access the camera"; het systeem toont de toestemmingsvraag zelf met jouw tekst uit `Info.plist`.

27. **UIImage.jpegData(compressionQuality:)** – https://developer.apple.com/documentation/uikit/uiimage/jpegdata(compressionquality:) (opgehaald 2026-12-20 via JSON)
    "Returns a data object that contains the image in JPEG format." Kwaliteit 0.0 = "maximum compression (or lowest quality)", 1.0 = "least compression (or best quality)".

### Ktor

28. **Making requests – Upload a file** – https://ktor.io/docs/client-requests.html (opgehaald 2026-12-20)
    Twee manieren: `submitFormWithBinaryData()` met `formData { append(name, bytes, Headers.build { ContentType; ContentDisposition filename }) }`. Volgens de pagina is dat "suitable for simple use cases where the file content is small enough" om in het geheugen te lezen. Of `MultiPartFormDataContent` met streaming en `onUpload` voor voortgang.

### Coil

29. **Coil – Compose** – https://coil-kt.github.io/coil/compose/ (opgehaald 2026-12-20)
    `AsyncImage` wordt voor de meeste gevallen aangeraden en laadt het plaatje op de grootte van de composable. Over `SubcomposeAsyncImage`: "Subcomposition is slower than regular composition", dus minder geschikt voor lazy lists.

30. **Coil – Network images** – https://coil-kt.github.io/coil/network/ (opgehaald 2026-12-20)
    Artifact `io.coil-kt.coil3:coil-network-ktor3`; "If you depend on `coil-network-ktor2` or `coil-network-ktor3`, add a Ktor engine for each platform."

31. **Coil – Getting started** – https://coil-kt.github.io/coil/getting_started/ (opgehaald 2026-12-20)
    Basis: `coil-compose` plus een netwerk-artifact. Voor iOS verwijst de pagina naar de Ktor-engines (OkHttp werkt alleen op Android/JVM).

32. **Coil-broncode – ExifOrientationStrategy (Android)** – https://raw.githubusercontent.com/coil-kt/coil/main/coil-core/src/androidMain/kotlin/coil3/decode/ExifOrientationStrategy.kt (opgehaald 2026-12-20)
    Standaard is `RESPECT_PERFORMANCE`: "Respect the EXIF orientation flag only for image formats that won't negatively affect performance". De code noemt JPEG, WebP, HEIC en HEIF. Dit staat alleen in `androidMain`; voor iOS staat er niets.

### Overig, niet officieel (alleen context, niet gebruikt voor de keuze)

33. **Zoekresultaten kotlinlang Slack / Medium / dev.to over KMP-cameralibraries** (zoekopdracht "compose multiplatform camera", 2026-12-20)
    Diverse community-libraries (camposer, KaptureX, tech.kotlinlang/camera) en blogposts met expect/actual. Geen enkele daarvan wordt door JetBrains of Google aanbevolen; ze staan alleen in de klibs.io-catalogus.

34. **Apple Developer Forums thread 702859 "PHPicker capture photos"** – https://developer.apple.com/forums/thread/702859 (alleen het zoekresultaat gezien, 2026-12-20)
    Een forumantwoord zegt dat het camera-deel van `UIImagePickerController` niet verouderd is. Dit is geen officiële documentatie.

### Conclusie

| Beslissing | Waarom | Bronnen |
|---|---|---|
| **Foto maken op Android met de camera-app van het toestel** (`rememberLauncherForActivityResult(TakePicture())` + `FileProvider`), niet met CameraX | Google: voor een simpele foto een intent, CameraX pas voor meer dan "basic capture" | 1, 2, 5, 6, 7, 8 |
| ~~Géén `CAMERA`-permissie op Android~~ (vervangen, zie hieronder) | Google raadt het expliciet af bij de camera-intent; met de permissie in het manifest maar niet toegekend krijg je zelfs een `SecurityException` | 3, 4 |
| **`CAMERA` wél declareren en bij de tik vragen** (runtime-permission-workflow uit de slides, Les 13, AIP dia 25) | Besluit gebruiker: de permissie-workflow moet zichtbaar zijn (sensoreis). Strikt nodig is hij niet voor de camera-intent (Google, bron 3). Door de `SecurityException` (bron 3) opent de camera pas na toestemming; bij weigering een melding met [Instellingen], het formulier werkt door | 3, slides-p2.md Les 13 |
| **Geen photo picker** voor maken | Photo picker en PHPicker kiezen alleen uit de bibliotheek | 9, 24 |
| **iOS: `UIImagePickerController` met `sourceType = camera`**, niet AVFoundation | Apple: picker voor "taking pictures"; AVFoundation alleen voor "fully customized" | 23 |
| **iOS: `NSCameraUsageDescription` in Info.plist** | Verplicht, anders crasht de app | 20, 25, 26 |
| **Platformcode in `androidApp`/`iosApp`, aan `App()` meegegeven via `PlatformSettings`** (geen expect/actual) | JetBrains noemt "different entry points" als officiële variant naast expect/actual en DI; dat is precies onze projectregel | 17, 22 |
| **Geen third-party camera-library** | JetBrains zegt "check a multiplatform library first", maar noemt er geen. klibs.io is "only a discovery tool" en geen aanbeveling. JetBrains' eigen voorbeeld gebruikt platform-API's (CameraX/AVFoundation) | 17, 18, 20, 21 |
| **Verkleinen + JPEG vóór upload** (Android: decoderen met sample size → `Bitmap.compress(JPEG, q)`; iOS: `jpegData(compressionQuality:)`) | Server accepteert alleen JPEG ≤ 5 MB; dit zijn de standaard-API's van het platform | 12, 13, 14, 27 |
| **EXIF-rotatie op Android zelf toepassen als je hercomprimeert** | `Bitmap.compress` schrijft opnieuw. ImageDecoder-docs zeggen niets over EXIF, dus via `ExifInterface.getRotationDegrees()` | 13, 14, 15, 16 |
| **Upload met Ktor `submitFormWithBinaryData`**, veld `photo`, `image/jpeg` | Officiële Ktor-manier voor kleine bestanden in het geheugen | 28 |
| **Tonen met Coil 3 `AsyncImage` + `coil-network-ktor3`** (niet `SubcomposeAsyncImage` in lijsten) | Google noemt Coil als eerste voor Compose. JetBrains' template gebruikt het. De slides behandelen Coil. Coil zelf raadt subcomposition in lijsten af | 10, 11, 19, 29, 30, 31 |

## Uitzondering `java.*` in androidApp

Onderzocht op 2026-12-20: kan `androidApp/src/AndroidPlatformSettings.kt` foto's maken en verkleinen zonder `java.*` (nu `java.io.File` en `java.io.ByteArrayOutputStream`)? Alle pagina's zijn die dag opgehaald; citaten zijn letterlijk (Engels).

### Bronnen

1. **FileProvider** (API-referentie) – https://developer.android.com/reference/androidx/core/content/FileProvider (opgehaald 2026-12-20)
   Enige manier om een uri te maken: `getUriForFile(Context context, String authority, File file)`, "Return a content URI for a given `File`." De class-uitleg zegt: "create a new `File` for the file, then pass the `File` to `getUriForFile()`." Het voorbeeld geeft letterlijk `content://com.mydomain.fileprovider/my_images/default_image.jpg`.

2. **ActivityResultContracts.TakePicture** – https://developer.android.com/reference/androidx/activity/result/contract/ActivityResultContracts.TakePicture (opgehaald 2026-12-20)
   `ActivityResultContract<Uri, Boolean>`: "take a picture saving it into the provided content-`Uri`. Returns `true` if the image was saved into the given `Uri`." De foto komt dus altijd via een uri die jij aanlevert.

3. **ActivityResultContracts.TakePicturePreview** – https://developer.android.com/reference/androidx/activity/result/contract/ActivityResultContracts.TakePicturePreview (opgehaald 2026-12-20)
   `ActivityResultContract<Void, Bitmap>`: "take small a picture preview, returning it as a `Bitmap`." Geen bestand nodig, maar wel een klein plaatje.

4. **Take photos (camera intent, full-size)** – https://developer.android.com/media/camera/camera-deprecated/photobasics (opgehaald 2026-12-20)
   Over de Bitmap zonder bestand: "This thumbnail image from "data" might be good for an icon, but not a lot more." Voor de volledige foto maakt Google's eigen voorbeeld een `File` (`File.createTempFile(...)`) en geeft die aan `FileProvider.getUriForFile`.

5. **Context.getCacheDir** – https://developer.android.com/reference/android/content/Context#getCacheDir() (opgehaald 2026-12-20)
   Returntype `File`: "Returns the absolute path to the application specific cache directory on the filesystem."

6. **Access app-specific files** – https://developer.android.com/training/data-storage/app-specific (opgehaald 2026-12-20)
   Google's eigen voorbeeld voor een cachebestand: `val cacheFile = File(context.cacheDir, filename)`. De gids gebruikt overal de `File`-API of streams (`FileOutputStream`, `InputStream`).

7. **Bitmap.compress** – https://developer.android.com/reference/android/graphics/Bitmap (opgehaald 2026-12-20)
   `compress(Bitmap.CompressFormat format, int quality, OutputStream stream)`: "Write a compressed version of the bitmap to the specified outputstream." Er is geen variant die direct een `ByteArray` teruggeeft; `OutputStream` is `java.io.OutputStream`.

8. **ContentResolver** – https://developer.android.com/reference/android/content/ContentResolver (opgehaald 2026-12-20)
   `openInputStream(Uri)` geeft een `java.io.InputStream`, `openOutputStream(Uri)` een `java.io.OutputStream`: "Open a stream on to the content associated with a content URI." Zonder `File` kom je dus nog steeds bij `java.io`-types uit.

9. **Access media files from shared storage (MediaStore)** – https://developer.android.com/training/data-storage/shared/media (opgehaald 2026-12-20)
   "Even after your app is uninstalled, these files remain on the user's device." Op Android 10+ geen permissie nodig voor eigen bestanden; "If your app is used on a device that runs Android 9 or lower ... If you want to modify media files, you must request the `WRITE_EXTERNAL_STORAGE` permission". En: "If your app works with media files that provide value to the user only within your app, it's best to store them in app-specific directories".

10. **ImageBitmap (Compose)** – https://developer.android.com/reference/kotlin/androidx/compose/ui/graphics/ImageBitmap (opgehaald 2026-12-20)
    Alleen `readPixels`, `prepareToDraw`, `toPixelMap` en `asAndroidBitmap()`. Er is geen functie om een `ImageBitmap` als JPEG te coderen.

11. **kotlinx-io `Sink.asOutputStream`** – https://kotlinlang.org/api/kotlinx-io/kotlinx-io-core/kotlinx.io/as-output-stream.html (opgehaald 2026-12-20)
    `fun Sink.asOutputStream(): OutputStream`, alleen JVM: "Returns an output stream that writes to this sink." Het returntype is weer `java.io.OutputStream`.

12. **Kotlin stdlib `readBytes`** – https://kotlinlang.org/api/core/kotlin-stdlib/kotlin.io/read-bytes.html (opgehaald 2026-12-20)
    Alleen JVM, op `java.io.File` en `java.io.InputStream`: "Reads this stream completely into a byte array." De stdlib wikkelt dus zelf `java.io` in.

13. **androidx.core.net (`Uri.toFile` / `File.toUri`)** – https://developer.android.com/reference/kotlin/androidx/core/net/package-summary (opgehaald 2026-12-20)
    `fun Uri.toFile(): File`: "Creates a `File` from the given `Uri`." en "will throw an `IllegalArgumentException` when invoked on a `Uri` that lacks `file` scheme". Werkt dus niet op een `content://`-uri en geeft bovendien weer een `File`.

14. **Kotlin Slack: "is there any library that convert imagebitmap to png of byte"** – https://slack-chats.kotlinlang.org/t/23178901/is-there-any-library-that-convert-imagebitmap-to-png-of-byte (alleen het zoekresultaat gezien, 2026-12-20; geen officiële bron)
    Community-antwoord: op Android via `asAndroidBitmap()` + `compress`, op andere platforms via Skia. Er is geen ingebouwde multiplatform JPEG-encoder in Compose.

### Conclusie

| Vraag | Antwoord | Bronnen |
|---|---|---|
| Kan de camera-app een volledige foto opslaan zonder `File`? | Alleen met een MediaStore-uri, en dan komt de foto in de galerij van de gebruiker en blijft na verwijderen van de app staan. Op Android 8–9 (onze minSdk is 26) is daarvoor bovendien `WRITE_EXTERNAL_STORAGE` nodig | 2, 9 |
| Kan het met `FileProvider` zonder `File`? | Nee, `getUriForFile` neemt alleen een `File` aan, en `cacheDir` is zelf een `File` | 1, 5, 6 |
| Kan het met `TakePicturePreview` (direct een Bitmap)? | Ja, maar dan krijg je een thumbnail die volgens Google "good for an icon, but not a lot more" is | 3, 4 |
| Kan JPEG-compressie zonder `java.io`? | Nee. `Bitmap.compress` wil een `java.io.OutputStream`; Compose `ImageBitmap` kan niet coderen; kotlinx-io en `ContentResolver` geven ook `java.io`-streams terug | 7, 8, 10, 11, 14 |

**Conclusie:** op Android is er geen nette manier zonder `java.*`. De Android-API's zelf (`FileProvider`, `getCacheDir`, `Bitmap.compress`, `ContentResolver`) gebruiken `java.io.File` en `java.io`-streams als parameter of returntype. Andere oplossingen verbergen alleen de `import` en gebruiken dezelfde types nog steeds, of ze hebben echte nadelen: een galerij-entry plus een permissie op API 26–28, of een thumbnail van icoonformaat. Daarom komt er een gedocumenteerde uitzondering: `java.io.File` en `java.io.ByteArrayOutputStream` mogen in `androidApp` (platformcode), en nergens anders.
