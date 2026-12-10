package com.alieninvaders.core;

/**
 * Deterministic 3-wave progression controller:
 * - Wave 1: 3 normal aliens
 * - Wave 2: 5 normal aliens
 * - Wave 3: 3 normal aliens + 1 boss alien
 */
public class WaveManager {

    public static final class WaveConfig {
        public final int waveNumber;
        public final int normalCount;
        public final boolean hasBoss;
        public final float spawnIntervalSeconds;

        public WaveConfig(int waveNumber, int normalCount, boolean hasBoss, float spawnIntervalSeconds) {
            this.waveNumber = waveNumber;
            this.normalCount = normalCount;
            this.hasBoss = hasBoss;
            this.spawnIntervalSeconds = spawnIntervalSeconds;
        }

        public int totalEnemies() {
            return normalCount + (hasBoss ? 1 : 0);
        }
    }

    private static final WaveConfig[] WAVES = new WaveConfig[]{
            new WaveConfig(1, 3, false, 2.1f),
            new WaveConfig(2, 5, false, 1.6f),
            new WaveConfig(3, 3, true, 1.4f)
    };

    private int currentWaveIndex;
    private int normalSpawnedInWave;
    private boolean bossSpawnedInWave;
    private float spawnTimerSeconds;
    private float interWaveDelaySeconds;
    private boolean waveJustStarted;
    private boolean allWavesCompleted;

    public WaveManager() {
        reset();
    }

    public void reset() {
        currentWaveIndex = 0;
        normalSpawnedInWave = 0;
        bossSpawnedInWave = false;
        spawnTimerSeconds = 0.6f; // Short warm-up before first alien emerges.
        interWaveDelaySeconds = 0f;
        waveJustStarted = true;
        allWavesCompleted = false;
    }

    public WaveConfig getCurrentWaveConfig() {
        return WAVES[currentWaveIndex];
    }

    public int getCurrentWaveNumber() {
        return WAVES[currentWaveIndex].waveNumber;
    }

    public int getTotalWaves() {
        return WAVES.length;
    }

    public boolean consumeWaveJustStarted() {
        if (waveJustStarted) {
            waveJustStarted = false;
            return true;
        }
        return false;
    }

    public boolean isAllWavesCompleted() {
        return allWavesCompleted;
    }

    public int getSpawnedCountInWave() {
        return normalSpawnedInWave + (bossSpawnedInWave ? 1 : 0);
    }

    /**
     * Advances wave spawn timers and returns a newly spawned Alien when ready,
     * or null if waiting on interval, max active cap, or wave transition.
     */
    public Alien update(
            float deltaSeconds,
            int activeAlienCount,
            AlienSpawner spawner,
            Vector3 attackZone) {
        if (allWavesCompleted || deltaSeconds <= 0f) {
            return null;
        }

        WaveConfig config = WAVES[currentWaveIndex];

        // Check if current wave has spawned everything and all aliens are cleared.
        if (checkCompletion(activeAlienCount, deltaSeconds)) {
            return null;
        }

        boolean waveSpawningFinished = isCurrentWaveSpawningFinished();
        if (waveSpawningFinished) {
            return null;
        }

        // Enforce maximum simultaneous aliens for mobile performance.
        if (activeAlienCount >= GameConfig.MAX_SIMULTANEOUS_ALIENS) {
            return null;
        }

        spawnTimerSeconds -= deltaSeconds;
        if (spawnTimerSeconds > 0f) {
            return null;
        }

        spawnTimerSeconds = config.spawnIntervalSeconds;

        if (normalSpawnedInWave < config.normalCount) {
            Alien alien = spawner.spawnNormalAlien(config.waveNumber, normalSpawnedInWave, attackZone);
            normalSpawnedInWave++;
            return alien;
        }

        if (config.hasBoss && !bossSpawnedInWave) {
            bossSpawnedInWave = true;
            return spawner.spawnBossAlien(attackZone);
        }

        return null;
    }

    public boolean isCurrentWaveSpawningFinished() {
        WaveConfig config = WAVES[currentWaveIndex];
        return (normalSpawnedInWave >= config.normalCount)
                && (!config.hasBoss || bossSpawnedInWave);
    }

    /**
     * Evaluates wave/campaign completion even when deltaSeconds is 0 (e.g. post-collision check).
     *
     * @return true if all waves are now completed
     */
    public boolean checkCompletion(int activeAlienCount, float deltaSeconds) {
        if (allWavesCompleted) {
            return true;
        }
        if (!isCurrentWaveSpawningFinished() || activeAlienCount > 0) {
            return false;
        }
        if (currentWaveIndex >= WAVES.length - 1) {
            allWavesCompleted = true;
            return true;
        }
        if (deltaSeconds > 0f) {
            interWaveDelaySeconds += deltaSeconds;
            if (interWaveDelaySeconds >= 2.0f) {
                currentWaveIndex++;
                normalSpawnedInWave = 0;
                bossSpawnedInWave = false;
                spawnTimerSeconds = 0.7f;
                interWaveDelaySeconds = 0f;
                waveJustStarted = true;
            }
        }
        return false;
    }
}
