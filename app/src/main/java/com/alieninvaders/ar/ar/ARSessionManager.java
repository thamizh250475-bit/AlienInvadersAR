package com.alieninvaders.ar.ar;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.opengl.GLES30;

import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.ar.core.ArCoreApk;
import com.google.ar.core.CameraConfig;
import com.google.ar.core.CameraConfigFilter;
import com.google.ar.core.Config;
import com.google.ar.core.Session;

import java.util.EnumSet;
import java.util.List;
import com.google.ar.core.exceptions.CameraNotAvailableException;
import com.google.ar.core.exceptions.UnavailableApkTooOldException;
import com.google.ar.core.exceptions.UnavailableArcoreNotInstalledException;
import com.google.ar.core.exceptions.UnavailableDeviceNotCompatibleException;
import com.google.ar.core.exceptions.UnavailableSdkTooOldException;
import com.google.ar.core.exceptions.UnavailableUserDeclinedInstallationException;

/**
 * Manages ARCore availability checks, Google Play Services for AR installation,
 * camera permissions, and ARCore Session lifecycle.
 */
public final class ARSessionManager {

    public static final int CAMERA_PERMISSION_CODE = 1001;

    private final Activity activity;
    private Session session;
    private boolean installRequested;
    private String lastErrorMessage;

    public ARSessionManager(Activity activity) {
        this.activity = activity;
    }

    public static boolean hasCameraPermission(Activity activity) {
        return ContextCompat.checkSelfPermission(activity, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED;
    }

    public static void requestCameraPermission(Activity activity) {
        ActivityCompat.requestPermissions(
                activity,
                new String[]{Manifest.permission.CAMERA},
                CAMERA_PERMISSION_CODE);
    }

    public static boolean shouldShowCameraRationale(Activity activity) {
        return ActivityCompat.shouldShowRequestPermissionRationale(
                activity,
                Manifest.permission.CAMERA);
    }

    /**
     * Checks ARCore availability and resumes or initializes the Session.
     *
     * @return true if the session is ready and resumed, false if waiting for install/permission or error
     */
    public boolean resumeSession() {
        lastErrorMessage = null;

        if (!hasCameraPermission(activity)) {
            requestCameraPermission(activity);
            return false;
        }

        if (session == null) {
            try {
                ArCoreApk.InstallStatus installStatus =
                        ArCoreApk.getInstance().requestInstall(activity, !installRequested);
                if (installStatus == ArCoreApk.InstallStatus.INSTALL_REQUESTED) {
                    installRequested = true;
                    return false;
                }

                // Verify device compatibility explicitly.
                ArCoreApk.Availability availability =
                        ArCoreApk.getInstance().checkAvailability(activity);
                if (availability == ArCoreApk.Availability.UNSUPPORTED_DEVICE_NOT_CAPABLE) {
                    lastErrorMessage = "This device does not support Google ARCore.";
                    return false;
                }

                session = new Session(activity);
                configureSession(session);
            } catch (UnavailableArcoreNotInstalledException
                     | UnavailableUserDeclinedInstallationException e) {
                lastErrorMessage = "Please install Google Play Services for AR (ARCore) to play.";
                return false;
            } catch (UnavailableApkTooOldException e) {
                lastErrorMessage = "Please update Google Play Services for AR (ARCore).";
                return false;
            } catch (UnavailableSdkTooOldException e) {
                lastErrorMessage = "Please update this app to match the installed ARCore runtime.";
                return false;
            } catch (UnavailableDeviceNotCompatibleException e) {
                lastErrorMessage = "This device is not compatible with Google ARCore.";
                return false;
            } catch (Exception e) {
                lastErrorMessage = "Failed to create ARCore session: " + e.getMessage();
                return false;
            }
        }

        try {
            session.resume();
            return true;
        } catch (CameraNotAvailableException e) {
            lastErrorMessage = "Camera is currently unavailable. Please restart the app.";
            session = null;
            return false;
        }
    }

    private void configureSession(Session targetSession) {
        // Prefer 30 FPS camera config for thermal & battery efficiency on Vivo T4x 5G.
        try {
            CameraConfigFilter filter = new CameraConfigFilter(targetSession);
            filter.setTargetFps(EnumSet.of(CameraConfig.TargetFps.TARGET_FPS_30));
            List<CameraConfig> configs = targetSession.getSupportedCameraConfigs(filter);
            if (!configs.isEmpty()) {
                targetSession.setCameraConfig(configs.get(0));
            }
        } catch (Exception ignored) {
            // Fall back to default camera config if device restricts filtering.
        }

        Config config = new Config(targetSession);
        config.setPlaneFindingMode(Config.PlaneFindingMode.HORIZONTAL);
        config.setUpdateMode(Config.UpdateMode.LATEST_CAMERA_IMAGE);
        config.setFocusMode(Config.FocusMode.AUTO);
        config.setLightEstimationMode(Config.LightEstimationMode.DISABLED);
        targetSession.configure(config);
    }

    public void pauseSession() {
        if (session != null) {
            session.pause();
        }
    }

    public void destroySession() {
        if (session != null) {
            session.close();
            session = null;
        }
    }

    public Session getSession() {
        return session;
    }

    public String getLastErrorMessage() {
        return lastErrorMessage;
    }

    /**
     * Checks whether the current OpenGL context supports ES 3.0+.
     */
    public static boolean isOpenGlEs30Supported() {
        String version = GLES30.glGetString(GLES30.GL_VERSION);
        return version != null && (version.contains("3.") || version.contains("OpenGL ES 3"));
    }
}
