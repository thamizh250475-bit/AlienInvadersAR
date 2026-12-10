# Eclipse IDE Setup & Vivo T4x 5G Deployment Guide

This guide explains how to edit the **AlienInvaders AR** Java source code in **Eclipse IDE** on Windows 10, compile the Android APK via the **Gradle wrapper**, and deploy it to a **Vivo T4x 5G** phone via **ADB**.

> **Important Technical Limitation**:
> Eclipse IDE does not natively compile Android ARCore APKs or run an Android ARCore application as a desktop Java program (deprecated ADT plugins are intentionally not used). Use **Eclipse** to edit and unit-test Java source code (`game-core` and `app`), and use the **Gradle wrapper (`gradlew.bat`) + Android SDK + ADB** to build and deploy the APK to your Vivo T4x 5G.

---

## 1. Install Eclipse IDE for Java Developers

1. Download **Eclipse IDE for Java Developers** (2023-12 or newer) for Windows x64 from `https://www.eclipse.org/downloads/`.
2. Extract or install it (for example, `C:\eclipse\`).
3. Launch Eclipse and select any Eclipse workspace folder (e.g., `C:\Users\<your-user>\eclipse-workspace`).

---

## 2. Install & Configure a Compatible JDK

1. Install **Eclipse Temurin JDK 17** or **JDK 21** (this project targets Java 17 bytecode and builds cleanly with JDK 21: `C:\Program Files\Eclipse Adoptium\jdk-21.0.13.10002-hotspot\`).
2. In Eclipse:
   - Open **Window → Preferences → Java → Installed JREs**.
   - Click **Add… → Standard VM**, select your JDK 17 or JDK 21 home directory, and check its box.
   - Open **Window → Preferences → Java → Compiler** and verify **Compiler compliance level** is set to **17**.

---

## 3. Configure Android SDK (for Gradle APK Builds)

1. Ensure the Android SDK is installed (default Windows path: `C:\Users\lenovo\AppData\Local\Android\Sdk`) with:
   - **Android SDK Platform 35** (`platforms/android-35`)
   - **Android SDK Build-Tools 35.0.0**
   - **Android SDK Platform-Tools** (`adb.exe`)
2. Verify `local.properties` in the project root contains:
   ```properties
   sdk.dir=C\:\\Users\\lenovo\\AppData\\Local\\Android\\Sdk
   ```
   *(Update the path if your Android SDK is in another directory.)*

---

## 4. Import the Pure Java `game-core` Project into Eclipse

`game-core` has zero Android dependencies and includes `.project`, `.classpath`, and `.settings/org.eclipse.jdt.core.prefs` so it imports cleanly with zero errors:

1. In Eclipse, click **File → Import… → General → Existing Projects into Workspace → Next**.
2. Click **Browse…** and select:
   `...\AlienInvadersAR\game-core`
3. Ensure **`alien-invaders-game-core`** is checked and click **Finish**.
4. You can now edit all `com.alieninvaders.core.*` classes and run JUnit 4 unit tests directly inside Eclipse (**Right-click `game-core/src/test/java` → Run As → JUnit Test**).

---

## 5. Open / Import the Root Gradle Project in Eclipse

You have two supported options for editing `app/` Java files in Eclipse:

### Option A: Eclipse Buildship Gradle Integration (Recommended if installed)
1. Click **File → Import… → Gradle → Existing Gradle Project → Next**.
2. Set **Project root directory** to `...\AlienInvadersAR`.
3. In **Gradle Distribution**, select **Gradle wrapper**.
4. In **Java Home**, set your JDK 21 / JDK 17 path.
5. Click **Finish**. Eclipse indexes both `:game-core` and `:app` dependencies.

### Option B: Import Root `.project` + Edit `app/` Source Files
1. Click **File → Import… → General → Existing Projects into Workspace → Next**.
2. Select `...\AlienInvadersAR` (`AlienInvadersAR` project).
3. The root `.classpath` compiles `game-core/src/main/java` and `game-core/src/test/java` cleanly with Java 17 & JUnit 4.
4. You can also open and edit any file under `app/src/main/java/com/alieninvaders/ar/` directly in Eclipse's Java editor (using **Project Explorer** or **Open File…**), then compile via `gradlew.bat`.

---

## 5B. One-Click Eclipse Launch Configurations (`eclipse-launches/`)

Three pre-configured `.launch` files are included in `eclipse-launches/`:
1. `AlienInvadersAR - Run Core Unit Tests.launch` — Runs all JUnit 4 tests in `alien-invaders-game-core`.
2. `AlienInvadersAR - Build Debug APK.launch` — Executes `gradlew.bat assembleDebug --no-daemon` from the Eclipse workspace.
3. `AlienInvadersAR - Install APK on Vivo T4x.launch` — Runs `adb.exe install -r app\build\outputs\apk\debug\app-debug.apk`.

To use them in Eclipse:
1. Right-click any `.launch` file in **Package Explorer / Project Explorer** → **Run As → ...** (or import via **File → Import… → Run/Debug → Launch Configurations**).

---

## 6. Build the Android Debug APK

Open **Command Prompt** or **PowerShell** in `AlienInvadersAR\`:

```powershell
set JAVA_HOME=C:\Program Files\Eclipse Adoptium\jdk-21.0.13.10002-hotspot
.\gradlew.bat assembleDebug
```

When successful, the APK is generated at:
`app\build\outputs\apk\debug\app-debug.apk`

---

## 7. Connect Vivo T4x 5G Using USB Debugging

1. On your **Vivo T4x 5G**:
   - Open **Settings → About phone → Software information**.
   - Tap **Build number** 7 times until *"You are now a developer!"* appears.
   - Go back to **Settings → System → Developer options**.
   - Enable **USB debugging** (and **Install via USB** if shown on Funtouch OS).
2. Connect the Vivo T4x 5G to your Windows 10 PC using a USB data cable and select **File Transfer (MTP)** mode if prompted.
3. Accept the **"Allow USB debugging?"** RSA prompt on the phone screen.
4. Verify the device is visible to ADB:
   ```powershell
   "%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe" devices
   ```
   You should see your device serial followed by `device`.

---

## 8. Install & Launch the APK on Vivo T4x 5G

Run the verified ADB install command from the `AlienInvadersAR\` root directory:

```powershell
"%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe" install -r app\build\outputs\apk\debug\app-debug.apk
```

Launch the game directly from ADB (or tap **AlienInvaders AR** on the phone):

```powershell
"%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe" shell am start -n com.alieninvaders.ar/.MainActivity
```

If Google Play Services for AR (ARCore) is not yet installed or updated on the Vivo T4x 5G, the app's `ARSessionManager` automatically prompts you to install/update it before starting the AR camera.
