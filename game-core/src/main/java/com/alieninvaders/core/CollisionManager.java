package com.alieninvaders.core;

import java.util.List;

/**
 * Handles deterministic 3D collision detection:
 * 1) Swept segment-to-sphere collision for bullets vs. aliens (prevents tunneling).
 * 2) Sphere proximity collision for aliens vs. player's attack zone.
 */
public class CollisionManager {

    public interface CollisionHandler {
        void onBulletHitAlien(Bullet bullet, Alien alien, boolean defeated);

        void onAlienReachedAttackZone(Alien alien);
    }

    /**
     * Evaluates all active bullet-alien and alien-attack-zone collisions.
     */
    public void checkCollisions(
            Bullet[] bullets,
            List<Alien> aliens,
            Vector3 attackZone,
            float attackZoneRadius,
            CollisionHandler handler) {
        if (bullets != null && aliens != null) {
            for (int b = 0; b < bullets.length; b++) {
                Bullet bullet = bullets[b];
                if (bullet == null || !bullet.isActive()) {
                    continue;
                }

                for (int a = 0; a < aliens.size(); a++) {
                    Alien alien = aliens.get(a);
                    if (alien == null || !alien.isAlive()) {
                        continue;
                    }

                    if (intersectsSegmentSphere(
                            bullet.getPreviousPosition(),
                            bullet.getPosition(),
                            alien.getPosition(),
                            bullet.getCollisionRadius() + alien.getCollisionRadius())) {
                        bullet.deactivate();
                        boolean defeated = alien.applyDamage(bullet.getDamage());
                        if (handler != null) {
                            handler.onBulletHitAlien(bullet, alien, defeated);
                        }
                        break; // Single bullet hits at most one alien.
                    }
                }
            }
        }

        if (aliens != null && attackZone != null) {
            for (int a = 0; a < aliens.size(); a++) {
                Alien alien = aliens.get(a);
                if (alien == null || !alien.isAlive() || alien.isAttackTriggered()) {
                    continue;
                }

                Vector3 pos = alien.getPosition();
                // Check XZ planar distance plus vertical tolerance against attack zone.
                float dx = pos.x - attackZone.x;
                float dz = pos.z - attackZone.z;
                float planarDistSq = dx * dx + dz * dz;
                float combinedRadius = attackZoneRadius + alien.getCollisionRadius() * 0.5f;

                if (planarDistSq <= combinedRadius * combinedRadius || alien.getProgress() >= 0.999f) {
                    if (alien.triggerAttackOnce() && handler != null) {
                        handler.onAlienReachedAttackZone(alien);
                    }
                }
            }
        }
    }

    /**
     * Computes closest point on segment [segA, segB] to sphereCenter and tests radius.
     */
    public static boolean intersectsSegmentSphere(
            Vector3 segA,
            Vector3 segB,
            Vector3 sphereCenter,
            float combinedRadius) {
        float abX = segB.x - segA.x;
        float abY = segB.y - segA.y;
        float abZ = segB.z - segA.z;

        float acX = sphereCenter.x - segA.x;
        float acY = sphereCenter.y - segA.y;
        float acZ = sphereCenter.z - segA.z;

        float abLenSq = abX * abX + abY * abY + abZ * abZ;
        float t = 0f;
        if (abLenSq > 1e-8f) {
            t = (acX * abX + acY * abY + acZ * abZ) / abLenSq;
            if (t < 0f) {
                t = 0f;
            } else if (t > 1f) {
                t = 1f;
            }
        }

        float closestX = segA.x + abX * t;
        float closestY = segA.y + abY * t;
        float closestZ = segA.z + abZ * t;

        float distSq = Vector3.distanceSquared(
                closestX, closestY, closestZ,
                sphereCenter.x, sphereCenter.y, sphereCenter.z);
        return distSq <= combinedRadius * combinedRadius;
    }
}
