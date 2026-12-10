# Testing Plan & Verification Report – AlienInvaders AR

This document separates **Automated Tests** (executable on JVM via Gradle/Eclipse without a physical phone) from **Physical-Device ARCore Tests** (requiring a real ARCore-capable Android phone such as the **Vivo T4x 5G**).

---

## Part A: Automated Unit Tests (`game-core`)

Automated tests live in `game-core/src/test/java/com/alieninvaders/core/`:
- `AlienAndSpawnerTest.java`
- `CollisionAndBulletTest.java`
- `GameManagerFlowTest.java`

Run via:
```powershell
.\gradlew.bat :game-core:test
```

These tests verify deterministic alien movement, alien health/damage, single-attack damage guard, boss stats scaling, bullet lifetime expiration, swept segment-to-sphere collision, pause/resume/restart state transitions, 3-wave progression (`3 -> 5 -> 3 + 1 Boss`), victory detection, and game-over detection.

---

## Part B: 24-Point Test Case Matrix (Device & Functional Verification)

| # | Area | Test Case & Steps | Expected Result | Verification Type |
|---|------|-------------------|-----------------|-------------------|
| 1 | **Launch** | Tap app icon on Vivo T4x 5G to launch `MainActivity`. | Sci-fi home screen renders title, Best Score, Briefing, Audio toggle, and Start Mission button without crash. | Physical Device |
| 2 | **Camera Permission** | Tap **START MISSION** on fresh install. Deny once, then tap **RETRY** and allow `CAMERA`. | Rationale dialog appears on denial; granting permission proceeds to AR setup. | Physical Device |
| 3 | **ARCore Availability** | Open `MainActivity` and enter `ARGameActivity` with/without Google Play Services for AR up to date. | `MainActivity` checks `ArCoreApk.checkAvailability`; `ARSessionManager` prompts ARCore install/update if needed or reports clear error on unsupported hardware. | Physical Device |
| 4 | **AR Camera** | Enter `ARGameActivity` with permission granted. | Live rear camera feed fills the screen smoothly via `GL_TEXTURE_EXTERNAL_OES` at ~30 FPS. | Physical Device |
| 5 | **Plane Detection** | Point camera at a well-lit textured floor or table and pan slowly. | Cyan `plane_grid.png` overlay renders over detected horizontal surface; badge changes from `PLANE: SEARCHING…` to `PLANE: DETECTED`. | Physical Device |
| 6 | **Placement Reticle** | Aim screen center over the detected plane. | Animated rotating cyan targeting reticle appears flat on the surface and tracks hit-test pose. | Physical Device |
| 7 | **Portal Placement** | Tap the detected horizontal surface while reticle is visible. | `AnchorManager` creates an ARCore `Anchor`, scanning HUD hides, combat HUD appears, and 3D glowing portal renders on the floor/table. | Physical Device |
| 8 | **Anchor Stability** | Walk 1–2 meters left/right and tilt/rotate phone after placing the portal. | Portal, defense ring, and active aliens stay locked to their real-world 3D positions without drifting onto screen overlay. | Physical Device |
| 9 | **Alien Spawning** | Observe portal after placement (`GameManager.startMission`). | Aliens emerge near the portal `(0,0,0)` on deterministic spawn intervals (`alien_spawn.wav` plays). | Automated + Physical Device |
| 10 | **Alien Movement** | Watch spawned aliens without shooting. | Aliens advance deterministically toward the defense ring with smooth sinusoidal weave & hover bobbing. | Automated + Physical Device |
| 11 | **Shooting** | Aim center crosshair at an alien and press **FIRE**. | Pooled laser bolt spawns along camera aim ray and `laser.wav` plays; cooldown prevents spam. | Automated + Physical Device |
| 12 | **Bullet Movement** | Fire into open space and watch projectile. | Laser bolt streaks along 3D aim direction at `6.5 m/s` and disappears cleanly after `2.2s` lifetime. | Automated + Physical Device |
| 13 | **Collision** | Shoot directly at an approaching alien. | Swept segment-sphere collision registers hit, deactivates bullet, triggers explosion shards, and plays `hit.wav`. | Automated + Physical Device |
| 14 | **Alien Health** | Hit a Wave 1 alien (50 HP) once (`-25 HP`) and a second time (`-25 HP`). | Floating 3D health bar appears above damaged alien after hit 1; hit 2 destroys alien and awards `+100` score. | Automated + Physical Device |
| 15 | **Player Health** | Allow aliens to reach the green defense perimeter ring. | Each alien deals damage once (`-15` normal / `-35` boss), red flash vignette triggers, health bar drops, and alien despawns so damage does not repeat. | Automated + Physical Device |
| 16 | **Wave Progression** | Defeat Wave 1 (3 normal), then Wave 2 (5 normal). | Wave counter updates `WAVE 1/3` → `WAVE 2/3` → `WAVE 3/3` with wave alert banners and escalating alien speed/HP. | Automated + Physical Device |
| 17 | **Boss Spawning** | Clear the 3 normal aliens in Wave 3. | Dreadnought Boss (`300 HP`, `1.85x` scale, crimson/gold armor) spawns with `boss_spawn.wav` and boss warning banner. | Automated + Physical Device |
| 18 | **Victory** | Defeat all 3 normal aliens and the Wave 3 Boss before HP reaches 0. | `victory.wav` plays and `GameOverActivity` opens showing **SECTOR SECURED**, final score, time, and aliens defeated. | Automated + Physical Device |
| 19 | **Game Over** | Allow enough aliens to breach defense ring until health reaches `0 HP`. | `game_over.wav` plays and `GameOverActivity` opens showing **DEFENSE BREACHED** and final score. | Automated + Physical Device |
| 20 | **Restart** | Tap **RESTART** in Pause menu or **REDEPLOY MISSION** on `GameOverActivity`. | Health resets to `100 HP`, wave resets to `1/3`, score resets to `0`, timer resets to `00:00`, and no phantom aliens/bullets remain. | Automated + Physical Device |
| 21 | **Pause & Resume** | Tap Pause button mid-wave, wait 5 seconds, then tap **RESUME**. | Simulation & timer freeze while paused; Pause overlay displays; resuming continues cleanly from exact state. | Automated + Physical Device |
| 22 | **Best Score Persistence** | Achieve a score > 0, force-close app, and relaunch `MainActivity`. | `ScoreManager` (`SharedPreferences`) retains and displays the highest score offline. | Physical Device |
| 23 | **Tracking Loss** | Cover the rear camera with hand for 2 seconds during gameplay, then uncover. | `tvTrackingWarning` displays tracking loss guidance; uncovering camera restores tracking and anchored entities. | Physical Device |
| 24 | **Application Lifecycle** | Press Home / switch apps / rotate Vivo T4x 5G during AR gameplay, then return. | `onPause` pauses ARSession & game state; `DisplayRotationHelper` updates geometry; returning resumes cleanly without GL crash or memory leak. | Physical Device |
| 25 | **Eclipse Import & Build** | Import `game-core` and root `AlienInvadersAR` into Eclipse IDE, run JUnit tests, and trigger `Build Debug APK.launch` / `gradlew.bat assembleDebug`. | `game-core` compiles with zero errors in Eclipse; JUnit 4 tests pass; `app-debug.apk` builds cleanly. | Automated + Eclipse IDE |
| 26 | **ADB APK Installation** | Connect Vivo T4x 5G with USB debugging and run `adb install -r app\build\outputs\apk\debug\app-debug.apk`. | APK installs cleanly without signature or manifest conflicts and launches `MainActivity`. | Physical Device |

> **Verification Policy**: Only automated JVM unit tests in `:game-core:test` (and `:app:testDebugUnitTest` if present) and Gradle APK compilation are executed on this Windows build host. Physical-device test cases (rows 1–24 on Vivo T4x 5G) require installing the APK onto the physical device and executing them on hardware.
