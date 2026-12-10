package com.alieninvaders.ar;

import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.opengl.GLSurfaceView;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.alieninvaders.ar.ar.ARRenderer;
import com.alieninvaders.ar.ar.ARSessionManager;
import com.alieninvaders.ar.ar.AnchorManager;
import com.alieninvaders.ar.ar.DisplayRotationHelper;
import com.alieninvaders.ar.ar.PlaneManager;
import com.alieninvaders.ar.audio.SoundManager;
import com.alieninvaders.ar.data.ScoreManager;
import com.alieninvaders.ar.ui.GameHUD;
import com.alieninvaders.ar.ui.GameOverActivity;
import com.alieninvaders.core.Alien;
import com.alieninvaders.core.GameEventListener;
import com.alieninvaders.core.GameManager;
import com.alieninvaders.core.GameState;
import com.google.ar.core.TrackingFailureReason;

/**
 * Main ARCore + OpenGL ES 3.0 gameplay activity.
 */
public class ARGameActivity extends AppCompatActivity
        implements GameEventListener, ARRenderer.RendererListener, GameHUD.HudActions {

    private GLSurfaceView glSurfaceView;
    private ARSessionManager arSessionManager;
    private DisplayRotationHelper displayRotationHelper;
    private PlaneManager planeManager;
    private AnchorManager anchorManager;
    private GameManager gameManager;
    private ARRenderer arRenderer;
    private GameHUD gameHud;
    private SoundManager soundManager;
    private ScoreManager scoreManager;

    private volatile boolean resultScreenLaunched = false;
    private boolean permissionDialogShowing = false;

    // Pre-allocated HUD snapshot to avoid per-frame Runnable/lambda heap allocations
    private volatile GameState hudState = GameState.SCANNING;
    private volatile boolean hudPlaneDetected;
    private volatile boolean hudCameraTracking;
    private volatile TrackingFailureReason hudFailureReason = TrackingFailureReason.NONE;
    private volatile int hudHealth = 100;
    private volatile int hudScore;
    private volatile int hudWave = 1;
    private volatile int hudTotalWaves = 3;
    private volatile float hudElapsed;
    private final Runnable hudUpdateRunnable = new Runnable() {
        @Override
        public void run() {
            gameHud.updateState(
                    hudState,
                    hudPlaneDetected,
                    hudCameraTracking,
                    hudFailureReason,
                    hudHealth,
                    hudScore,
                    hudWave,
                    hudTotalWaves,
                    hudElapsed);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setContentView(R.layout.activity_ar_game);

        scoreManager = new ScoreManager(this);
        soundManager = new SoundManager(this, scoreManager);

        arSessionManager = new ARSessionManager(this);
        displayRotationHelper = new DisplayRotationHelper(this);
        planeManager = new PlaneManager();
        anchorManager = new AnchorManager();
        gameManager = new GameManager();
        gameManager.setEventListener(this);

        arRenderer = new ARRenderer(
                this,
                arSessionManager,
                displayRotationHelper,
                planeManager,
                anchorManager,
                gameManager);
        arRenderer.setRendererListener(this);

        glSurfaceView = findViewById(R.id.glSurfaceView);
        glSurfaceView.setPreserveEGLContextOnPause(true);
        glSurfaceView.setEGLContextClientVersion(3);
        glSurfaceView.setEGLConfigChooser(8, 8, 8, 8, 16, 0);
        glSurfaceView.setRenderer(arRenderer);
        glSurfaceView.setRenderMode(GLSurfaceView.RENDERMODE_CONTINUOUSLY);

        glSurfaceView.setOnTouchListener((v, event) -> {
            if (event.getAction() == MotionEvent.ACTION_UP) {
                GameState state = gameManager.getState();
                if (state == GameState.READY_TO_PLACE && !anchorManager.hasAnchor()) {
                    arRenderer.requestPlacePortal(event.getX(), event.getY());
                }
            }
            return true;
        });

        View rootView = findViewById(android.R.id.content);
        gameHud = new GameHUD(rootView, this, scoreManager.isSoundEnabled());
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (resultScreenLaunched) {
            return;
        }

        if (!ARSessionManager.hasCameraPermission(this)) {
            if (!permissionDialogShowing) {
                ARSessionManager.requestCameraPermission(this);
            }
            return;
        }

        boolean sessionReady = arSessionManager.resumeSession();
        if (!sessionReady) {
            String error = arSessionManager.getLastErrorMessage();
            if (error != null) {
                showFatalArError(error);
            }
            return;
        }

        displayRotationHelper.onResume();
        glSurfaceView.onResume();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (gameManager.getState() == GameState.PLAYING) {
            gameManager.pause();
        }
        if (glSurfaceView != null) {
            glSurfaceView.onPause();
        }
        displayRotationHelper.onPause();
        arSessionManager.pauseSession();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (glSurfaceView != null) {
            glSurfaceView.queueEvent(() -> arRenderer.release());
        }
        anchorManager.releaseAnchor();
        arSessionManager.destroySession();
        soundManager.release();
    }

    @Override
    public void onBackPressed() {
        if (gameManager.getState() == GameState.PLAYING) {
            gameManager.pause();
            return;
        }
        super.onBackPressed();
    }

    @Override
    public void onRequestPermissionsResult(
            int requestCode,
            @NonNull String[] permissions,
            @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == ARSessionManager.CAMERA_PERMISSION_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                permissionDialogShowing = false;
            } else {
                permissionDialogShowing = true;
                new AlertDialog.Builder(this)
                        .setTitle(R.string.camera_permission_title)
                        .setMessage(R.string.camera_permission_rationale)
                        .setCancelable(false)
                        .setPositiveButton(R.string.retry, (d, w) -> {
                            permissionDialogShowing = false;
                            ARSessionManager.requestCameraPermission(this);
                        })
                        .setNegativeButton(R.string.home, (d, w) -> finish())
                        .show();
            }
        }
    }

    private void showFatalArError(String message) {
        new AlertDialog.Builder(this)
                .setTitle(R.string.ar_error_title)
                .setMessage(message)
                .setCancelable(false)
                .setPositiveButton(R.string.home, (d, w) -> finish())
                .show();
    }

    // ---- ARRenderer.RendererListener ----

    @Override
    public void onFrameTick(
            GameState state,
            boolean planeDetected,
            boolean cameraTracking,
            TrackingFailureReason failureReason) {
        hudState = state;
        hudPlaneDetected = planeDetected;
        hudCameraTracking = cameraTracking;
        hudFailureReason = failureReason;
        hudHealth = gameManager.getPlayerManager().getHealth();
        hudScore = gameManager.getScore();
        hudWave = gameManager.getWaveManager().getCurrentWaveNumber();
        hudTotalWaves = gameManager.getWaveManager().getTotalWaves();
        hudElapsed = gameManager.getElapsedSeconds();

        runOnUiThread(hudUpdateRunnable);
    }

    @Override
    public void onPortalPlaced() {
        soundManager.playPortalActivate();
        scoreManager.incrementGamesPlayed();
        runOnUiThread(() -> gameHud.showWaveAlert("PORTAL LOCKED — DEFEND ZONE!", false));
    }

    // ---- GameHUD.HudActions ----

    @Override
    public void onFireClicked() {
        arRenderer.requestFireLaser();
    }

    @Override
    public void onPauseClicked() {
        gameManager.pause();
    }

    @Override
    public void onResumeClicked() {
        gameManager.resume();
    }

    @Override
    public void onRestartClicked() {
        glSurfaceView.queueEvent(() -> {
            arRenderer.clearExplosions();
            gameManager.restartMission();
        });
    }

    @Override
    public void onToggleSoundClicked() {
        boolean next = !scoreManager.isSoundEnabled();
        scoreManager.setSoundEnabled(next);
        gameHud.updateSoundLabel(next);
    }

    @Override
    public void onHomeClicked() {
        finish();
    }

    // ---- GameEventListener (invoked from GL simulation thread) ----

    @Override
    public void onLaserFired(float x, float y, float z) {
        soundManager.playLaser();
    }

    @Override
    public void onAlienSpawned(Alien alien) {
        soundManager.playAlienSpawn();
    }

    @Override
    public void onBossSpawned(Alien boss) {
        soundManager.playBossSpawn();
        runOnUiThread(() -> gameHud.showWaveAlert("WARNING: DREADNOUGHT BOSS INCOMING!", true));
    }

    @Override
    public void onAlienHit(Alien alien, float hitX, float hitY, float hitZ) {
        soundManager.playHit();
        arRenderer.spawnExplosion(hitX, hitY, hitZ, false);
    }

    @Override
    public void onAlienDestroyed(Alien alien, int pointsAwarded) {
        arRenderer.spawnExplosion(
                alien.getPosition().x,
                alien.getPosition().y,
                alien.getPosition().z,
                alien.isBoss());
    }

    @Override
    public void onPlayerDamaged(int damage, int remainingHealth) {
        soundManager.playHit();
        runOnUiThread(() -> gameHud.showDamageFlash());
    }

    @Override
    public void onWaveStarted(int waveNumber) {
        runOnUiThread(() -> gameHud.showWaveAlert("WAVE " + waveNumber + " INBOUND!", false));
    }

    @Override
    public void onScoreChanged(int newScore) {
        // Updated continuously by HUD frame tick.
    }

    @Override
    public void onVictory(int finalScore, float elapsedSeconds) {
        soundManager.playVictory();
        launchResultScreen(true, finalScore, elapsedSeconds, gameManager.getAliensDefeated());
    }

    @Override
    public void onGameOver(int finalScore, float elapsedSeconds) {
        soundManager.playGameOver();
        launchResultScreen(false, finalScore, elapsedSeconds, gameManager.getAliensDefeated());
    }

    private void launchResultScreen(
            boolean victory,
            int finalScore,
            float elapsedSeconds,
            int aliensDefeated) {
        if (resultScreenLaunched) {
            return;
        }
        resultScreenLaunched = true;

        boolean isNewBest = scoreManager.saveBestScoreIfHigher(finalScore);
        final int accuracy = gameManager.getAccuracyPercent();
        runOnUiThread(() -> {
            Intent intent = new Intent(ARGameActivity.this, GameOverActivity.class);
            intent.putExtra(GameOverActivity.EXTRA_VICTORY, victory);
            intent.putExtra(GameOverActivity.EXTRA_FINAL_SCORE, finalScore);
            intent.putExtra(GameOverActivity.EXTRA_NEW_BEST, isNewBest);
            intent.putExtra(GameOverActivity.EXTRA_ELAPSED_SECONDS, elapsedSeconds);
            intent.putExtra(GameOverActivity.EXTRA_ALIENS_DEFEATED, aliensDefeated);
            intent.putExtra(GameOverActivity.EXTRA_ACCURACY, accuracy);
            startActivity(intent);
            finish();
        });
    }
}
