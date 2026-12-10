package com.alieninvaders.core;

/**
 * Manages player health and survival state.
 */
public class PlayerManager {

    private final int maxHealth;
    private int health;

    public PlayerManager() {
        this(GameConfig.PLAYER_INITIAL_HEALTH);
    }

    public PlayerManager(int maxHealth) {
        this.maxHealth = Math.max(1, maxHealth);
        this.health = this.maxHealth;
    }

    public void reset() {
        this.health = this.maxHealth;
    }

    /**
     * Applies damage to the player, clamping health to [0, maxHealth].
     *
     * @return actual damage applied
     */
    public int takeDamage(int amount) {
        if (amount <= 0 || health <= 0) {
            return 0;
        }
        int previous = health;
        health = Math.max(0, health - amount);
        return previous - health;
    }

    /**
     * Restores shield health between waves without exceeding maxHealth.
     *
     * @return actual health restored
     */
    public int heal(int amount) {
        if (amount <= 0 || health <= 0 || health >= maxHealth) {
            return 0;
        }
        int previous = health;
        health = Math.min(maxHealth, health + amount);
        return health - previous;
    }

    public int getHealth() {
        return health;
    }

    public int getMaxHealth() {
        return maxHealth;
    }

    public float getHealthFraction() {
        return (float) health / (float) maxHealth;
    }

    public boolean isDead() {
        return health <= 0;
    }
}
