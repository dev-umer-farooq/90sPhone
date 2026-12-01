package com.ninetiesphone;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.SurfaceTexture;
import android.hardware.Camera;
import android.media.MediaActionSound;
import android.os.Bundle;
import android.view.Gravity;
import android.view.TextureView;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;

import java.util.List;

/**
 * A play camera on the front lens: live preview, a big shutter button that clicks, flashes and shows the
 * "photo" for a moment. Nothing is ever written to storage.
 */
@SuppressWarnings("deprecation")
public class CameraActivity extends Activity implements TextureView.SurfaceTextureListener {
    private TextureView preview;
    private ImageView frozen;
    private View flash;
    private Camera camera;
    private int cameraId;
    private final MediaActionSound sound = new MediaActionSound();

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        sound.load(MediaActionSound.SHUTTER_CLICK);
        // Selfie camera only: a toddler mostly wants to see their own face.
        cameraId = firstCamera(Camera.CameraInfo.CAMERA_FACING_FRONT);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.parseColor("#14181F"));

        preview = new TextureView(this);
        preview.setSurfaceTextureListener(this);
        root.addView(preview, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT, Gravity.CENTER));

        frozen = new ImageView(this);
        frozen.setScaleType(ImageView.ScaleType.FIT_XY);
        frozen.setVisibility(View.GONE);
        root.addView(frozen, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        flash = new View(this);
        flash.setBackgroundColor(Color.WHITE);
        flash.setAlpha(0f);
        root.addView(flash, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        // Shutter: a white ring with a coral centre, big enough for a small thumb.
        FrameLayout shutter = new FrameLayout(this);
        shutter.setBackground(Ui.oval(Color.WHITE));
        shutter.setElevation(Ui.dp(this, 6));
        View core = new View(this);
        core.setBackground(Ui.oval(Ui.CORAL));
        int inset = Ui.dp(this, 8);
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT);
        clp.setMargins(inset, inset, inset, inset);
        shutter.addView(core, clp);
        shutter.setContentDescription("Take a picture");
        shutter.setOnClickListener(v -> snap());
        FrameLayout.LayoutParams slp = new FrameLayout.LayoutParams(Ui.dp(this, 84), Ui.dp(this, 84),
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        slp.bottomMargin = Ui.dp(this, 20);
        root.addView(shutter, slp);

        setContentView(root);
        Ui.backButton(this);
    }

    private static int firstCamera(int facing) {
        Camera.CameraInfo info = new Camera.CameraInfo();
        for (int i = 0; i < Camera.getNumberOfCameras(); i++) {
            Camera.getCameraInfo(i, info);
            if (info.facing == facing) {
                return i;
            }
        }
        return 0;
    }

    private void open() {
        if (camera != null || !preview.isAvailable()) {
            return;
        }
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.CAMERA}, 1);
            return;
        }
        try {
            camera = Camera.open(cameraId);
            Camera.CameraInfo info = new Camera.CameraInfo();
            Camera.getCameraInfo(cameraId, info);
            // The activity is fixed to portrait, so the sensor image only needs this one turn.
            camera.setDisplayOrientation(info.facing == Camera.CameraInfo.CAMERA_FACING_FRONT
                    ? (360 - info.orientation) % 360 : info.orientation);
            Camera.Parameters p = camera.getParameters();
            Camera.Size best = bestSize(p.getSupportedPreviewSizes());
            if (best != null) {
                p.setPreviewSize(best.width, best.height);
                fit(best);
            }
            List<String> focus = p.getSupportedFocusModes();
            if (focus != null && focus.contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE)) {
                p.setFocusMode(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE);
            }
            camera.setParameters(p);
            camera.setPreviewTexture(preview.getSurfaceTexture());
            camera.startPreview();
        } catch (Exception e) {
            close();
            Ui.toast(this, "The camera is busy");
        }
    }

    /** Picks the preview size closest to the screen's shape, preferring larger ones. */
    private Camera.Size bestSize(List<Camera.Size> sizes) {
        if (sizes == null) {
            return null;
        }
        View root = (View) preview.getParent();
        float want = root.getHeight() / (float) Math.max(1, root.getWidth());
        Camera.Size best = null;
        float bestScore = Float.MAX_VALUE;
        for (Camera.Size s : sizes) {
            if (s.width > 1920) {
                continue;
            }
            float score = Math.abs(s.width / (float) s.height - want) - s.width / 100000f;
            if (score < bestScore) {
                bestScore = score;
                best = s;
            }
        }
        return best;
    }

    /** Sizes the preview so the picture is not stretched: full width, height by its real ratio. */
    private void fit(Camera.Size s) {
        View root = (View) preview.getParent();
        int w = root.getWidth();
        int h = Math.round(w * (s.width / (float) s.height));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(w, h, Gravity.CENTER);
        preview.setLayoutParams(lp);
        frozen.setLayoutParams(new FrameLayout.LayoutParams(w, h, Gravity.CENTER));
    }

    private void close() {
        if (camera != null) {
            try {
                camera.stopPreview();
            } catch (RuntimeException ignored) {
            }
            camera.release();
            camera = null;
        }
    }

    /** Click, flash, hold the picture on screen briefly, then back to live. Never saved. */
    private void snap() {
        if (camera == null || frozen.getVisibility() == View.VISIBLE) {
            return;
        }
        sound.play(MediaActionSound.SHUTTER_CLICK);
        Bitmap shot = preview.getBitmap();
        frozen.setImageBitmap(shot);
        frozen.setVisibility(View.VISIBLE);
        frozen.setScaleX(1f);
        frozen.setScaleY(1f);
        flash.setAlpha(0.9f);
        flash.animate().alpha(0f).setDuration(260);
        frozen.animate().scaleX(0.86f).scaleY(0.86f).setDuration(260);
        frozen.postDelayed(() -> {
            frozen.setVisibility(View.GONE);
            frozen.setImageBitmap(null);
            if (shot != null) {
                shot.recycle();
            }
        }, 1800);
    }

    @Override
    protected void onResume() {
        super.onResume();
        Ui.immersive(this);
        open();
    }

    @Override
    protected void onPause() {
        super.onPause();
        close();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        sound.release();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) {
            open();
        }
    }

    @Override
    public void onSurfaceTextureAvailable(SurfaceTexture s, int w, int h) {
        open();
    }

    @Override
    public void onSurfaceTextureSizeChanged(SurfaceTexture s, int w, int h) {
    }

    @Override
    public boolean onSurfaceTextureDestroyed(SurfaceTexture s) {
        close();
        return true;
    }

    @Override
    public void onSurfaceTextureUpdated(SurfaceTexture s) {
    }
}
