package com.alieninvaders.ar.ui;

import android.content.Context;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.alieninvaders.ar.R;
import com.alieninvaders.core.GameConfig;
import com.alieninvaders.core.GameState;
import com.google.ar.core.TrackingFailureReason;

import java.util.Locale;

/**
 * Manages all HUD views, scanning instructions, combat stats, alerts, and pause overlay
 * inside ARGameActivity.
 */
public final class GameHUD {

    public interface HudActions {
        void onFireClicked();

        void onPauseClicked();

        void onResumeClicked();

        void onRestartClicked();

        void onToggleSoundClicked();

        void onHomeClicked();
    }

    private final Context context;
    private final View scanningPanel;
    private final TextView tvScanStatus;
    private final TextView tvPlaneIndicator;
    private final TextView tvPlacementPrompt;

    private final View combatHudGroup;
    private final ProgressBar progressHealth;
    private final TextView tvHealth;
    private final TextView tvScore;
    private final TextView tvWave;
    private final TextView tvTimer;
    private final ImageView ivCrosshair;
    private final Button btnFire;
    private final ImageButton btnPause;

    private final TextView tvTrackingWarning;
    private final TextView tvWaveAlert;
    private final View viewDamageFlash;
    private final View layoutPauseOverlay;
    private final Button btnToggleSoundPause;

    private long alertClearTimestampMs = 0L;
    private long flashClearTimestampMs = 0L;

    public GameHUD(View rootView, HudActions actions, boolean initialSoundEnabled) {
        this.context = rootView.getContext();
        scanningPanel = rootView.findViewById(R.id.layoutScanningPanel);
        tvScanStatus = rootView.findViewById(R.id.tvScanStatus);
        tvPlaneIndicator = rootView.findViewById(R.id.tvPlaneIndicator);
        tvPlacementPrompt = rootView.findViewById(R.id.tvPlacementPrompt);

        combatHudGroup = rootView.findViewById(R.id.layoutCombatHud);
        progressHealth = rootView.findViewById(R.id.progressHealth);
        tvHealth = rootView.findViewById(R.id.tvHealth);
        tvScore = rootView.findViewById(R.id.tvScore);
        tvWave = rootView.findViewById(R.id.tvWave);
        tvTimer = rootView.findViewById(R.id.tvTimer);
        ivCrosshair = rootView.findViewById(R.id.ivCrosshair);
        btnFire = rootView.findViewById(R.id.btnFire);
        btnPause = rootView.findViewById(R.id.btnPause);

        tvTrackingWarning = rootView.findViewById(R.id.tvTrackingWarning);
        tvWaveAlert = rootView.findViewById(R.id.tvWaveAlert);
        viewDamageFlash = rootView.findViewById(R.id.viewDamageFlash);
        layoutPauseOverlay = rootView.findViewById(R.id.layoutPauseOverlay);
        btnToggleSoundPause = rootView.findViewById(R.id.btnToggleSoundPause);
        updateSoundLabel(initialSoundEnabled);

        progressHealth.setMax(GameConfig.PLAYER_INITIAL_HEALTH);
        progressHealth.setProgress(GameConfig.PLAYER_INITIAL_HEALTH);

        btnFire.setOnClickListener(v -> {
            v.animate().cancel();
            v.setScaleX(0.90f);
            v.setScaleY(0.90f);
            v.animate().scaleX(1.0f).scaleY(1.0f).setDuration(110).start();
            actions.onFireClicked();
        });
        btnPause.setOnClickListener(v -> actions.onPauseClicked());

        rootView.findViewById(R.id.btnResume).setOnClickListener(v -> actions.onResumeClicked());
        rootView.findViewById(R.id.btnRestartPause).setOnClickListener(v -> actions.onRestartClicked());
        btnToggleSoundPause.setOnClickListener(v -> actions.onToggleSoundClicked());
        rootView.findViewById(R.id.btnHomePause).setOnClickListener(v -> actions.onHomeClicked());
    }

    public void updateSoundLabel(boolean soundEnabled) {
        btnToggleSoundPause.setText(soundEnabled ? R.string.sound_on : R.string.sound_off);
    }

    public void updateState(
            GameState state,
            boolean planeDetected,
            boolean cameraTracking,
            TrackingFailureReason failureReason,
            int health,
            int score,
            int wave,
            int totalWaves,
            float elapsedSeconds) {
        long now = System.currentTimeMillis();

        // Tracking loss banner
        if (!cameraTracking) {
            tvTrackingWarning.setVisibility(View.VISIBLE);
            tvTrackingWarning.setText(describeTrackingFailure(failureReason));
        } else {
            tvTrackingWarning.setVisibility(View.GONE);
        }

        // Scanning vs Combat visibility
        boolean isSetup = (state == GameState.SCANNING || state == GameState.READY_TO_PLACE);
        scanningPanel.setVisibility(isSetup ? View.VISIBLE : View.GONE);
        combatHudGroup.setVisibility(isSetup ? View.GONE : View.VISIBLE);
        ivCrosshair.setVisibility(state == GameState.PLAYING ? View.VISIBLE : View.GONE);
        layoutPauseOverlay.setVisibility(state == GameState.PAUSED ? View.VISIBLE : View.GONE);

        if (isSetup) {
            if (planeDetected) {
                tvScanStatus.setText(R.string.status_surface_locked);
                tvPlaneIndicator.setText(R.string.plane_indicator_detected);
                tvPlaneIndicator.setBackgroundResource(R.drawable.bg_badge_ready);
                tvPlacementPrompt.setVisibility(View.VISIBLE);
                tvPlacementPrompt.setText(R.string.prompt_tap_to_place);
            } else {
                tvScanStatus.setText(R.string.status_scanning_surface);
                tvPlaneIndicator.setText(R.string.plane_indicator_searching);
                tvPlaneIndicator.setBackgroundResource(R.drawable.bg_badge_scanning);
                tvPlacementPrompt.setVisibility(View.VISIBLE);
                tvPlacementPrompt.setText(R.string.prompt_move_phone_slowly);
            }
        } else {
            int clampedHealth = Math.max(0, health);
            progressHealth.setProgress(clampedHealth);
            tvHealth.setText(String.format(Locale.US, "%d HP", clampedHealth));
            int healthColorRes = clampedHealth > 60
                    ? R.color.neon_green
                    : (clampedHealth > 30 ? R.color.neon_amber : R.color.neon_red);
            tvHealth.setTextColor(ContextCompat.getColor(context, healthColorRes));
            tvScore.setText(String.format(Locale.US, "SCORE %d", score));
            tvWave.setText(String.format(Locale.US, "WAVE %d/%d", wave, totalWaves));

            int totalSec = Math.max(0, (int) elapsedSeconds);
            int mins = totalSec / 60;
            int secs = totalSec % 60;
            tvTimer.setText(String.format(Locale.US, "%02d:%02d", mins, secs));
        }

        if (tvWaveAlert.getVisibility() == View.VISIBLE && now >= alertClearTimestampMs) {
            tvWaveAlert.setVisibility(View.GONE);
        }
        if (viewDamageFlash.getVisibility() == View.VISIBLE && now >= flashClearTimestampMs) {
            viewDamageFlash.setVisibility(View.GONE);
        }
    }

    public void showWaveAlert(String message, boolean isBoss) {
        tvWaveAlert.setText(message);
        tvWaveAlert.setBackgroundResource(isBoss ? R.drawable.bg_badge_danger : R.drawable.bg_badge_ready);
        tvWaveAlert.setAlpha(0f);
        tvWaveAlert.setScaleX(0.92f);
        tvWaveAlert.setScaleY(0.92f);
        tvWaveAlert.setVisibility(View.VISIBLE);
        tvWaveAlert.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(180).start();
        alertClearTimestampMs = System.currentTimeMillis() + (isBoss ? 3200L : 2000L);
    }

    public void showDamageFlash() {
        viewDamageFlash.setVisibility(View.VISIBLE);
        flashClearTimestampMs = System.currentTimeMillis() + 240L;
    }

    private String describeTrackingFailure(TrackingFailureReason reason) {
        if (reason == null) {
            return "Tracking lost — move device slowly.";
        }
        switch (reason) {
            case INSUFFICIENT_LIGHT:
                return "Low light detected — move to a brighter area.";
            case EXCESSIVE_MOTION:
                return "Moving too fast — hold steady to regain tracking.";
            case INSUFFICIENT_FEATURES:
                return "Point camera at a textured floor or table surface.";
            case CAMERA_UNAVAILABLE:
                return "Camera unavailable — another app may be using it.";
            default:
                return "Re-acquiring AR tracking — scan the area slowly.";
        }
    }
}
