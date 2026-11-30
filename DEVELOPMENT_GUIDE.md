# Development Guide: Android Native Application

This guide contains complete instructions for configuring, developing, building, testing, and installing the **Local Inventory & Customer Ledger** native Android application on physical Android devices.

---

## 1. System Requirements & Environment Status

The development environment has been verified and configured on this host machine:
- **Operating System:** Windows 11 Build 26300+ (x64)
- **Java Runtime (JDK):** OpenJDK 21 (`C:\Program Files\Eclipse Adoptium\jdk-21.0.12.101-hotspot\bin`) & Android Studio JBR
- **Android SDK:** `C:\Users\Admin\AppData\Local\Android\Sdk`
  - Platforms: `android-33`, `android-34`, `android-35`, `android-36`, `android-37.0`
  - Build Tools: `34.0.0`, `36.0.0`
- **Platform Tools (ADB):** Installed (`C:\Users\Admin\AppData\Local\Android\Sdk\platform-tools\adb.exe`)
- **Android CLI Tool:** Installed (`C:\Users\Admin\AppData\Local\Android\Sdk\cmdline-tools\latest\bin\android.exe`)
- **Connected Physical Device:**
  - Device Serial: `00209657B002424`
  - Model: `A001`
  - Operating System: **Android 16 (API Level 36)**
  - Connection State: `device` (Authorized and ready for deployment)

---

## 2. Verified Android Dependency Compatibility Matrix (Option A)

Validated via minimal build execution with **JDK 21** and **Android SDK 35/36**:

- **Compile SDK:** `35`
- **Target SDK:** `35`
- **Min SDK:** `26`
- **Physical Test Device:** Android 16 (API 36)

| Component | Exact Version | Compatibility & License Notes |
|---|---|---|
| **Gradle** | `8.9` (or `8.10.2`) | Validated with JDK 21 Temurin. |
| **Android Gradle Plugin (AGP)** | `8.7.3` | Supports `compileSdk 35`, fully supported by Kotlin 2.0.21. |
| **Kotlin** | `2.0.21` | Compatible with AGP 8.7.3; built-in Compose compiler plugin. |
| **Compose Compiler Plugin** | `2.0.21` | `org.jetbrains.kotlin.plugin.compose` version-aligned with Kotlin. |
| **Compose BOM** | `2024.10.01` | Material 3 1.3.1, Foundation 1.7.5, UI 1.7.5. |
| **Room ORM** | `2.6.1` | Native SQLite persistence with explicit migrations (`room-testing` 2.6.1). |
| **Hilt DI** | `2.51.1` | Compatible with Kotlin 2.0.21 and AGP 8.7.3. |
| **DataStore** | `1.1.2` | Preferences DataStore for configuration. |
| **WorkManager** | `2.9.1` | Deferred background tasks and backups. |
| **PDFBox-Android** | `2.0.27.0` | `com.tom-roush:pdfbox-android` (Apache 2.0). |
| **ML Kit Text Recognition** | `16.0.1` | `com.google.mlkit:text-recognition` (Apache 2.0). |
| **Core KTX** | `1.15.0` | Android core extensions. |
| **Navigation Compose** | `2.8.3` | Type-safe Compose navigation. |
| **Activity Compose** | `1.9.3` | Component activity with Compose integration. |

---

## 3. Core Development Workflows

### 3.1 Building the Debug APK
From PowerShell at the project root `c:\Users\Admin\Desktop\IMS`:
```powershell
.\gradlew.bat assembleDebug
```
The output APK is generated at:
`app/build/outputs/apk/debug/app-debug.apk`

---

### 3.2 Physical Device Installation & Launch via ADB

1. **Verify device connection:**
   ```powershell
   adb devices
   ```
   Ensure `00209657B002424` is listed with status `device`.

2. **Install APK on the physical phone:**
   ```powershell
   adb -s 00209657B002424 install -r app/build/outputs/apk/debug/app-debug.apk
   ```

3. **Launch the application:**
   ```powershell
   adb -s 00209657B002424 shell am start -n com.ims.mobile/.MainActivity
   ```

4. **Monitor real-time Logcat logs:**
   ```powershell
   adb -s 00209657B002424 logcat -s "IMS_App" "AndroidRuntime:E"
   ```

---

### 3.3 Running Unit & Migration Tests

1. **Execute local JVM unit tests (domain math, use cases in paise):**
   ```powershell
   .\gradlew.bat testDebugUnitTest
   ```

2. **Execute Room database migration tests on the physical phone:**
   ```powershell
   .\gradlew.bat connectedAndroidTest
   ```
   *Room's `MigrationTestHelper` verifies that existing data and foreign keys are preserved when upgrading database versions.*

---

## 4. Jetpack Compose UI Guidelines

- **Theme & Colors:**
  - `background`: `#F8F7F4` (Warm ivory)
  - `surface`: `#FFFFFF` (Crisp white)
  - `primary`: `#2D5A43` (Muted forest green)
  - `onBackground` / `onSurface`: `#1F2421` (Charcoal)
  - `outline`: `#E5E7EB` (Subtle grey borders)
- **Mobile Ergonomics:**
  - Minimum tap target of **48dp x 48dp** for all buttons and interactive controls.
  - Edge-to-edge system bars enabled (`enableEdgeToEdge()`).
  - Forms configured with `Modifier.imePadding()` to handle soft keyboard visibility without obscuring active fields.
- **Top Invoicing Accessibility:**
  - A prominent Floating Action Button (FAB) and Quick Action card for **"New Invoice"** are directly accessible from the **Home** tab and the **More / Invoices** section.

---

## 5. Local Storage & File Management

All application files are stored inside app-scoped sandbox directories:
- **Database:** `context.getDatabasePath("ims_database.db")`
- **PDF Invoices:** `context.getExternalFilesDir("invoices")`
- **PDF Statement Uploads:** `context.getExternalFilesDir("uploads")`
- **Pre-Upgrade DB Backups:** `context.getFilesDir() / "safety_backups"`
- **Credential Vault:** `context.filesDir / "vault" / "gemini.enc"` (direct Android Keystore AES-256 GCM; excluded from Android Auto-Backup; quarantined on failure rather than deleted).
