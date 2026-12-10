package com.alieninvaders.core;

/**
 * Lifecycle states of an AlienInvaders AR gameplay session.
 */
public enum GameState {
    /** Scanning environment for a horizontal plane. */
    SCANNING,
    /** Horizontal plane found; reticle visible, waiting for user tap to place portal. */
    READY_TO_PLACE,
    /** Portal anchored; alien waves are active. */
    PLAYING,
    /** Gameplay temporarily paused. */
    PAUSED,
    /** All three waves including the Boss defeated. */
    VICTORY,
    /** Player health reached zero. */
    GAME_OVER
}
