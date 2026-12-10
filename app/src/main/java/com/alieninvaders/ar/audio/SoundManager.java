package com.alieninvaders.ar.audio;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.SoundPool;
import android.util.Log;

import com.alieninvaders.ar.data.ScoreManager;

import java.io.IOException;

/**
 * Offline SoundPool audio manager loading original synthesized WAV effects from assets/sounds/.
 */
public final class SoundManager {

    private static final String TAG = "SoundManager";

    private final SoundPool soundPool;
    private final ScoreManager scoreManager;

    private int portalSoundId;
    private int laserSoundId;
    private int spawnSoundId;
    private int hitSoundId;
    private int bossSoundId;
    private int victorySoundId;
    private int gameOverSoundId;
    private boolean released;

    public SoundManager(Context context, ScoreManager scoreManager) {
        this.scoreManager = scoreManager;

        AudioAttributes attrs = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();

        this.soundPool = new SoundPool.Builder()
                .setMaxStreams(6)
                .setAudioAttributes(attrs)
                .build();

        portalSoundId = loadSound(context, "sounds/portal_activate.wav");
        laserSoundId = loadSound(context, "sounds/laser.wav");
        spawnSoundId = loadSound(context, "sounds/alien_spawn.wav");
        hitSoundId = loadSound(context, "sounds/hit.wav");
        bossSoundId = loadSound(context, "sounds/boss_spawn.wav");
        victorySoundId = loadSound(context, "sounds/victory.wav");
        gameOverSoundId = loadSound(context, "sounds/game_over.wav");
    }

    private int loadSound(Context context, String assetPath) {
        try (AssetFileDescriptor afd = context.getAssets().openFd(assetPath)) {
            return soundPool.load(afd, 1);
        } catch (IOException e) {
            Log.w(TAG, "Unable to load sound asset: " + assetPath, e);
            return 0;
        }
    }

    public void playPortalActivate() {
        play(portalSoundId, 0.90f);
    }

    public void playLaser() {
        play(laserSoundId, 0.75f);
    }

    public void playAlienSpawn() {
        play(spawnSoundId, 0.65f);
    }

    public void playHit() {
        play(hitSoundId, 0.85f);
    }

    public void playBossSpawn() {
        play(bossSoundId, 1.0f);
    }

    public void playVictory() {
        play(victorySoundId, 1.0f);
    }

    public void playGameOver() {
        play(gameOverSoundId, 1.0f);
    }

    private void play(int soundId, float volume) {
        if (released || soundId == 0 || !scoreManager.isSoundEnabled()) {
            return;
        }
        soundPool.play(soundId, volume, volume, 1, 0, 1.0f);
    }

    public void release() {
        if (!released) {
            released = true;
            soundPool.release();
        }
    }
}
