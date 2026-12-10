package com.alieninvaders.ar.ar;

import android.content.Context;
import android.hardware.display.DisplayManager;
import android.view.Display;
import android.view.WindowManager;

import com.google.ar.core.Session;

/**
 * Tracks Android display rotation and viewport dimensions so ARCore's camera feed
 * and projection matrix remain aligned when the user rotates the phone.
 */
public final class DisplayRotationHelper implements DisplayManager.DisplayListener {

    private final DisplayManager displayManager;
    private final WindowManager windowManager;
    private boolean viewportChanged;
    private int viewportWidth;
    private int viewportHeight;

    public DisplayRotationHelper(Context context) {
        this.displayManager = (DisplayManager) context.getSystemService(Context.DISPLAY_SERVICE);
        this.windowManager = (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
    }

    public void onResume() {
        if (displayManager != null) {
            displayManager.registerDisplayListener(this, null);
        }
    }

    public void onPause() {
        if (displayManager != null) {
            displayManager.unregisterDisplayListener(this);
        }
    }

    public void onSurfaceChanged(int width, int height) {
        viewportWidth = width;
        viewportHeight = height;
        viewportChanged = true;
    }

    public void updateSessionIfNeeded(Session session) {
        if (viewportChanged && session != null) {
            int displayRotation = getDisplayRotation();
            session.setDisplayGeometry(displayRotation, viewportWidth, viewportHeight);
            viewportChanged = false;
        }
    }

    public int getDisplayRotation() {
        if (windowManager == null) {
            return 0;
        }
        Display display = windowManager.getDefaultDisplay();
        return display != null ? display.getRotation() : 0;
    }

    public int getViewportWidth() {
        return viewportWidth;
    }

    public int getViewportHeight() {
        return viewportHeight;
    }

    @Override
    public void onDisplayAdded(int displayId) {
    }

    @Override
    public void onDisplayRemoved(int displayId) {
    }

    @Override
    public void onDisplayChanged(int displayId) {
        viewportChanged = true;
    }
}
