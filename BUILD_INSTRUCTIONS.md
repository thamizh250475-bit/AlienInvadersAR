# Build Instructions – AlienInvaders AR

## Prerequisites (Windows 10)

1. **JDK 17 or JDK 21** (e.g. Eclipse Temurin JDK 21 at `C:\Program Files\Eclipse Adoptium\jdk-21.0.13.10002-hotspot`).
2. **Android SDK** configured in `local.properties` (`sdk.dir=C:\\Users\\lenovo\\AppData\\Local\\Android\\Sdk`) with:
   - `platforms;android-35`
   - `build-tools;35.0.0`
   - `platform-tools`
3. **Gradle Wrapper** (included in repository: `gradlew.bat`, Gradle 8.14.8, AGP 8.13.2).

---

## Commands (Windows PowerShell)

### 1. Run Pure-Java Unit Tests (`game-core`)
```powershell
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-21.0.13.10002-hotspot"
.\gradlew.bat :game-core:test --no-daemon
```

### 2. Build Debug APK
```powershell
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-21.0.13.10002-hotspot"
.\gradlew.bat assembleDebug --no-daemon
```
Output APK:
`app\build\outputs\apk\debug\app-debug.apk`

### 3. Clean Rebuild (if needed)
```powershell
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-21.0.13.10002-hotspot"
.\gradlew.bat clean testDebugUnitTest assembleDebug --no-daemon
```

---

## Commands (Linux / macOS)

```bash
./gradlew :game-core:test assembleDebug
```

---

## Key Configuration Details

- `compileSdk`: 35
- `minSdk`: 24 (required minimum for ARCore)
- `targetSdk`: 35
- `sourceCompatibility` / `targetCompatibility`: Java 17
- Dependencies:
  - `com.google.ar:core:1.48.0` (official Google ARCore Java SDK, Sceneform-free)
  - `androidx.appcompat:appcompat:1.7.0`
  - `androidx.core:core:1.13.0`
  - `com.google.android.material:material:1.12.0`
  - `androidx.constraintlayout:constraintlayout:2.2.0`
  - `junit:junit:4.13.2` (unit testing)
