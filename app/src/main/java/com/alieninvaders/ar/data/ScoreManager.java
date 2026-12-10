package com.alieninvaders.ar.data;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Persists high score and player preferences offline via SharedPreferences.
 */
public final class ScoreManager {

    private static final String PREFS_NAME = "alien_invaders_ar_prefs";
    private static final String KEY_BEST_SCORE = "best_score";
    private static final String KEY_SOUND_ENABLED = "sound_enabled";
    private static final String KEY_GAMES_PLAYED = "games_played";

    private final SharedPreferences prefs;

    public ScoreManager(Context context) {
        this.prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public int getBestScore() {
        return prefs.getInt(KEY_BEST_SCORE, 0);
    }

    /**
     * Saves score if it beats the stored best score.
     *
     * @return true if a new best score was recorded
     */
    public boolean saveBestScoreIfHigher(int score) {
        int currentBest = getBestScore();
        if (score > currentBest) {
            prefs.edit().putInt(KEY_BEST_SCORE, score).apply();
            return true;
        }
        return false;
    }

    public boolean isSoundEnabled() {
        return prefs.getBoolean(KEY_SOUND_ENABLED, true);
    }

    public void setSoundEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_SOUND_ENABLED, enabled).apply();
    }

    public int getGamesPlayed() {
        return prefs.getInt(KEY_GAMES_PLAYED, 0);
    }

    public void incrementGamesPlayed() {
        prefs.edit().putInt(KEY_GAMES_PLAYED, getGamesPlayed() + 1).apply();
    }
}
