package com.alieninvaders.core;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class CollisionAndBulletTest {

    @Test
    public void bulletTravelsAndExpiresAfterMaxLifetime() {
        Bullet bullet = new Bullet();
        bullet.activate(0f, 0.3f, 2.0f, 0f, 0f, -1f, 6.0f, 1.0f, 0.15f, 25);

        assertTrue(bullet.isActive());
        bullet.update(0.5f);
        assertTrue(bullet.isActive());
        assertTrue(bullet.getPosition().z < 0f);

        bullet.update(0.6f);
        assertFalse("Bullet must deactivate once lifetime is exceeded", bullet.isActive());
    }

    @Test
    public void sweptCollisionDetectsFastBulletHittingAlien() {
        Bullet bullet = new Bullet();
        bullet.activate(0f, 0.3f, 2.0f, 0f, 0f, -1f, 10.0f, 2.0f, 0.15f, 50);

        AlienSpawner spawner = new AlienSpawner();
        Alien alien = spawner.spawnNormalAlien(1, 0, new Vector3(0f, 0.3f, 2.0f));
        // Place alien directly in the bullet path at z = 1.0
        alien.getPosition().set(0f, 0.3f, 1.0f);

        List<Alien> aliens = new ArrayList<>();
        aliens.add(alien);

        // Single step moves bullet from z=2.0 past z=1.0 to z=0.0
        bullet.update(0.2f);

        AtomicInteger hitCount = new AtomicInteger(0);
        CollisionManager cm = new CollisionManager();
        cm.checkCollisions(
                new Bullet[]{bullet},
                aliens,
                new Vector3(0f, 0.3f, 5.0f),
                0.5f,
                new CollisionManager.CollisionHandler() {
                    @Override
                    public void onBulletHitAlien(Bullet b, Alien a, boolean defeated) {
                        hitCount.incrementAndGet();
                    }

                    @Override
                    public void onAlienReachedAttackZone(Alien a) {
                    }
                });

        assertEquals(1, hitCount.get());
        assertFalse("Bullet must deactivate on hit", bullet.isActive());
        assertFalse("50 damage kills Wave 1 normal alien", alien.isAlive());
    }
}
