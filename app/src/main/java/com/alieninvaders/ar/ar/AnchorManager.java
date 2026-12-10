package com.alieninvaders.ar.ar;

import android.opengl.Matrix;

import com.google.ar.core.Anchor;
import com.google.ar.core.HitResult;
import com.google.ar.core.TrackingState;

/**
 * Manages the ARCore world Anchor for the alien portal and provides allocation-free
 * coordinate transforms between Camera/World space and Anchor-local game space.
 */
public final class AnchorManager {

    private Anchor portalAnchor;
    private final float[] anchorMatrix = new float[16];
    private final float[] invAnchorMatrix = new float[16];
    private final float[] invViewMatrix = new float[16];
    private final float[] tempCamWorld = new float[4];
    private final float[] tempCamAnchor = new float[4];
    private final float[] tempDirWorld = new float[4];
    private final float[] tempDirAnchor = new float[4];

    /**
     * Replaces any existing anchor with a new world anchor from the given HitResult.
     */
    public boolean createPortalAnchor(HitResult hitResult) {
        if (hitResult == null) {
            return false;
        }
        releaseAnchor();
        portalAnchor = hitResult.createAnchor();
        return portalAnchor != null;
    }

    public boolean hasAnchor() {
        return portalAnchor != null;
    }

    public boolean isAnchorTracking() {
        return portalAnchor != null && portalAnchor.getTrackingState() == TrackingState.TRACKING;
    }

    /**
     * Copies the portal anchor's current world transform into outMatrix.
     */
    public boolean getAnchorModelMatrix(float[] outMatrix) {
        if (portalAnchor == null || portalAnchor.getTrackingState() != TrackingState.TRACKING) {
            return false;
        }
        portalAnchor.getPose().toMatrix(anchorMatrix, 0);
        System.arraycopy(anchorMatrix, 0, outMatrix, 0, 16);
        return true;
    }

    /**
     * Computes the camera's 3D position in anchor-local coordinates without heap allocations.
     */
    public boolean getCameraPositionInAnchorSpace(float[] viewMatrix, float[] outPos3) {
        if (portalAnchor == null || portalAnchor.getTrackingState() != TrackingState.TRACKING) {
            return false;
        }
        portalAnchor.getPose().toMatrix(anchorMatrix, 0);
        if (!Matrix.invertM(invAnchorMatrix, 0, anchorMatrix, 0)) {
            return false;
        }
        if (!Matrix.invertM(invViewMatrix, 0, viewMatrix, 0)) {
            return false;
        }

        // Camera origin in camera space is (0, 0, 0, 1) -> world space = 4th column of invView.
        tempCamWorld[0] = invViewMatrix[12];
        tempCamWorld[1] = invViewMatrix[13];
        tempCamWorld[2] = invViewMatrix[14];
        tempCamWorld[3] = 1f;

        Matrix.multiplyMV(tempCamAnchor, 0, invAnchorMatrix, 0, tempCamWorld, 0);
        outPos3[0] = tempCamAnchor[0];
        outPos3[1] = tempCamAnchor[1];
        outPos3[2] = tempCamAnchor[2];
        return true;
    }

    /**
     * Computes the camera's forward aim ray (origin and unit direction) in anchor-local coordinates.
     */
    public boolean getCameraAimRayInAnchorSpace(float[] viewMatrix, float[] outOrigin3, float[] outDir3) {
        if (!getCameraPositionInAnchorSpace(viewMatrix, outOrigin3)) {
            return false;
        }

        // Camera forward direction in camera space is (0, 0, -1, 0).
        tempDirWorld[0] = -invViewMatrix[8];
        tempDirWorld[1] = -invViewMatrix[9];
        tempDirWorld[2] = -invViewMatrix[10];
        tempDirWorld[3] = 0f;

        Matrix.multiplyMV(tempDirAnchor, 0, invAnchorMatrix, 0, tempDirWorld, 0);
        float dx = tempDirAnchor[0];
        float dy = tempDirAnchor[1];
        float dz = tempDirAnchor[2];
        float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 1e-6f) {
            return false;
        }
        float invLen = 1.0f / len;
        outDir3[0] = dx * invLen;
        outDir3[1] = dy * invLen;
        outDir3[2] = dz * invLen;
        return true;
    }

    public void releaseAnchor() {
        if (portalAnchor != null) {
            portalAnchor.detach();
            portalAnchor = null;
        }
    }
}
