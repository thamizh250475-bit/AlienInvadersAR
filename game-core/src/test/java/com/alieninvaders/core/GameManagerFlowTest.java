package com.alieninvaders.core;

import org.junit.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class GameManagerFlowTest {

    @Test
    public void scanningPauseResumeAndRestartTransitions() {
        GameManager gm = new GameManager();
        assertEquals(GameState.SCANNING, gm.getState());

        gm.setScanningState(true);
        assertEquals(GameState.READY_TO_PLACE, gm.getState());

        gm.startMission(0f, 1.3f, 2.2f);
        assertEquals(GameState.PLAYING, gm.getState());
        assertEquals(100, gm.getPlayerManager().getHealth());

        gm.pause();
        assertEquals(GameState.PAUSED, gm.getState());
        gm.update(1.0f);
        assertEquals("Timer must not advance while paused", 0f, gm.getElapsedSeconds(), 1e-4f);

        gm.resume();
        assertEquals(GameState.PLAYING, gm.getState());
        gm.update(0.05f);
        assertTrue(gm.getElapsedSeconds() > 0f);

        gm.getPlayerManager().takeDamage(40);
        assertEquals(60, gm.getPlayerManager().getHealth());

        gm.restartMission();
        assertEquals(GameState.PLAYING, gm.getState());
        assertEquals(100, gm.getPlayerManager().getHealth());
        assertEquals(0, gm.getScore());
        assertEquals(1, gm.getWaveManager().getCurrentWaveNumber());
    }

    @Test
    public void completeThreeWavesAndDefeatBossTriggersVictory() {
        GameManager gm = new GameManager();
        AtomicInteger normalSpawns = new AtomicInteger(0);
        AtomicInteger bossSpawns = new AtomicInteger(0);
        AtomicBoolean victoryReached = new AtomicBoolean(false);

        gm.setEventListener(new GameEventListener() {
            @Override
            public void onLaserFired(float x, float y, float z) {
            }

            @Override
            public void onAlienSpawned(Alien alien) {
                normalSpawns.incrementAndGet();
            }

            @Override
            public void onBossSpawned(Alien boss) {
                bossSpawns.incrementAndGet();
            }

            @Override
            public void onAlienHit(Alien alien, float hitX, float hitY, float hitZ) {
            }

            @Override
            public void onAlienDestroyed(Alien alien, int pointsAwarded) {
            }

            @Override
            public void onPlayerDamaged(int damage, int remainingHealth) {
            }

            @Override
            public void onWaveStarted(int waveNumber) {
            }

            @Override
            public void onScoreChanged(int newScore) {
            }

            @Override
            public void onVictory(int finalScore, float elapsedSeconds) {
                victoryReached.set(true);
            }

            @Override
            public void onGameOver(int finalScore, float elapsedSeconds) {
            }
        });

        gm.startMission(0f, 1.3f, 2.5f);

        // Simulate ticks; shoot each spawned alien directly at its current coordinates.
        for (int step = 0; step < 600 && gm.getState() == GameState.PLAYING; step++) {
            gm.update(0.05f);
            List<Alien> aliens = gm.getActiveAliens();
            if (!aliens.isEmpty()) {
                Alien target = aliens.get(0);
                Vector3 pos = target.getPosition();
                // Fire from just in front of the alien directly into its center.
                gm.fireBullet(pos.x, pos.y, pos.z + 0.25f, 0f, 0f, -1f);
            }
        }

        assertTrue("Victory event must fire", victoryReached.get());
        assertEquals(GameState.VICTORY, gm.getState());
        // Wave 1 (3) + Wave 2 (5) + Wave 3 (3) = 11 normal aliens, plus 1 boss
        assertEquals(11, normalSpawns.get());
        assertEquals(1, bossSpawns.get());
        int expectedScore = 11 * GameConfig.NORMAL_ALIEN_SCORE + GameConfig.BOSS_ALIEN_SCORE;
        assertEquals(expectedScore, gm.getScore());
        assertTrue("Accuracy should be positive after hits", gm.getAccuracyPercent() > 0);
        assertTrue(gm.getShotsFired() >= gm.getShotsHit());
    }

    @Test
    public void aliensReachingAttackZoneCauseGameOver() {
        GameManager gm = new GameManager();
        AtomicBoolean gameOverTriggered = new AtomicBoolean(false);
        gm.setEventListener(new GameEventListener() {
            @Override
            public void onLaserFired(float x, float y, float z) {
            }

            @Override
            public void onAlienSpawned(Alien alien) {
            }

            @Override
            public void onBossSpawned(Alien boss) {
            }

            @Override
            public void onAlienHit(Alien alien, float hitX, float hitY, float hitZ) {
            }

            @Override
            public void onAlienDestroyed(Alien alien, int pointsAwarded) {
            }

            @Override
            public void onPlayerDamaged(int damage, int remainingHealth) {
            }

            @Override
            public void onWaveStarted(int waveNumber) {
            }

            @Override
            public void onScoreChanged(int newScore) {
            }

            @Override
            public void onVictory(int finalScore, float elapsedSeconds) {
            }

            @Override
            public void onGameOver(int finalScore, float elapsedSeconds) {
                gameOverTriggered.set(true);
            }
        });

        // Short attack zone distance (1.4m) and do not shoot.
        gm.startMission(0f, 1.2f, 1.4f);
        for (int step = 0; step < 1200 && gm.getState() == GameState.PLAYING; step++) {
            gm.update(0.05f);
        }

        assertTrue("Game over must trigger when 100 HP is depleted", gameOverTriggered.get());
        assertEquals(GameState.GAME_OVER, gm.getState());
        assertEquals(0, gm.getPlayerManager().getHealth());
        assertTrue(gm.getPlayerManager().isDead());
    }
}
