package com.alieninvaders.core;

/**
 * Callback interface allowing platform layers (Android audio, HUD, VFX)
 * to react to pure-Java engine events without coupling game-core to Android.
 */
public interface GameEventListener {
    void onLaserFired(float x, float y, float z);

    void onAlienSpawned(Alien alien);

    void onBossSpawned(Alien boss);

    void onAlienHit(Alien alien, float hitX, float hitY, float hitZ);

    void onAlienDestroyed(Alien alien, int pointsAwarded);

    void onPlayerDamaged(int damage, int remainingHealth);

    void onWaveStarted(int waveNumber);

    void onScoreChanged(int newScore);

    void onVictory(int finalScore, float elapsedSeconds);

    void onGameOver(int finalScore, float elapsedSeconds);
}
