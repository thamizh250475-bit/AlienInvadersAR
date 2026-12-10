package com.alieninvaders.core;

/**
 * Deterministically spawns Normal and Boss aliens near the AR portal (anchor origin)
 * with scripted paths toward the player's attack zone. Zero AI/ML used.
 */
public class AlienSpawner {

    private int nextAlienId = 1;

    public void reset() {
        nextAlienId = 1;
    }

    /**
     * Spawns a normal alien near the portal using deterministic arc/weave parameters.
     */
    public Alien spawnNormalAlien(int waveNumber, int spawnIndexInWave, Vector3 attackZone) {
        // Compute forward unit vector from portal (0,0,0) toward attackZone on XZ plane.
        float dirX = attackZone.x;
        float dirZ = attackZone.z;
        float len = (float) Math.sqrt(dirX * dirX + dirZ * dirZ);
        if (len < 1e-4f) {
            dirX = 0f;
            dirZ = 1f;
            len = 1f;
        }
        dirX /= len;
        dirZ /= len;

        // Lateral axis perpendicular to forward vector.
        float perpX = -dirZ;
        float perpZ = dirX;

        // Scripted lateral offset pattern: 0, -0.38, +0.38, -0.55, +0.55...
        float[] lateralSlots = new float[]{0f, -0.36f, 0.36f, -0.54f, 0.54f};
        float slotOffset = lateralSlots[spawnIndexInWave % lateralSlots.length];

        float spawnForwardDist = 0.25f;
        float spawnX = dirX * spawnForwardDist + perpX * slotOffset;
        float spawnZ = dirZ * spawnForwardDist + perpZ * slotOffset;
        float spawnY = 0.32f + (spawnIndexInWave % 2) * 0.08f;

        // Escalating wave stats (deterministic).
        int health;
        float speed;
        if (waveNumber == 1) {
            health = 50;
            speed = 0.42f;
        } else if (waveNumber == 2) {
            health = 75;
            speed = 0.54f;
        } else {
            health = 100;
            speed = 0.62f;
        }

        float weaveAmp = 0.14f + (waveNumber - 1) * 0.05f;
        float weaveFreq = 2.0f + (spawnIndexInWave % 3) * 0.45f;
        float phase = spawnIndexInWave * 1.15f;

        return new Alien(
                nextAlienId++,
                Alien.AlienType.NORMAL,
                spawnX,
                spawnY,
                spawnZ,
                attackZone.x,
                0.30f,
                attackZone.z,
                health,
                speed,
                GameConfig.NORMAL_ALIEN_DAMAGE,
                GameConfig.NORMAL_ALIEN_RADIUS,
                GameConfig.NORMAL_ALIEN_SCORE,
                1.0f,
                weaveAmp,
                weaveFreq,
                phase
        );
    }

    /**
     * Spawns the final-wave Boss Alien directly out of the portal core.
     */
    public Alien spawnBossAlien(Vector3 attackZone) {
        float dirX = attackZone.x;
        float dirZ = attackZone.z;
        float len = (float) Math.sqrt(dirX * dirX + dirZ * dirZ);
        if (len < 1e-4f) {
            dirX = 0f;
            dirZ = 1f;
            len = 1f;
        }
        dirX /= len;
        dirZ /= len;

        float spawnX = dirX * 0.20f;
        float spawnZ = dirZ * 0.20f;
        float spawnY = 0.50f;

        return new Alien(
                nextAlienId++,
                Alien.AlienType.BOSS,
                spawnX,
                spawnY,
                spawnZ,
                attackZone.x,
                0.42f,
                attackZone.z,
                GameConfig.BOSS_ALIEN_HEALTH,
                GameConfig.BOSS_ALIEN_SPEED,
                GameConfig.BOSS_ALIEN_DAMAGE,
                GameConfig.BOSS_ALIEN_RADIUS,
                GameConfig.BOSS_ALIEN_SCORE,
                1.85f,
                0.24f,
                1.4f,
                0f
        );
    }
}
