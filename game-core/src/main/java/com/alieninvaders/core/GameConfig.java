package com.alieninvaders.core;

/**
 * Central gameplay tuning constants optimized for mobile AR (Vivo T4x 5G).
 */
public final class GameConfig {
    private GameConfig() {
    }

    public static final int PLAYER_INITIAL_HEALTH = 100;
    public static final int TOTAL_WAVES = 3;

    /** Cap simultaneous active aliens to maintain ~30 FPS on mid-range hardware. */
    public static final int MAX_SIMULTANEOUS_ALIENS = 6;

    /** Fixed pool size for reusable laser projectiles (zero runtime GC pressure). */
    public static final int BULLET_POOL_SIZE = 24;

    public static final float BULLET_SPEED = 6.5f;
    public static final float BULLET_LIFETIME_SECONDS = 2.2f;
    public static final float BULLET_COLLISION_RADIUS = 0.16f;
    public static final int BULLET_DAMAGE = 25;
    public static final float FIRE_COOLDOWN_SECONDS = 0.18f;

    public static final float NORMAL_ALIEN_RADIUS = 0.24f;
    public static final int NORMAL_ALIEN_DAMAGE = 15;
    public static final int NORMAL_ALIEN_SCORE = 100;

    public static final float BOSS_ALIEN_RADIUS = 0.45f;
    public static final int BOSS_ALIEN_HEALTH = 300;
    public static final int BOSS_ALIEN_DAMAGE = 35;
    public static final float BOSS_ALIEN_SPEED = 0.36f;
    public static final int BOSS_ALIEN_SCORE = 500;

    public static final float ATTACK_ZONE_RADIUS = 0.55f;
    public static final float DEFAULT_ATTACK_ZONE_DISTANCE = 2.2f;
    public static final float MIN_ATTACK_ZONE_DISTANCE = 1.4f;
    public static final float MAX_ATTACK_ZONE_DISTANCE = 3.2f;
}
