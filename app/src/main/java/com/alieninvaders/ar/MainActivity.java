package com.alieninvaders.ar;

import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.ValueAnimator;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.alieninvaders.ar.data.ScoreManager;
import com.google.ar.core.ArCoreApk;

import java.util.Locale;

/**
 * Sci-Fi Home Screen for AlienInvaders AR - Alien Defense Game.
 */
public class MainActivity extends AppCompatActivity {

    private ScoreManager scoreManager;
    private TextView tvBestScore;
    private TextView tvArStatus;
    private Button btnToggleSound;
    private Button btnStart;
    private ImageView ivLogo;
    private ObjectAnimator logoAnimator;
    private ObjectAnimator startPulseAnimator;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        scoreManager = new ScoreManager(this);

        tvBestScore = findViewById(R.id.tvHomeBestScore);
        tvArStatus = findViewById(R.id.tvArCoreStatus);
        btnToggleSound = findViewById(R.id.btnToggleSound);
        ivLogo = findViewById(R.id.ivLogo);

        btnStart = findViewById(R.id.btnStartGame);
        Button btnInstructions = findViewById(R.id.btnInstructions);

        btnStart.setOnClickListener(v -> {
            Intent intent = new Intent(MainActivity.this, ARGameActivity.class);
            startActivity(intent);
        });

        btnInstructions.setOnClickListener(v -> showInstructionsDialog());

        btnToggleSound.setOnClickListener(v -> {
            boolean next = !scoreManager.isSoundEnabled();
            scoreManager.setSoundEnabled(next);
            updateSoundButtonText();
        });

        checkArCoreSupport();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshStats();
        startAnimations();
    }

    @Override
    protected void onPause() {
        super.onPause();
        stopAnimations();
    }

    private void startAnimations() {
        stopAnimations();
        logoAnimator = ObjectAnimator.ofFloat(ivLogo, View.TRANSLATION_Y, -6f, 6f);
        logoAnimator.setDuration(1800);
        logoAnimator.setRepeatCount(ValueAnimator.INFINITE);
        logoAnimator.setRepeatMode(ValueAnimator.REVERSE);
        logoAnimator.setInterpolator(new AccelerateDecelerateInterpolator());
        logoAnimator.start();

        startPulseAnimator = ObjectAnimator.ofPropertyValuesHolder(
                btnStart,
                PropertyValuesHolder.ofFloat(View.SCALE_X, 1.0f, 1.03f),
                PropertyValuesHolder.ofFloat(View.SCALE_Y, 1.0f, 1.03f));
        startPulseAnimator.setDuration(1100);
        startPulseAnimator.setRepeatCount(ValueAnimator.INFINITE);
        startPulseAnimator.setRepeatMode(ValueAnimator.REVERSE);
        startPulseAnimator.start();
    }

    private void stopAnimations() {
        if (logoAnimator != null) {
            logoAnimator.cancel();
            logoAnimator = null;
        }
        if (startPulseAnimator != null) {
            startPulseAnimator.cancel();
            startPulseAnimator = null;
        }
    }

    private void refreshStats() {
        int best = scoreManager.getBestScore();
        tvBestScore.setText(String.format(Locale.US, "BEST SCORE: %d", best));
        updateSoundButtonText();
    }

    private void updateSoundButtonText() {
        btnToggleSound.setText(
                scoreManager.isSoundEnabled()
                        ? getString(R.string.sound_on)
                        : getString(R.string.sound_off));
    }

    private void checkArCoreSupport() {
        ArCoreApk.Availability availability = ArCoreApk.getInstance().checkAvailability(this);
        if (availability.isTransient()) {
            tvArStatus.setText(R.string.ar_status_checking);
            tvArStatus.postDelayed(this::checkArCoreSupport, 300);
            return;
        }
        if (availability.isSupported()) {
            tvArStatus.setText(R.string.ar_status_ready);
        } else {
            tvArStatus.setText(R.string.ar_status_unsupported);
        }
    }

    private void showInstructionsDialog() {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_instructions, null);
        AlertDialog dialog = new AlertDialog.Builder(this, R.style.SciFiDialogTheme)
                .setView(dialogView)
                .create();
        dialogView.findViewById(R.id.btnCloseInstructions).setOnClickListener(v -> dialog.dismiss());
        dialog.show();
    }
}
