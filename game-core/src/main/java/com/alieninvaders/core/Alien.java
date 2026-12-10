package com.alieninvaders.core;

/**
 * Represents a single alien invader (normal or boss) in anchor-local 3D space.
 * Uses deterministic scripted movement only (no AI/ML).
 */
public class Alien {

    public enum AlienType {
        NORMAL,
        BOSS
    }

    private final int id;
    private final AlienType type;
    private final Vector3 position = new Vector3();
    private final Vector3 spawnPosition = new Vector3();
    private final Vector3 targetPosition = new Vector3();

    private final float baseSpeed;
    private final float collisionRadius;
    private final int maxHealth;
    private int health;
    private final int attackDamage;
    private final int scoreValue;
    private final float scale;

    private final float weaveAmplitude;
    private final float weaveFrequency;
    private final float phaseOffset;

    private float ageSeconds;
    private float hitFlashSeconds;
    private float progress; // 0.0 at spawn -> 1.0 at attack zone
    private float totalPathDistance;

    private boolean alive;
    private boolean attackTriggered;

    public Alien(
            int id,
            AlienType type,
            float spawnX,
            float spawnY,
            float spawnZ,
            float targetX,
            float targetY,
            float targetZ,
            int maxHealth,
            float baseSpeed,
            int attackDamage,
            float collisionRadius,
            int scoreValue,
            float scale,
            float weaveAmplitude,
            float weaveFrequency,
            float phaseOffset) {
        this.id = id;
        this.type = type;
        this.spawnPosition.set(spawnX, spawnY, spawnZ);
        this.position.set(spawnX, spawnY, spawnZ);
        this.targetPosition.set(targetX, targetY, targetZ);
        this.maxHealth = maxHealth;
        this.health = maxHealth;
        this.baseSpeed = baseSpeed;
        this.attackDamage = attackDamage;
        this.collisionRadius = collisionRadius;
        this.scoreValue = scoreValue;
        this.scale = scale;
        this.weaveAmplitude = weaveAmplitude;
        this.weaveFrequency = weaveFrequency;
        this.phaseOffset = phaseOffset;
        this.alive = true;
        this.attackTriggered = false;
        this.ageSeconds = 0f;
        this.hitFlashSeconds = 0f;
        this.progress = 0f;

        float dx = targetX - spawnX;
        float dz = targetZ - spawnZ;
        this.totalPathDistance = Math.max(0.25f, (float) Math.sqrt(dx * dx + dz * dz));
    }

    /**
     * Advances scripted deterministic movement along the path from portal to attack zone.
     */
    public void update(float deltaSeconds) {
        if (!alive || deltaSeconds <= 0f) {
            return;
        }

        ageSeconds += deltaSeconds;
        if (hitFlashSeconds > 0f) {
            hitFlashSeconds = Math.max(0f, hitFlashSeconds - deltaSeconds);
        }

        float stepProgress = (baseSpeed * deltaSeconds) / totalPathDistance;
        progress = Math.min(1.0f, progress + stepProgress);

        float dirX = targetPosition.x - spawnPosition.x;
        float dirZ = targetPosition.z - spawnPosition.z;
        float baseX = spawnPosition.x + dirX * progress;
        float baseZ = spawnPosition.z + dirZ * progress;

        // Perpendicular unit vector on XZ plane for scripted sinusoidal weave.
        float invLen = 1.0f / totalPathDistance;
        float perpX = -dirZ * invLen;
        float perpZ = dirX * invLen;

        // Dampen weave near the attack zone so the alien converges cleanly.
        float weaveDamping = 1.0f - (progress * 0.65f);
        float lateralOffset = (float) Math.sin(ageSeconds * weaveFrequency + phaseOffset)
                * weaveAmplitude * weaveDamping;

        float hoverBob = (float) Math.sin(ageSeconds * 3.2f + phaseOffset) * (type == AlienType.BOSS ? 0.08f : 0.05f);
        float baseY = spawnPosition.y + (targetPosition.y - spawnPosition.y) * progress;

        position.set(
                baseX + perpX * lateralOffset,
                baseY + hoverBob,
                baseZ + perpZ * lateralOffset
        );
    }

    /**
     * Applies projectile damage and returns true if this hit defeated the alien.
     */
    public boolean applyDamage(int damage) {
        if (!alive || damage <= 0) {
            return false;
        }
        health = Math.max(0, health - damage);
        hitFlashSeconds = 0.16f;
        if (health == 0) {
            alive = false;
            return true;
        }
        return false;
    }

    /**
     * Marks that this alien reached the player's attack zone and removes it from play
     * to prevent repeated per-frame damage.
     */
    public boolean triggerAttackOnce() {
        if (!alive || attackTriggered) {
            return false;
        }
        attackTriggered = true;
        alive = false;
        return true;
    }

    public int getId() {
        return id;
    }

    public AlienType getType() {
        return type;
    }

    public boolean isBoss() {
        return type == AlienType.BOSS;
    }

    public Vector3 getPosition() {
        return position;
    }

    public Vector3 getTargetPosition() {
        return targetPosition;
    }

    public float getBaseSpeed() {
        return baseSpeed;
    }

    public float getCollisionRadius() {
        return collisionRadius;
    }

    public int getMaxHealth() {
        return maxHealth;
    }

    public int getHealth() {
        return health;
    }

    public float getHealthFraction() {
        return maxHealth > 0 ? (float) health / (float) maxHealth : 0f;
    }

    public int getAttackDamage() {
        return attackDamage;
    }

    public int getScoreValue() {
        return scoreValue;
    }

    public float getScale() {
        return scale;
    }

    /**
     * Smooth deterministic emergence scale as the alien materializes out of the portal.
     */
    public float getRenderScale() {
        if (ageSeconds >= 0.45f) {
            return scale;
        }
        float t = Math.max(0f, ageSeconds / 0.45f);
        float smooth = t * t * (3.0f - 2.0f * t);
        return scale * (0.20f + 0.80f * smooth);
    }

    public float getAgeSeconds() {
        return ageSeconds;
    }

    public boolean isHitFlashing() {
        return hitFlashSeconds > 0f;
    }

    public boolean isAlive() {
        return alive;
    }

    public boolean isAttackTriggered() {
        return attackTriggered;
    }

    public float getProgress() {
        return progress;
    }

    /**
     * Computes yaw angle (radians) facing the attack target for 3D rendering.
     */
    public float getFacingYawRadians() {
        float dx = targetPosition.x - position.x;
        float dz = targetPosition.z - position.z;
        return (float) Math.atan2(dx, dz);
    }
}
