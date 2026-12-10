# AlienInvaders AR – Alien Defense Game

A real-world Android Augmented Reality (AR) 3D alien defense game built in **100% Java**, **XML**, **Google ARCore Java SDK**, and **OpenGL ES 3.0**.

- **Package**: `com.alieninvaders.ar`
- **Target Device**: Vivo T4x 5G (Android, ARCore-capable)
- **Development OS**: Windows 10
- **Primary IDE**: Eclipse IDE (pure Java `game-core` + Gradle wrapper build)
- **AI/ML**: None (deterministic scripted alien waves and movement)
- **Offline**: 100% offline gameplay, synthesized WAV sound effects, and `SharedPreferences` high-score persistence

---

## Architecture

```
AlienInvadersAR/
├── .project / .classpath / .settings/   # Eclipse IDE project metadata
├── settings.gradle / build.gradle       # Multi-module Gradle configuration
├── gradlew / gradlew.bat                # Gradle 8.14.8 wrapper
├── game-core/                           # Pure Java reusable game engine (zero Android deps)
│   ├── .project / .classpath            # Standalone Eclipse Java project
│   └── src/main/java/com/alieninvaders/core/
│       ├── Alien.java                   # Normal & Boss alien state + scripted weave movement
│       ├── AlienSpawner.java            # Deterministic portal-relative wave spawning
│       ├── Bullet.java                  # Pooled 3D laser projectile
│       ├── CollisionManager.java        # Swept segment-sphere & attack-zone checks
│       ├── GameConfig.java              # Tuned constants for mobile ~30 FPS
│       ├── GameEventListener.java       # Decoupled engine -> Android callback interface
│       ├── GameManager.java             # Master state machine, timer, score, bullet pool
│       ├── GameState.java               # SCANNING, READY_TO_PLACE, PLAYING, PAUSED, VICTORY, GAME_OVER
│       ├── PlayerManager.java           # 100 HP management
│       ├── Vector3.java                 # Allocation-free 3D vector helper
│       └── WaveManager.java             # 3 waves (3 normal, 5 normal, 3 normal + 1 Boss)
└── app/                                 # Android ARCore + OpenGL ES 3.0 application
    └── src/main/
        ├── AndroidManifest.xml          # CAMERA permission, ARCore & GLES 3.0 features
        ├── java/com/alieninvaders/ar/
        │   ├── MainActivity.java        # Sci-fi home screen, best score, briefing, audio toggle
        │   ├── ARGameActivity.java      # AR session lifecycle, tap placement, HUD & game loop bridge
        │   ├── ar/
        │   │   ├── ARSessionManager.java      # ARCore availability/install, permissions, Session config
        │   │   ├── ARRenderer.java            # GLES 3.0 camera, planes, reticle, portal, aliens, lasers
        │   │   ├── PlaneManager.java          # Horizontal plane tracking & center/tap hit-testing
        │   │   ├── AnchorManager.java         # World Anchor lifecycle & camera-to-anchor ray math
        │   │   ├── DisplayRotationHelper.java # Display orientation & viewport sync
        │   │   ├── MeshFactory.java           # Procedural 3D meshes (portal, alien, boss, laser, shards)
        │   │   ├── ShaderUtils.java           # GLES 3.0 shader compilation & error checking
        │   │   └── TextureGenerator.java      # Loads assets/textures/plane_grid.png
        │   ├── audio/SoundManager.java        # Offline SoundPool WAV playback
        │   ├── data/ScoreManager.java         # SharedPreferences high score & settings
        │   └── ui/
        │       ├── GameHUD.java               # Live scanning, health bar, wave, timer, fire & pause UI
        │       └── GameOverActivity.java      # Victory / Game Over screen & stats
        ├── res/                         # Sci-fi XML layouts, vector drawables, colors, strings, themes
        └── assets/                      # Offline textures, synthesized WAV sounds, asset manifest
```

---

## Quick Start

- **Eclipse Import & Editing**: See [ECLIPSE_SETUP.md](ECLIPSE_SETUP.md)
- **Building the Debug APK**: See [BUILD_INSTRUCTIONS.md](BUILD_INSTRUCTIONS.md)
- **Test Plan & Automated Test Results**: See [TESTING.md](TESTING.md)
