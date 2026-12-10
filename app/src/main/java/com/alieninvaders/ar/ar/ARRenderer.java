package com.alieninvaders.ar.ar;

import android.content.Context;
import android.opengl.GLES11Ext;
import android.opengl.GLES30;
import android.opengl.GLSurfaceView;
import android.opengl.Matrix;
import android.util.Log;

import com.alieninvaders.core.Alien;
import com.alieninvaders.core.Bullet;
import com.alieninvaders.core.GameManager;
import com.alieninvaders.core.GameState;
import com.alieninvaders.core.Vector3;
import com.google.ar.core.Camera;
import com.google.ar.core.Coordinates2d;
import com.google.ar.core.Frame;
import com.google.ar.core.HitResult;
import com.google.ar.core.Plane;
import com.google.ar.core.Session;
import com.google.ar.core.TrackingFailureReason;
import com.google.ar.core.TrackingState;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.List;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/**
 * OpenGL ES 3.0 renderer driving ARCore camera feed, horizontal plane grid,
 * placement reticle, anchored 3D portal, aliens, boss, laser bolts, and explosions.
 */
public class ARRenderer implements GLSurfaceView.Renderer {

    private static final String TAG = "ARRenderer";
    private static final int EXPLOSION_POOL_SIZE = 36;

    public interface RendererListener {
        void onFrameTick(GameState state, boolean planeDetected, boolean cameraTracking, TrackingFailureReason failureReason);

        void onPortalPlaced();
    }

    private static final class ExplosionParticle {
        boolean active;
        float x, y, z;
        float vx, vy, vz;
        float age;
        float lifetime;
        float scale;
        float r, g, b;
    }

    // Background quad NDC coordinates.
    private static final float[] QUAD_COORDS = new float[]{
            -1.0f, -1.0f,
            +1.0f, -1.0f,
            -1.0f, +1.0f,
            +1.0f, +1.0f
    };

    private final Context context;
    private final ARSessionManager sessionManager;
    private final DisplayRotationHelper displayRotationHelper;
    private final PlaneManager planeManager;
    private final AnchorManager anchorManager;
    private final GameManager gameManager;
    private RendererListener rendererListener;

    // Shaders & GL handles
    private int bgProgram;
    private int bgPosLoc;
    private int bgTexLoc;
    private int bgSamplerLoc;
    private int cameraTextureId;
    private FloatBuffer bgQuadCoords;
    private FloatBuffer bgQuadTexCoords;
    private boolean bgTexCoordsInitialized;

    private int objectProgram;
    private int objMvpLoc;
    private int objModelLoc;
    private int objBaseColorLoc;
    private int objEmissiveLoc;
    private int objLightDirLoc;
    private int objCameraPosLoc;
    private int objHitFlashLoc;

    private int planeProgram;
    private int planeMvpLoc;
    private int planeModelLoc;
    private int planeTextureLoc;
    private int planeColorLoc;
    private int planeTextureId;
    private FloatBuffer planeVertexBuffer;
    private int planeVertexCapacityFloats;

    // 3D Meshes
    private MeshFactory.GlMesh portalGateMesh;
    private MeshFactory.GlMesh portalCoreMesh;
    private MeshFactory.GlMesh normalAlienBodyMesh;
    private MeshFactory.GlMesh normalAlienCoreMesh;
    private MeshFactory.GlMesh bossBodyMesh;
    private MeshFactory.GlMesh bossCoreMesh;
    private MeshFactory.GlMesh laserMesh;
    private MeshFactory.GlMesh explosionShardMesh;
    private MeshFactory.GlMesh reticleMesh;
    private MeshFactory.GlMesh defenseRingMesh;
    private MeshFactory.GlMesh unitQuadMesh;

    // Pre-allocated scratch matrices & vectors (zero per-frame allocations)
    private final float[] viewMatrix = new float[16];
    private final float[] projectionMatrix = new float[16];
    private final float[] viewProjectionMatrix = new float[16];
    private final float[] anchorMatrix = new float[16];
    private final float[] modelMatrix = new float[16];
    private final float[] mvpMatrix = new float[16];
    private final float[] tempModel = new float[16];
    private final float[] planeModelMatrix = new float[16];
    private final float[] camAnchorPos = new float[3];
    private final float[] camWorldPos = new float[3];
    private final float[] invViewScratch = new float[16];
    private final float[] aimOrigin = new float[3];
    private final float[] aimDir = new float[3];

    private final ExplosionParticle[] explosionPool = new ExplosionParticle[EXPLOSION_POOL_SIZE];

    private long lastFrameNanos = 0L;
    private float totalAnimTime = 0f;

    // Pending actions queued from UI thread, consumed safely on GL thread
    private volatile boolean pendingPlacePortal = false;
    private volatile float pendingTapX = -1f;
    private volatile float pendingTapY = -1f;
    private volatile boolean pendingFireLaser = false;
    private volatile boolean pendingClearAnchor = false;

    public ARRenderer(
            Context context,
            ARSessionManager sessionManager,
            DisplayRotationHelper displayRotationHelper,
            PlaneManager planeManager,
            AnchorManager anchorManager,
            GameManager gameManager) {
        this.context = context.getApplicationContext();
        this.sessionManager = sessionManager;
        this.displayRotationHelper = displayRotationHelper;
        this.planeManager = planeManager;
        this.anchorManager = anchorManager;
        this.gameManager = gameManager;

        for (int i = 0; i < EXPLOSION_POOL_SIZE; i++) {
            explosionPool[i] = new ExplosionParticle();
        }
    }

    public void setRendererListener(RendererListener listener) {
        this.rendererListener = listener;
    }

    public void requestPlacePortal(float tapX, float tapY) {
        if (anchorManager.hasAnchor()) {
            return; // Prevent duplicate portal placement.
        }
        this.pendingTapX = tapX;
        this.pendingTapY = tapY;
        this.pendingPlacePortal = true;
    }

    public void requestFireLaser() {
        this.pendingFireLaser = true;
    }

    public void requestResetAnchor() {
        this.pendingClearAnchor = true;
    }

    public void clearExplosions() {
        for (int i = 0; i < EXPLOSION_POOL_SIZE; i++) {
            explosionPool[i].active = false;
        }
    }

    public void spawnExplosion(float x, float y, float z, boolean isBoss) {
        int count = isBoss ? 14 : 6;
        int spawned = 0;
        for (int i = 0; i < EXPLOSION_POOL_SIZE && spawned < count; i++) {
            ExplosionParticle p = explosionPool[i];
            if (!p.active) {
                p.active = true;
                p.x = x;
                p.y = y;
                p.z = z;
                float angle = (float) (2.0 * Math.PI * spawned / count);
                float elev = ((spawned % 3) - 1) * 0.6f;
                float speed = isBoss ? 1.8f : 1.25f;
                p.vx = (float) Math.cos(angle) * speed;
                p.vy = 0.65f + elev;
                p.vz = (float) Math.sin(angle) * speed;
                p.age = 0f;
                p.lifetime = isBoss ? 0.65f : 0.42f;
                p.scale = isBoss ? 1.5f : 1.0f;
                p.r = isBoss ? 1.0f : 0.2f;
                p.g = isBoss ? 0.45f : 1.0f;
                p.b = isBoss ? 0.15f : 0.75f;
                spawned++;
            }
        }
    }

    @Override
    public void onSurfaceCreated(GL10 gl, EGLConfig config) {
        GLES30.glClearColor(0.02f, 0.04f, 0.08f, 1.0f);
        GLES30.glEnable(GLES30.GL_DEPTH_TEST);
        GLES30.glDepthFunc(GLES30.GL_LEQUAL);

        initBackgroundRenderer();
        initObjectShader();
        initPlaneRenderer();
        initMeshes();
        lastFrameNanos = System.nanoTime();
    }

    @Override
    public void onSurfaceChanged(GL10 gl, int width, int height) {
        GLES30.glViewport(0, 0, width, height);
        displayRotationHelper.onSurfaceChanged(width, height);
    }

    @Override
    public void onDrawFrame(GL10 gl) {
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT | GLES30.GL_DEPTH_BUFFER_BIT);

        long nowNanos = System.nanoTime();
        float deltaSeconds = (lastFrameNanos == 0L)
                ? 0.016f
                : Math.min(0.1f, (nowNanos - lastFrameNanos) / 1_000_000_000.0f);
        lastFrameNanos = nowNanos;
        totalAnimTime += deltaSeconds;

        if (pendingClearAnchor) {
            pendingClearAnchor = false;
            anchorManager.releaseAnchor();
            gameManager.resetToScanning();
        }

        Session session = sessionManager.getSession();
        if (session == null) {
            return;
        }

        displayRotationHelper.updateSessionIfNeeded(session);

        try {
            session.setCameraTextureName(cameraTextureId);
            Frame frame = session.update();
            Camera camera = frame.getCamera();

            drawCameraBackground(frame);

            boolean isCameraTracking = (camera.getTrackingState() == TrackingState.TRACKING);
            TrackingFailureReason failureReason = camera.getTrackingFailureReason();

            if (!isCameraTracking) {
                if (rendererListener != null) {
                    rendererListener.onFrameTick(
                            gameManager.getState(),
                            planeManager.hasDetectedPlane(),
                            false,
                            failureReason);
                }
                return;
            }

            camera.getViewMatrix(viewMatrix, 0);
            camera.getProjectionMatrix(projectionMatrix, 0, 0.08f, 40.0f);
            Matrix.multiplyMM(viewProjectionMatrix, 0, projectionMatrix, 0, viewMatrix, 0);
            if (Matrix.invertM(invViewScratch, 0, viewMatrix, 0)) {
                camWorldPos[0] = invViewScratch[12];
                camWorldPos[1] = invViewScratch[13];
                camWorldPos[2] = invViewScratch[14];
            }

            planeManager.update(
                    session,
                    frame,
                    displayRotationHelper.getViewportWidth(),
                    displayRotationHelper.getViewportHeight());
            gameManager.setScanningState(planeManager.hasDetectedPlane());

            // Handle pending tap-to-place portal (only when plane is locked and no anchor exists).
            if (pendingPlacePortal) {
                pendingPlacePortal = false;
                if (gameManager.getState() == GameState.READY_TO_PLACE && !anchorManager.hasAnchor()) {
                    HitResult hit = planeManager.findPlacementHit(frame, pendingTapX, pendingTapY);
                    if (hit != null && anchorManager.createPortalAnchor(hit)) {
                        if (anchorManager.getCameraPositionInAnchorSpace(viewMatrix, camAnchorPos)) {
                            gameManager.startMission(camAnchorPos[0], camAnchorPos[1], camAnchorPos[2]);
                        } else {
                            gameManager.startMission(0f, 1.2f, 2.2f);
                        }
                        if (rendererListener != null) {
                            rendererListener.onPortalPlaced();
                        }
                    }
                }
            }

            // Handle pending laser shot using exact current camera pose.
            if (pendingFireLaser) {
                pendingFireLaser = false;
                if (gameManager.getState() == GameState.PLAYING
                        && anchorManager.getCameraAimRayInAnchorSpace(viewMatrix, aimOrigin, aimDir)) {
                    // Offset slightly below camera center so laser bolt is clearly visible streaking forward.
                    gameManager.fireBullet(
                            aimOrigin[0],
                            aimOrigin[1] - 0.08f,
                            aimOrigin[2],
                            aimDir[0],
                            aimDir[1],
                            aimDir[2]);
                }
            }

            // Advance pure Java simulation & explosions.
            gameManager.update(deltaSeconds);
            updateExplosions(deltaSeconds);

            // Render detected horizontal planes during setup/placement.
            GameState state = gameManager.getState();
            if (state == GameState.SCANNING || state == GameState.READY_TO_PLACE) {
                drawPlanes(planeManager.getHorizontalPlanes());
                if (planeManager.hasValidReticleHit()) {
                    drawReticle();
                }
            }

            // Render all world-anchored 3D game entities.
            if (anchorManager.getAnchorModelMatrix(anchorMatrix)) {
                drawAnchoredScene();
            }

            if (rendererListener != null) {
                rendererListener.onFrameTick(
                        gameManager.getState(),
                        planeManager.hasDetectedPlane(),
                        true,
                        TrackingFailureReason.NONE);
            }
        } catch (Throwable t) {
            Log.e(TAG, "Error rendering AR frame", t);
        }
    }

    private void drawCameraBackground(Frame frame) {
        if (frame.hasDisplayGeometryChanged() || !bgTexCoordsInitialized) {
            frame.transformCoordinates2d(
                    Coordinates2d.OPENGL_NORMALIZED_DEVICE_COORDINATES,
                    bgQuadCoords,
                    Coordinates2d.TEXTURE_NORMALIZED,
                    bgQuadTexCoords);
            bgTexCoordsInitialized = true;
        }

        if (frame.getTimestamp() == 0) {
            return;
        }

        GLES30.glDisable(GLES30.GL_DEPTH_TEST);
        GLES30.glDepthMask(false);

        GLES30.glUseProgram(bgProgram);
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0);
        GLES30.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, cameraTextureId);
        GLES30.glUniform1i(bgSamplerLoc, 0);

        bgQuadCoords.position(0);
        bgQuadTexCoords.position(0);
        GLES30.glEnableVertexAttribArray(bgPosLoc);
        GLES30.glVertexAttribPointer(bgPosLoc, 2, GLES30.GL_FLOAT, false, 0, bgQuadCoords);
        GLES30.glEnableVertexAttribArray(bgTexLoc);
        GLES30.glVertexAttribPointer(bgTexLoc, 2, GLES30.GL_FLOAT, false, 0, bgQuadTexCoords);

        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4);

        GLES30.glDisableVertexAttribArray(bgPosLoc);
        GLES30.glDisableVertexAttribArray(bgTexLoc);
        GLES30.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, 0);

        GLES30.glDepthMask(true);
        GLES30.glEnable(GLES30.GL_DEPTH_TEST);
    }

    private void drawPlanes(List<Plane> planes) {
        if (planes.isEmpty()) {
            return;
        }

        GLES30.glEnable(GLES30.GL_BLEND);
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA);
        GLES30.glDepthMask(false);

        GLES30.glUseProgram(planeProgram);
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0);
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, planeTextureId);
        GLES30.glUniform1i(planeTextureLoc, 0);
        GLES30.glUniform4f(planeColorLoc, 0.0f, 0.92f, 1.0f, 0.36f);

        for (int i = 0; i < planes.size(); i++) {
            Plane plane = planes.get(i);
            FloatBuffer poly = plane.getPolygon();
            if (poly == null) {
                continue;
            }
            int vertexCount = poly.limit() / 2;
            if (vertexCount < 3) {
                continue;
            }

            // Build triangle fan vertices: center + polygon perimeter + closing vertex.
            int fanVertexCount = vertexCount + 2;
            int requiredFloats = fanVertexCount * 3;
            ensurePlaneBufferCapacity(requiredFloats);

            planeVertexBuffer.clear();
            // Center point (0, 0, 0) in plane-local space.
            planeVertexBuffer.put(0f);
            planeVertexBuffer.put(0f);
            planeVertexBuffer.put(0f);

            poly.rewind();
            float firstX = 0f;
            float firstZ = 0f;
            for (int v = 0; v < vertexCount; v++) {
                float x = poly.get();
                float z = poly.get();
                if (v == 0) {
                    firstX = x;
                    firstZ = z;
                }
                planeVertexBuffer.put(x);
                planeVertexBuffer.put(0f);
                planeVertexBuffer.put(z);
            }
            planeVertexBuffer.put(firstX);
            planeVertexBuffer.put(0f);
            planeVertexBuffer.put(firstZ);
            planeVertexBuffer.flip();

            plane.getCenterPose().toMatrix(planeModelMatrix, 0);
            Matrix.multiplyMM(mvpMatrix, 0, viewProjectionMatrix, 0, planeModelMatrix, 0);
            GLES30.glUniformMatrix4fv(planeMvpLoc, 1, false, mvpMatrix, 0);
            GLES30.glUniformMatrix4fv(planeModelLoc, 1, false, planeModelMatrix, 0);

            GLES30.glEnableVertexAttribArray(0);
            GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 0, planeVertexBuffer);
            GLES30.glDrawArrays(GLES30.GL_TRIANGLE_FAN, 0, fanVertexCount);
            GLES30.glDisableVertexAttribArray(0);
        }

        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0);
        GLES30.glDepthMask(true);
        GLES30.glDisable(GLES30.GL_BLEND);
    }

    private void drawReticle() {
        GLES30.glEnable(GLES30.GL_BLEND);
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA);

        float[] reticleWorld = planeManager.getReticleMatrix();
        System.arraycopy(reticleWorld, 0, modelMatrix, 0, 16);
        float pulse = 0.92f + 0.10f * (float) Math.sin(totalAnimTime * 5.0f);
        Matrix.rotateM(modelMatrix, 0, totalAnimTime * 45.0f, 0f, 1f, 0f);
        Matrix.scaleM(modelMatrix, 0, pulse, 1f, pulse);

        boolean valid = planeManager.hasValidReticleHit();
        drawMesh(
                reticleMesh,
                modelMatrix,
                0f, 0.95f, 1.0f, 0.90f,
                valid ? 0.15f : 0.5f, valid ? 0.85f : 0.1f, valid ? 1.0f : 0.1f, 0.7f,
                0f);

        GLES30.glDisable(GLES30.GL_BLEND);
    }

    private void drawAnchoredScene() {
        // 1. Portal Gate & Swirling Core at Anchor (0, 0, 0), oriented to face player attack zone.
        Vector3 attackZone = gameManager.getAttackZone();
        float portalYawDeg = (float) Math.toDegrees(Math.atan2(attackZone.x, attackZone.z));

        System.arraycopy(anchorMatrix, 0, modelMatrix, 0, 16);
        Matrix.rotateM(modelMatrix, 0, portalYawDeg, 0f, 1f, 0f);
        drawMesh(
                portalGateMesh,
                modelMatrix,
                0.15f, 0.22f, 0.36f, 1.0f,
                0.12f, 0.65f, 1.0f, 0.55f,
                0f);

        // Inner spinning vortex centered inside portal ring at y = 0.48m.
        System.arraycopy(anchorMatrix, 0, tempModel, 0, 16);
        Matrix.rotateM(tempModel, 0, portalYawDeg, 0f, 1f, 0f);
        Matrix.translateM(tempModel, 0, 0f, 0.48f, 0f);
        Matrix.rotateM(tempModel, 0, totalAnimTime * 120.0f, 0f, 0f, 1f);
        float corePulse = 0.90f + 0.12f * (float) Math.sin(totalAnimTime * 6.0f);
        Matrix.scaleM(tempModel, 0, corePulse, corePulse, 1f);
        drawMesh(
                portalCoreMesh,
                tempModel,
                0.55f, 0.15f, 1.0f, 1.0f,
                0.70f, 0.25f, 1.0f, 0.85f,
                0f);

        // 2. Player Defense Perimeter Ring at Attack Zone.
        System.arraycopy(anchorMatrix, 0, tempModel, 0, 16);
        Matrix.translateM(tempModel, 0, attackZone.x, 0f, attackZone.z);
        drawMesh(
                defenseRingMesh,
                tempModel,
                0.0f, 0.85f, 0.65f, 0.7f,
                0.0f, 0.65f, 0.50f, 0.45f,
                0f);

        // 3. Aliens (Normal & Boss) + Floating Health Bars.
        List<Alien> aliens = gameManager.getActiveAliens();
        for (int i = 0; i < aliens.size(); i++) {
            Alien alien = aliens.get(i);
            if (!alien.isAlive()) {
                continue;
            }
            Vector3 pos = alien.getPosition();
            float yawDeg = (float) Math.toDegrees(alien.getFacingYawRadians());
            float scale = alien.getRenderScale();
            float flash = alien.isHitFlashing() ? 0.85f : 0f;

            System.arraycopy(anchorMatrix, 0, tempModel, 0, 16);
            Matrix.translateM(tempModel, 0, pos.x, pos.y, pos.z);
            Matrix.rotateM(tempModel, 0, yawDeg, 0f, 1f, 0f);
            // Subtle banking tilt during sinusoidal weave.
            float rollDeg = (float) Math.sin(alien.getAgeSeconds() * 3.0f) * 8.0f;
            Matrix.rotateM(tempModel, 0, rollDeg, 0f, 0f, 1f);
            Matrix.scaleM(tempModel, 0, scale, scale, scale);

            if (alien.isBoss()) {
                drawMesh(
                        bossBodyMesh,
                        tempModel,
                        0.45f, 0.08f, 0.16f, 1.0f,
                        0.55f, 0.05f, 0.12f, 0.35f,
                        flash);
                drawMesh(
                        bossCoreMesh,
                        tempModel,
                        1.0f, 0.55f, 0.05f, 1.0f,
                        1.0f, 0.35f, 0.0f, 0.90f,
                        flash);

                // Rotating crimson-gold Dreadnought shield halo.
                System.arraycopy(anchorMatrix, 0, modelMatrix, 0, 16);
                Matrix.translateM(modelMatrix, 0, pos.x, pos.y + 0.04f, pos.z);
                Matrix.rotateM(modelMatrix, 0, totalAnimTime * 95.0f, 0f, 1f, 0f);
                Matrix.rotateM(modelMatrix, 0, 90f, 1f, 0f, 0f);
                Matrix.scaleM(modelMatrix, 0, scale * 1.15f, scale * 1.15f, scale * 0.5f);
                drawMesh(
                        portalCoreMesh,
                        modelMatrix,
                        1.0f, 0.25f, 0.12f, 0.85f,
                        1.0f, 0.45f, 0.05f, 0.65f,
                        flash);
            } else {
                drawMesh(
                        normalAlienBodyMesh,
                        tempModel,
                        0.10f, 0.52f, 0.34f, 1.0f,
                        0.05f, 0.35f, 0.25f, 0.25f,
                        flash);
                drawMesh(
                        normalAlienCoreMesh,
                        tempModel,
                        0.2f, 1.0f, 0.55f, 1.0f,
                        0.15f, 1.0f, 0.45f, 0.85f,
                        flash);
            }

            if (alien.isBoss() || alien.getHealth() < alien.getMaxHealth()) {
                drawAlienHealthBar(alien);
            }
        }

        // 4. Pooled Laser Bolts.
        Bullet[] bullets = gameManager.getBulletPool();
        for (int i = 0; i < bullets.length; i++) {
            Bullet bullet = bullets[i];
            if (!bullet.isActive()) {
                continue;
            }
            Vector3 pos = bullet.getPosition();
            Vector3 dir = bullet.getDirection();
            float yawDeg = (float) Math.toDegrees(Math.atan2(dir.x, dir.z));
            float clampedDy = Math.max(-1f, Math.min(1f, dir.y));
            float pitchDeg = (float) -Math.toDegrees(Math.asin(clampedDy));

            System.arraycopy(anchorMatrix, 0, tempModel, 0, 16);
            Matrix.translateM(tempModel, 0, pos.x, pos.y, pos.z);
            Matrix.rotateM(tempModel, 0, yawDeg, 0f, 1f, 0f);
            Matrix.rotateM(tempModel, 0, pitchDeg, 1f, 0f, 0f);

            drawMesh(
                    laserMesh,
                    tempModel,
                    0.2f, 0.95f, 1.0f, 1.0f,
                    0.15f, 0.95f, 1.0f, 1.0f,
                    0f);
        }

        // 5. Explosion Shards.
        for (int i = 0; i < EXPLOSION_POOL_SIZE; i++) {
            ExplosionParticle p = explosionPool[i];
            if (!p.active) {
                continue;
            }
            float t = p.age / p.lifetime;
            float s = p.scale * (1.0f - t);
            System.arraycopy(anchorMatrix, 0, tempModel, 0, 16);
            Matrix.translateM(tempModel, 0, p.x, p.y, p.z);
            Matrix.rotateM(tempModel, 0, p.age * 360f, 1f, 1f, 0f);
            Matrix.scaleM(tempModel, 0, s, s, s);

            drawMesh(
                    explosionShardMesh,
                    tempModel,
                    p.r, p.g, p.b, 1.0f,
                    p.r, p.g, p.b, 0.9f,
                    0.3f);
        }
    }

    private void drawAlienHealthBar(Alien alien) {
        Vector3 pos = alien.getPosition();
        float heightOffset = alien.isBoss() ? 0.56f : 0.28f;
        float barWidth = alien.isBoss() ? 0.65f : 0.34f;
        float barHeight = alien.isBoss() ? 0.075f : 0.045f;
        float frac = Math.max(0f, Math.min(1f, alien.getHealthFraction()));
        float yawDeg = (float) Math.toDegrees(alien.getFacingYawRadians());

        // Background bar
        System.arraycopy(anchorMatrix, 0, tempModel, 0, 16);
        Matrix.translateM(tempModel, 0, pos.x, pos.y + heightOffset, pos.z);
        Matrix.rotateM(tempModel, 0, yawDeg, 0f, 1f, 0f);
        Matrix.scaleM(tempModel, 0, barWidth, barHeight, 1f);
        drawMesh(unitQuadMesh, tempModel, 0.1f, 0.1f, 0.14f, 0.9f, 0f, 0f, 0f, 0f, 0f);

        // Foreground health fill
        if (frac > 0.01f) {
            float fillWidth = barWidth * frac;
            float offsetX = -(barWidth - fillWidth) * 0.5f;
            System.arraycopy(anchorMatrix, 0, tempModel, 0, 16);
            Matrix.translateM(tempModel, 0, pos.x, pos.y + heightOffset, pos.z);
            Matrix.rotateM(tempModel, 0, yawDeg, 0f, 1f, 0f);
            Matrix.translateM(tempModel, 0, offsetX, 0f, 0.004f);
            Matrix.scaleM(tempModel, 0, fillWidth, barHeight * 0.72f, 1f);
            float r = alien.isBoss() ? 1.0f : (1.0f - frac);
            float g = alien.isBoss() ? 0.25f : frac;
            drawMesh(unitQuadMesh, tempModel, r, g, 0.15f, 1.0f, r * 0.5f, g * 0.5f, 0f, 0.6f, 0f);
        }
    }

    private void drawMesh(
            MeshFactory.GlMesh mesh,
            float[] model,
            float r, float g, float b, float a,
            float er, float eg, float eb, float ea,
            float hitFlash) {
        Matrix.multiplyMM(mvpMatrix, 0, viewProjectionMatrix, 0, model, 0);

        GLES30.glUseProgram(objectProgram);
        GLES30.glUniformMatrix4fv(objMvpLoc, 1, false, mvpMatrix, 0);
        GLES30.glUniformMatrix4fv(objModelLoc, 1, false, model, 0);
        GLES30.glUniform4f(objBaseColorLoc, r, g, b, a);
        GLES30.glUniform4f(objEmissiveLoc, er, eg, eb, ea);
        GLES30.glUniform3f(objLightDirLoc, 0.45f, 0.85f, 0.35f);
        GLES30.glUniform3f(objCameraPosLoc, camWorldPos[0], camWorldPos[1], camWorldPos[2]);
        GLES30.glUniform1f(objHitFlashLoc, hitFlash);

        mesh.draw();
    }

    private void updateExplosions(float dt) {
        for (int i = 0; i < EXPLOSION_POOL_SIZE; i++) {
            ExplosionParticle p = explosionPool[i];
            if (!p.active) {
                continue;
            }
            p.age += dt;
            if (p.age >= p.lifetime) {
                p.active = false;
                continue;
            }
            p.x += p.vx * dt;
            p.y += p.vy * dt;
            p.z += p.vz * dt;
            p.vy -= 2.2f * dt;
        }
    }

    private void ensurePlaneBufferCapacity(int requiredFloats) {
        if (planeVertexBuffer == null || planeVertexCapacityFloats < requiredFloats) {
            planeVertexCapacityFloats = Math.max(requiredFloats, 128);
            planeVertexBuffer = ByteBuffer.allocateDirect(planeVertexCapacityFloats * 4)
                    .order(ByteOrder.nativeOrder())
                    .asFloatBuffer();
        }
    }

    private void initBackgroundRenderer() {
        int[] textures = new int[1];
        GLES30.glGenTextures(1, textures, 0);
        cameraTextureId = textures[0];
        GLES30.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, cameraTextureId);
        GLES30.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE);
        GLES30.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE);
        GLES30.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR);
        GLES30.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR);
        GLES30.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, 0);

        bgQuadCoords = ByteBuffer.allocateDirect(QUAD_COORDS.length * 4)
                .order(ByteOrder.nativeOrder())
                .asFloatBuffer();
        bgQuadCoords.put(QUAD_COORDS);
        bgQuadCoords.position(0);

        bgQuadTexCoords = ByteBuffer.allocateDirect(QUAD_COORDS.length * 4)
                .order(ByteOrder.nativeOrder())
                .asFloatBuffer();

        boolean useEssl3 = ShaderUtils.supportsEssl3ExternalTexture();
        String vs = useEssl3
                ? "#version 300 es\n"
                + "layout(location = 0) in vec4 a_Position;\n"
                + "layout(location = 1) in vec2 a_TexCoord;\n"
                + "out vec2 v_TexCoord;\n"
                + "void main() {\n"
                + "  gl_Position = a_Position;\n"
                + "  v_TexCoord = a_TexCoord;\n"
                + "}\n"
                : "#version 100\n"
                + "attribute vec4 a_Position;\n"
                + "attribute vec2 a_TexCoord;\n"
                + "varying vec2 v_TexCoord;\n"
                + "void main() {\n"
                + "  gl_Position = a_Position;\n"
                + "  v_TexCoord = a_TexCoord;\n"
                + "}\n";

        String fs = useEssl3
                ? "#version 300 es\n"
                + "#extension GL_OES_EGL_image_external_essl3 : require\n"
                + "precision mediump float;\n"
                + "uniform samplerExternalOES sTexture;\n"
                + "in vec2 v_TexCoord;\n"
                + "out vec4 fragColor;\n"
                + "void main() {\n"
                + "  fragColor = texture(sTexture, v_TexCoord);\n"
                + "}\n"
                : "#version 100\n"
                + "#extension GL_OES_EGL_image_external : require\n"
                + "precision mediump float;\n"
                + "uniform samplerExternalOES sTexture;\n"
                + "varying vec2 v_TexCoord;\n"
                + "void main() {\n"
                + "  gl_FragColor = texture2D(sTexture, v_TexCoord);\n"
                + "}\n";

        bgProgram = ShaderUtils.createProgram(vs, fs);
        bgPosLoc = GLES30.glGetAttribLocation(bgProgram, "a_Position");
        bgTexLoc = GLES30.glGetAttribLocation(bgProgram, "a_TexCoord");
        bgSamplerLoc = GLES30.glGetUniformLocation(bgProgram, "sTexture");
    }

    private void initObjectShader() {
        String vs = "#version 300 es\n"
                + "layout(location = 0) in vec3 a_Position;\n"
                + "layout(location = 1) in vec3 a_Normal;\n"
                + "uniform mat4 u_MvpMatrix;\n"
                + "uniform mat4 u_ModelMatrix;\n"
                + "out vec3 v_WorldNormal;\n"
                + "out vec3 v_WorldPos;\n"
                + "void main() {\n"
                + "  vec4 worldPos = u_ModelMatrix * vec4(a_Position, 1.0);\n"
                + "  v_WorldPos = worldPos.xyz;\n"
                + "  gl_Position = u_MvpMatrix * vec4(a_Position, 1.0);\n"
                + "  v_WorldNormal = normalize(mat3(u_ModelMatrix) * a_Normal);\n"
                + "}\n";

        String fs = "#version 300 es\n"
                + "precision mediump float;\n"
                + "uniform vec4 u_BaseColor;\n"
                + "uniform vec4 u_EmissiveColor;\n"
                + "uniform vec3 u_LightDir;\n"
                + "uniform vec3 u_CameraPos;\n"
                + "uniform float u_HitFlash;\n"
                + "in vec3 v_WorldNormal;\n"
                + "in vec3 v_WorldPos;\n"
                + "out vec4 fragColor;\n"
                + "void main() {\n"
                + "  vec3 n = normalize(v_WorldNormal);\n"
                + "  vec3 l = normalize(u_LightDir);\n"
                + "  vec3 v = normalize(u_CameraPos - v_WorldPos);\n"
                + "  float diffuse = max(dot(n, l), 0.0);\n"
                + "  float fresnel = pow(1.0 - max(dot(n, v), 0.0), 2.5);\n"
                + "  float ambient = 0.38;\n"
                + "  vec3 rim = u_EmissiveColor.rgb * (0.45 * fresnel);\n"
                + "  vec3 lit = u_BaseColor.rgb * (ambient + 0.62 * diffuse) + u_EmissiveColor.rgb * u_EmissiveColor.a + rim;\n"
                + "  lit = mix(lit, vec3(1.0, 1.0, 1.0), clamp(u_HitFlash, 0.0, 1.0));\n"
                + "  fragColor = vec4(lit, u_BaseColor.a);\n"
                + "}\n";

        objectProgram = ShaderUtils.createProgram(vs, fs);
        objMvpLoc = GLES30.glGetUniformLocation(objectProgram, "u_MvpMatrix");
        objModelLoc = GLES30.glGetUniformLocation(objectProgram, "u_ModelMatrix");
        objBaseColorLoc = GLES30.glGetUniformLocation(objectProgram, "u_BaseColor");
        objEmissiveLoc = GLES30.glGetUniformLocation(objectProgram, "u_EmissiveColor");
        objLightDirLoc = GLES30.glGetUniformLocation(objectProgram, "u_LightDir");
        objCameraPosLoc = GLES30.glGetUniformLocation(objectProgram, "u_CameraPos");
        objHitFlashLoc = GLES30.glGetUniformLocation(objectProgram, "u_HitFlash");
    }

    private void initPlaneRenderer() {
        planeTextureId = TextureGenerator.loadTextureFromAsset(context, "textures/plane_grid.png");

        String vs = "#version 300 es\n"
                + "layout(location = 0) in vec3 a_Position;\n"
                + "uniform mat4 u_MvpMatrix;\n"
                + "uniform mat4 u_ModelMatrix;\n"
                + "out vec2 v_WorldXZ;\n"
                + "void main() {\n"
                + "  gl_Position = u_MvpMatrix * vec4(a_Position, 1.0);\n"
                + "  vec4 worldPos = u_ModelMatrix * vec4(a_Position, 1.0);\n"
                + "  v_WorldXZ = worldPos.xz * 2.5;\n"
                + "}\n";

        String fs = "#version 300 es\n"
                + "precision mediump float;\n"
                + "uniform sampler2D u_Texture;\n"
                + "uniform vec4 u_PlaneColor;\n"
                + "in vec2 v_WorldXZ;\n"
                + "out vec4 fragColor;\n"
                + "void main() {\n"
                + "  vec4 tex = texture(u_Texture, v_WorldXZ);\n"
                + "  fragColor = vec4(u_PlaneColor.rgb * tex.rgb, u_PlaneColor.a * tex.a);\n"
                + "}\n";

        planeProgram = ShaderUtils.createProgram(vs, fs);
        planeMvpLoc = GLES30.glGetUniformLocation(planeProgram, "u_MvpMatrix");
        planeModelLoc = GLES30.glGetUniformLocation(planeProgram, "u_ModelMatrix");
        planeTextureLoc = GLES30.glGetUniformLocation(planeProgram, "u_Texture");
        planeColorLoc = GLES30.glGetUniformLocation(planeProgram, "u_PlaneColor");
    }

    private void initMeshes() {
        portalGateMesh = MeshFactory.createPortalGateMesh();
        portalCoreMesh = MeshFactory.createPortalCoreMesh();
        normalAlienBodyMesh = MeshFactory.createNormalAlienBodyMesh();
        normalAlienCoreMesh = MeshFactory.createNormalAlienCoreMesh();
        bossBodyMesh = MeshFactory.createBossBodyMesh();
        bossCoreMesh = MeshFactory.createBossCoreMesh();
        laserMesh = MeshFactory.createLaserMesh();
        explosionShardMesh = MeshFactory.createExplosionShardMesh();
        reticleMesh = MeshFactory.createReticleMesh();
        defenseRingMesh = MeshFactory.createDefenseRingMesh();
        unitQuadMesh = MeshFactory.createUnitQuadMesh();
    }

    /**
     * Releases all OpenGL programs, VAOs, VBOs, and textures.
     */
    public void release() {
        releaseMesh(portalGateMesh);
        releaseMesh(portalCoreMesh);
        releaseMesh(normalAlienBodyMesh);
        releaseMesh(normalAlienCoreMesh);
        releaseMesh(bossBodyMesh);
        releaseMesh(bossCoreMesh);
        releaseMesh(laserMesh);
        releaseMesh(explosionShardMesh);
        releaseMesh(reticleMesh);
        releaseMesh(defenseRingMesh);
        releaseMesh(unitQuadMesh);

        if (bgProgram != 0) {
            GLES30.glDeleteProgram(bgProgram);
            bgProgram = 0;
        }
        if (objectProgram != 0) {
            GLES30.glDeleteProgram(objectProgram);
            objectProgram = 0;
        }
        if (planeProgram != 0) {
            GLES30.glDeleteProgram(planeProgram);
            planeProgram = 0;
        }
        if (cameraTextureId != 0) {
            GLES30.glDeleteTextures(1, new int[]{cameraTextureId}, 0);
            cameraTextureId = 0;
        }
        if (planeTextureId != 0) {
            GLES30.glDeleteTextures(1, new int[]{planeTextureId}, 0);
            planeTextureId = 0;
        }
    }

    private void releaseMesh(MeshFactory.GlMesh mesh) {
        if (mesh != null) {
            mesh.release();
        }
    }
}
