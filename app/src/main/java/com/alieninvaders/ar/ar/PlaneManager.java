package com.alieninvaders.ar.ar;

import com.google.ar.core.Frame;
import com.google.ar.core.HitResult;
import com.google.ar.core.Plane;
import com.google.ar.core.Pose;
import com.google.ar.core.Session;
import com.google.ar.core.Trackable;
import com.google.ar.core.TrackingState;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Tracks detected horizontal planes and performs ARCore hit-testing for reticle
 * visualization and portal placement.
 */
public final class PlaneManager {

    private final List<Plane> horizontalPlanes = new ArrayList<>();
    private final float[] reticleMatrix = new float[16];
    private boolean hasDetectedPlane;
    private boolean hasValidReticleHit;
    private HitResult lastCenterHit;

    /**
     * Updates tracked horizontal upward-facing planes and performs a center-screen hit test.
     */
    public void update(Session session, Frame frame, int viewportWidth, int viewportHeight) {
        horizontalPlanes.clear();
        hasDetectedPlane = false;
        hasValidReticleHit = false;
        lastCenterHit = null;

        if (session == null || frame == null) {
            return;
        }

        Collection<Plane> allPlanes = session.getAllTrackables(Plane.class);
        for (Plane plane : allPlanes) {
            if (plane.getType() == Plane.Type.HORIZONTAL_UPWARD_FACING
                    && plane.getTrackingState() == TrackingState.TRACKING
                    && plane.getSubsumedBy() == null
                    && plane.getExtentX() > 0.1f
                    && plane.getExtentZ() > 0.1f) {
                horizontalPlanes.add(plane);
                hasDetectedPlane = true;
            }
        }

        if (viewportWidth <= 0 || viewportHeight <= 0) {
            return;
        }

        float centerX = viewportWidth * 0.5f;
        float centerY = viewportHeight * 0.5f;
        List<HitResult> hits = frame.hitTest(centerX, centerY);
        for (HitResult hit : hits) {
            Trackable trackable = hit.getTrackable();
            if (trackable instanceof Plane) {
                Plane plane = (Plane) trackable;
                if (plane.getType() == Plane.Type.HORIZONTAL_UPWARD_FACING
                        && plane.getTrackingState() == TrackingState.TRACKING
                        && plane.isPoseInPolygon(hit.getHitPose())) {
                    lastCenterHit = hit;
                    hit.getHitPose().toMatrix(reticleMatrix, 0);
                    hasValidReticleHit = true;
                    break;
                }
            }
        }
    }

    /**
     * Performs a hit test at an explicit screen coordinate (e.g. user tap) or falls back
     * to the current valid center reticle hit.
     */
    public HitResult findPlacementHit(Frame frame, float tapX, float tapY) {
        if (frame != null && tapX >= 0f && tapY >= 0f) {
            List<HitResult> hits = frame.hitTest(tapX, tapY);
            for (HitResult hit : hits) {
                Trackable trackable = hit.getTrackable();
                if (trackable instanceof Plane) {
                    Plane plane = (Plane) trackable;
                    if (plane.getType() == Plane.Type.HORIZONTAL_UPWARD_FACING
                            && plane.getTrackingState() == TrackingState.TRACKING
                            && plane.isPoseInPolygon(hit.getHitPose())) {
                        return hit;
                    }
                }
            }
        }
        return lastCenterHit;
    }

    public List<Plane> getHorizontalPlanes() {
        return horizontalPlanes;
    }

    public boolean hasDetectedPlane() {
        return hasDetectedPlane;
    }

    public boolean hasValidReticleHit() {
        return hasValidReticleHit;
    }

    public float[] getReticleMatrix() {
        return reticleMatrix;
    }

    public Pose getReticlePose() {
        return lastCenterHit != null ? lastCenterHit.getHitPose() : null;
    }
}
