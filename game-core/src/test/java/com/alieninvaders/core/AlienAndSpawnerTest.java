package com.alieninvaders.core;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class AlienAndSpawnerTest {

    @Test
    public void normalAlienMovesDeterministicallyTowardAttackZone() {
        AlienSpawner spawner = new AlienSpawner();
        Vector3 attackZone = new Vector3(0f, 0.30f, 2.2f);
        Alien alien = spawner.spawnNormalAlien(1, 0, attackZone);

        float initialDistSq = alien.getPosition().distanceSquared(attackZone);
        for (int i = 0; i < 20; i++) {
            alien.update(0.05f);
        }
        float afterDistSq = alien.getPosition().distanceSquared(attackZone);

        assertTrue("Alien must advance closer to attack zone", afterDistSq < initialDistSq);
        assertEquals(Alien.AlienType.NORMAL, alien.getType());
        assertFalse(alien.isBoss());
        assertEquals(alien.getScale(), alien.getRenderScale(), 1e-4f);
    }

    @Test
    public void alienHealthAndSingleAttackGuardWorkCorrectly() {
        AlienSpawner spawner = new AlienSpawner();
        Alien alien = spawner.spawnNormalAlien(1, 1, new Vector3(0f, 0.30f, 2.0f));

        assertEquals(50, alien.getHealth());
        assertFalse(alien.applyDamage(25));
        assertTrue(alien.isAlive());
        assertTrue(alien.isHitFlashing());

        assertTrue(alien.applyDamage(25));
        assertFalse(alien.isAlive());
        assertEquals(0, alien.getHealth());

        // Trigger attack on a fresh alien only once.
        Alien attacker = spawner.spawnNormalAlien(1, 2, new Vector3(0f, 0.30f, 2.0f));
        assertTrue(attacker.triggerAttackOnce());
        assertFalse("Second trigger must be rejected to avoid repeated damage", attacker.triggerAttackOnce());
    }

    @Test
    public void bossAlienHasHigherHealthDamageScaleAndRadius() {
        AlienSpawner spawner = new AlienSpawner();
        Vector3 zone = new Vector3(0f, 0.30f, 2.2f);
        Alien normal = spawner.spawnNormalAlien(3, 0, zone);
        Alien boss = spawner.spawnBossAlien(zone);

        assertTrue(boss.isBoss());
        assertTrue(boss.getMaxHealth() > normal.getMaxHealth());
        assertTrue(boss.getAttackDamage() > normal.getAttackDamage());
        assertTrue(boss.getCollisionRadius() > normal.getCollisionRadius());
        assertTrue(boss.getScale() > normal.getScale());
        assertEquals(GameConfig.BOSS_ALIEN_SCORE, boss.getScoreValue());
    }
}
