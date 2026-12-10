package com.alieninvaders.ar.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.alieninvaders.ar.ARGameActivity;
import com.alieninvaders.ar.MainActivity;
import com.alieninvaders.ar.R;
import com.alieninvaders.ar.data.ScoreManager;

import java.util.Locale;

/**
 * Displays Victory or Game Over summary, final score, persisted best score,
 * and Restart / Home actions.
 */
public class GameOverActivity extends AppCompatActivity {

    public static final String EXTRA_VICTORY = "extra_victory";
    public static final String EXTRA_FINAL_SCORE = "extra_final_score";
    public static final String EXTRA_NEW_BEST = "extra_new_best";
    public static final String EXTRA_ELAPSED_SECONDS = "extra_elapsed_seconds";
    public static final String EXTRA_ALIENS_DEFEATED = "extra_aliens_defeated";
    public static final String EXTRA_ACCURACY = "extra_accuracy";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_game_over);

        Intent intent = getIntent();
        boolean victory = intent.getBooleanExtra(EXTRA_VICTORY, false);
        int finalScore = intent.getIntExtra(EXTRA_FINAL_SCORE, 0);
        boolean isNewBest = intent.getBooleanExtra(EXTRA_NEW_BEST, false);
        float elapsedSeconds = intent.getFloatExtra(EXTRA_ELAPSED_SECONDS, 0f);
        int aliensDefeated = intent.getIntExtra(EXTRA_ALIENS_DEFEATED, 0);
        int accuracy = intent.getIntExtra(EXTRA_ACCURACY, 0);

        ScoreManager scoreManager = new ScoreManager(this);
        int bestScore = scoreManager.getBestScore();

        TextView tvTitle = findViewById(R.id.tvResultTitle);
        TextView tvSubtitle = findViewById(R.id.tvResultSubtitle);
        TextView tvFinalScore = findViewById(R.id.tvFinalScore);
        TextView tvBestScore = findViewById(R.id.tvResultBestScore);
        TextView tvNewBestBadge = findViewById(R.id.tvNewBestBadge);
        TextView tvStats = findViewById(R.id.tvResultStats);

        if (victory) {
            tvTitle.setText(R.string.victory_title);
            tvTitle.setTextColor(ContextCompat.getColor(this, R.color.neon_green));
            tvSubtitle.setText(R.string.victory_subtitle);
        } else {
            tvTitle.setText(R.string.game_over_title);
            tvTitle.setTextColor(ContextCompat.getColor(this, R.color.neon_red));
            tvSubtitle.setText(R.string.game_over_subtitle);
        }

        tvFinalScore.setText(String.format(Locale.US, "%d", finalScore));
        tvBestScore.setText(String.format(Locale.US, "BEST SCORE: %d", bestScore));
        tvNewBestBadge.setVisibility(isNewBest ? View.VISIBLE : View.GONE);

        int secs = Math.max(0, (int) elapsedSeconds);
        tvStats.setText(String.format(
                Locale.US,
                "TIME %02d:%02d  •  DEFEATED %d  •  ACC %d%%",
                secs / 60,
                secs % 60,
                aliensDefeated,
                accuracy));

        Button btnRestart = findViewById(R.id.btnPlayAgain);
        Button btnHome = findViewById(R.id.btnBackHome);

        btnRestart.setOnClickListener(v -> {
            startActivity(new Intent(GameOverActivity.this, ARGameActivity.class));
            finish();
        });

        btnHome.setOnClickListener(v -> {
            Intent homeIntent = new Intent(GameOverActivity.this, MainActivity.class);
            homeIntent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(homeIntent);
            finish();
        });
    }
}
