package com.alieninvaders.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Pure Java master game engine coordinating state, waves, aliens, pooled bullets,
 * deterministic collisions, player health, score, and game timer.
 */
public class GameManager implements CollisionManager.CollisionHandler {

    private final PlayerManager playerManager = new PlayerManager();
    private final WaveManager waveManager = new WaveManager();
    private final AlienSpawner alienSpawner = new AlienSpawner();
    private final CollisionManager collisionManager = new CollisionManager();

    private final Bullet[] bulletPool = new Bullet[GameConfig.BULLET_POOL_SIZE];
    private final List<Alien> activeAliens = new ArrayList<>(GameConfig.MAX_SIMULTANEOUS_ALIENS);
    private final Vector3 attackZone = new Vector3(0f, 0.30f, GameConfig.DEFAULT_ATTACK_ZONE_DISTANCE);

    private GameState state = GameState.SCANNING;
    private GameEventListener listener;

    private int score = 0;
    private int aliensDefeated = 0;
    private int shotsFired = 0;
    private int shotsHit = 0;
    private float elapsedSeconds = 0f;
    private float fireCooldownSeconds = 0f;

    public GameManager() {
        for (int i = 0; i < bulletPool.length; i++) {
            bulletPool[i] = new Bullet();
        }
    }

    public void setEventListener(GameEventListener listener) {
        this.listener = listener;
    }

    public void setScanningState(boolean planeDetected) {
        if (state == GameState.SCANNING || state == GameState.READY_TO_PLACE) {
            state = planeDetected ? GameState.READY_TO_PLACE : GameState.SCANNING;
        }
    }

    /**
     * Starts gameplay once the AR portal has been anchored on a detected horizontal plane.
     *
     * @param playerAnchorX Camera X position in anchor-local coordinates
     * @param playerAnchorY Camera Y position in anchor-local coordinates
     * @param playerAnchorZ Camera Z position in anchor-local coordinates
     */
    public void startMission(float playerAnchorX, float playerAnchorY, float playerAnchorZ) {
        // Compute attack zone in front of the player at a balanced AR distance.
        float distSq = playerAnchorX * playerAnchorX + playerAnchorZ * playerAnchorZ;
        float dist = (float) Math.sqrt(distSq);
        float targetX;
        float targetZ;
        if (dist < 1e-4f) {
            targetX = 0f;
            targetZ = GameConfig.DEFAULT_ATTACK_ZONE_DISTANCE;
        } else {
            float clampedDist = Math.max(
                    GameConfig.MIN_ATTACK_ZONE_DISTANCE,
                    Math.min(GameConfig.MAX_ATTACK_ZONE_DISTANCE, dist));
            float scale = clampedDist / dist;
            targetX = playerAnchorX * scale;
            targetZ = playerAnchorZ * scale;
        }
        attackZone.set(targetX, 0.30f, targetZ);

        resetGameplayEntities();
        state = GameState.PLAYING;
        if (listener != null) {
            listener.onScoreChanged(score);
        }
    }

    /**
     * Restarts the mission at the existing anchored portal and attack zone.
     */
    public void restartMission() {
        resetGameplayEntities();
        state = GameState.PLAYING;
        if (listener != null) {
            listener.onScoreChanged(score);
        }
    }

    /**
     * Resets back to scanning state (e.g., if anchor is cleared).
     */
    public void resetToScanning() {
        resetGameplayEntities();
        state = GameState.SCANNING;
    }

    private void resetGameplayEntities() {
        playerManager.reset();
        waveManager.reset();
        alienSpawner.reset();
        activeAliens.clear();
        for (int i = 0; i < bulletPool.length; i++) {
            bulletPool[i].deactivate();
        }
        score = 0;
        aliensDefeated = 0;
        shotsFired = 0;
        shotsHit = 0;
        elapsedSeconds = 0f;
        fireCooldownSeconds = 0f;
    }

    public void pause() {
        if (state == GameState.PLAYING) {
            state = GameState.PAUSED;
        }
    }

    public void resume() {
        if (state == GameState.PAUSED) {
            state = GameState.PLAYING;
        }
    }

    /**
     * Main simulation step called each frame.
     */
    public void update(float deltaSeconds) {
        if (state != GameState.PLAYING || deltaSeconds <= 0f) {
            return;
        }

        // Clamp large frame spikes (e.g. after resume) to keep simulation deterministic.
        float dt = Math.min(deltaSeconds, 0.1f);
        elapsedSeconds += dt;

        if (fireCooldownSeconds > 0f) {
            fireCooldownSeconds = Math.max(0f, fireCooldownSeconds - dt);
        }

        if (waveManager.consumeWaveJustStarted()) {
            int waveNum = waveManager.getCurrentWaveNumber();
            if (waveNum > 1) {
                playerManager.heal(10);
            }
            if (listener != null) {
                listener.onWaveStarted(waveNum);
            }
        }

        // Spawn next alien if wave schedule permits.
        Alien spawned = waveManager.update(dt, activeAliens.size(), alienSpawner, attackZone);
        if (spawned != null) {
            activeAliens.add(spawned);
            if (listener != null) {
                if (spawned.isBoss()) {
                    listener.onBossSpawned(spawned);
                } else {
                    listener.onAlienSpawned(spawned);
                }
            }
        }

        // Update active aliens.
        for (int i = 0; i < activeAliens.size(); i++) {
            activeAliens.get(i).update(dt);
        }

        // Update active pooled bullets.
        for (int i = 0; i < bulletPool.length; i++) {
            if (bulletPool[i].isActive()) {
                bulletPool[i].update(dt);
            }
        }

        // Run collision checks.
        collisionManager.checkCollisions(
                bulletPool,
                activeAliens,
                attackZone,
                GameConfig.ATTACK_ZONE_RADIUS,
                this);

        // Remove dead or triggered aliens without allocating new lists.
        for (int i = activeAliens.size() - 1; i >= 0; i--) {
            if (!activeAliens.get(i).isAlive()) {
                activeAliens.remove(i);
            }
        }

        // Check loss or victory transitions.
        if (playerManager.isDead()) {
            state = GameState.GAME_OVER;
            if (listener != null) {
                listener.onGameOver(score, elapsedSeconds);
            }
            return;
        }

        // Re-check wave completion immediately after removals on this tick.
        if (waveManager.checkCompletion(activeAliens.size(), 0f) && activeAliens.isEmpty()) {
            state = GameState.VICTORY;
            if (listener != null) {
                listener.onVictory(score, elapsedSeconds);
            }
        }
    }

    /**
     * Fires a pooled laser bolt from the camera origin along the camera's forward aim vector.
     *
     * @return true if a projectile was fired; false if on cooldown, paused, or pool exhausted
     */
    public boolean fireBullet(
            float originX,
            float originY,
            float originZ,
            float dirX,
            float dirY,
            float dirZ) {
        if (state != GameState.PLAYING || fireCooldownSeconds > 0f) {
            return false;
        }

        Bullet slot = findFreeBulletSlot();
        if (slot == null) {
            return false;
        }

        slot.activate(
                originX,
                originY,
                originZ,
                dirX,
                dirY,
                dirZ,
                GameConfig.BULLET_SPEED,
                GameConfig.BULLET_LIFETIME_SECONDS,
                GameConfig.BULLET_COLLISION_RADIUS,
                GameConfig.BULLET_DAMAGE);
        fireCooldownSeconds = GameConfig.FIRE_COOLDOWN_SECONDS;
        shotsFired++;

        if (listener != null) {
            listener.onLaserFired(originX, originY, originZ);
        }
        return true;
    }

    private Bullet findFreeBulletSlot() {
        for (int i = 0; i < bulletPool.length; i++) {
            if (!bulletPool[i].isActive()) {
                return bulletPool[i];
            }
        }
        return null;
    }

    @Override
    public void onBulletHitAlien(Bullet bullet, Alien alien, boolean defeated) {
        shotsHit++;
        if (listener != null) {
            Vector3 p = bullet.getPosition();
            listener.onAlienHit(alien, p.x, p.y, p.z);
        }
        if (defeated) {
            aliensDefeated++;
            int points = alien.getScoreValue();
            score += points;
            if (listener != null) {
                listener.onAlienDestroyed(alien, points);
                listener.onScoreChanged(score);
            }
        }
    }

    @Override
    public void onAlienReachedAttackZone(Alien alien) {
        int damage = playerManager.takeDamage(alien.getAttackDamage());
        if (damage > 0 && listener != null) {
            listener.onPlayerDamaged(damage, playerManager.getHealth());
        }
    }

    public GameState getState() {
        return state;
    }

    public PlayerManager getPlayerManager() {
        return playerManager;
    }

    public WaveManager getWaveManager() {
        return waveManager;
    }

    public List<Alien> getActiveAliens() {
        return Collections.unmodifiableList(activeAliens);
    }

    public Bullet[] getBulletPool() {
        return bulletPool;
    }

    public Vector3 getAttackZone() {
        return attackZone;
    }

    public int getScore() {
        return score;
    }

    public int getAliensDefeated() {
        return aliensDefeated;
    }

    public int getShotsFired() {
        return shotsFired;
    }

    public int getShotsHit() {
        return shotsHit;
    }

    public int getAccuracyPercent() {
        if (shotsFired <= 0) {
            return 0;
        }
        return Math.min(100, Math.round((shotsHit * 100.0f) / shotsFired));
    }

    public float getElapsedSeconds() {
        return elapsedSeconds;
    }
}
