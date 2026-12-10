package com.alieninvaders.core;

/**
 * Reusable 3D laser projectile in anchor-local coordinates.
 * Pooled inside GameManager to prevent per-shot allocations.
 */
public class Bullet {

    private final Vector3 position = new Vector3();
    private final Vector3 previousPosition = new Vector3();
    private final Vector3 direction = new Vector3();

    private float speed;
    private float ageSeconds;
    private float maxLifetimeSeconds;
    private float collisionRadius;
    private int damage;
    private boolean active;

    public Bullet() {
        this.active = false;
    }

    /**
     * Activates this pooled projectile from the given origin and aim direction.
     */
    public void activate(
            float originX,
            float originY,
            float originZ,
            float dirX,
            float dirY,
            float dirZ,
            float speed,
            float maxLifetimeSeconds,
            float collisionRadius,
            int damage) {
        this.position.set(originX, originY, originZ);
        this.previousPosition.set(originX, originY, originZ);
        this.direction.set(dirX, dirY, dirZ);
        this.direction.normalize();
        if (this.direction.lengthSquared() < 1e-6f) {
            this.direction.set(0f, 0f, -1f);
        }
        this.speed = speed;
        this.ageSeconds = 0f;
        this.maxLifetimeSeconds = maxLifetimeSeconds;
        this.collisionRadius = collisionRadius;
        this.damage = damage;
        this.active = true;
    }

    /**
     * Advances projectile motion along its 3D ray and deactivates when lifetime expires.
     */
    public void update(float deltaSeconds) {
        if (!active || deltaSeconds <= 0f) {
            return;
        }
        previousPosition.set(position);
        float distance = speed * deltaSeconds;
        position.x += direction.x * distance;
        position.y += direction.y * distance;
        position.z += direction.z * distance;

        ageSeconds += deltaSeconds;
        if (ageSeconds >= maxLifetimeSeconds) {
            active = false;
        }
    }

    public void deactivate() {
        this.active = false;
    }

    public boolean isActive() {
        return active;
    }

    public Vector3 getPosition() {
        return position;
    }

    public Vector3 getPreviousPosition() {
        return previousPosition;
    }

    public Vector3 getDirection() {
        return direction;
    }

    public float getCollisionRadius() {
        return collisionRadius;
    }

    public int getDamage() {
        return damage;
    }

    public float getAgeSeconds() {
        return ageSeconds;
    }
}
