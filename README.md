# Photo Studio Pro – Image Editor

> **Edit, Enhance, Create.**  
> Developed by Atanu Ghosh

A 100% offline, native Android image editor built with **Kotlin** and **Jetpack Compose** (Material Design 3), featuring real-time image adjustments, filters, special effects, on-device ML background removal and portrait retouching, non-destructive layers, photo collage maker, passport photo studio, batch format converter/resizer/compressor, and local project management.

---

## Project Structure

All Android application code is located under `app/src/main/java/com/example/`:

```text
app/src/main/
├── AndroidManifest.xml
├── java/com/example/
│   ├── MainActivity.kt                          # App entry point & navigation host
│   ├── data/
│   │   ├── SettingsStore.kt                     # DataStore user preferences (language, theme, scale)
│   │   ├── StudioDao.kt                         # Room DAO for projects, saved images, drafts
│   │   ├── StudioDatabase.kt                    # Local Room SQLite database
│   │   ├── StudioEntities.kt                    # Project, SavedImage, Draft entities
│   │   └── StudioRepository.kt                  # Offline repository & file storage manager
│   ├── engine/
│   │   ├── ImageCodecManager.kt                 # JPG/PNG/WebP/BMP/ICO encoding, SVG rasterization, EXIF strip, target-KB compression
│   │   ├── ImageEffectsProcessor.kt             # 23 special effects & 20 filter LUTs
│   │   ├── ImageModels.kt                       # Immutable editor state, layers, adjustments, presets
│   │   ├── ImageProcessor.kt                    # 27 adjustments, perspective/crop/resize, compositing, harmonic inpainting
│   │   └── OnDeviceMlEngine.kt                  # ML Kit Selfie Segmentation & Face Detection (100% on-device)
│   └── ui/
│       ├── StudioViewModel.kt                   # Central MVVM state, undo/redo history, auto-save drafts
│       ├── editor/
│       │   ├── AdjustAndCropPanels.kt           # 27 adjustments & 11 aspect ratios/perspective tools
│       │   ├── CreativeLayerExportPanels.kt     # Drawing, Text, Stickers, Frames, Layers, Resize & Export sheets
│       │   ├── EditorScreen.kt                  # Main editor workspace with zoom/pan/before-after canvas
│       │   └── FilterEffectBgRetouchPanels.kt   # Filters, Effects, Background Remover/Changer, Beauty Retouch
│       ├── home/
│       │   └── HomeScreen.kt                    # Studio dashboard with feature cards & quick actions
│       ├── projects/
│       │   └── ProjectsAndSavedScreens.kt       # Recent projects, draft recovery, saved gallery
│       ├── settings/
│       │   └── SettingsScreen.kt                # Language (EN/HI/BN), Theme, Text Scale, Cache & About
│       ├── theme/
│       │   ├── Color.kt                         # Material 3 dark/light studio color schemes
│       │   ├── Strings.kt                       # Instant runtime localization (English, Hindi, Bengali)
│       │   ├── Theme.kt                         # App theme wrapper
│       │   └── Type.kt                          # Custom bundled typography
│       └── tools/
│           ├── CollageScreen.kt                 # Up to 20-photo grid & freestyle collage maker
│           ├── ConverterResizerScreen.kt        # Batch format converter, resizer & target-KB compressor
│           ├── PassportScreen.kt                # Country passport presets, head guides & A4/4x6 PDF export
│           └── TemplatesScreen.kt               # Social media canvas templates
└── res/
    ├── drawable/                                # Adaptive icon foreground/background, hero & sample artwork
    ├── font/                                    # Bundled Google Fonts (.ttf)
    ├── mipmap-*/                                # Launcher icon densities
    ├── values/, values-hi/, values-bn/          # Localized string resources
    └── xml/                                     # FileProvider paths & backup rules
```

---

## Building the APK / AAB Locally

Because this project is a standard Android Gradle project (Kotlin + Jetpack Compose):

### Option 1: Android Studio (Recommended)
1. Download the project as a ZIP (or clone from GitHub) and extract it.
2. Open the folder in **Android Studio** (Ladybug or newer) with JDK 17+.
3. Wait for Gradle sync to complete.
4. Build an installable APK or Play Store App Bundle:
   - **Debug APK**: `Build` → `Build Bundle(s) / APK(s)` → `Build APK(s)`
     - Output: `app/build/outputs/apk/debug/app-debug.apk`
   - **Signed Release APK / AAB**: `Build` → `Generate Signed App Bundle / APK...`
     - Choose **Android App Bundle (.aab)** for Google Play or **APK** for direct sideloading.

### Option 2: Command Line (Gradle)
Ensure the Android SDK (`ANDROID_SDK_ROOT`) and JDK 17+ are configured, then run:

```bash
# Build Debug APK
./gradlew assembleDebug

# Run Unit & Robolectric Tests
./gradlew :app:testDebugUnitTest

# Build Signed Release AAB (requires keystore environment variables)
KEYSTORE_PATH=/path/to/upload-key.jks \
STORE_PASSWORD=your_store_password \
KEY_PASSWORD=your_key_password \
./gradlew bundleRelease
```

---

## Privacy Policy & Data Safety (100% Offline)

- **No Internet Required**: Photo Studio Pro performs all image editing, ML background segmentation, face landmark retouching, object removal inpainting, collage rendering, PDF passport layout, and format conversion entirely on-device.
- **No Accounts or Tracking**: Zero user accounts, zero analytics, zero ads, and zero cloud uploads.
- **Least-Privilege Permissions**:
  - Uses the zero-permission Android Photo Picker (`PickVisualMedia`) to select images.
  - Requests `CAMERA` only when the user taps **Camera Capture**.
  - Stores projects locally inside app storage via Room Database and exports via `MediaStore` / `FileProvider`.
