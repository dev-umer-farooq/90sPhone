package com.ninetiesphone;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.media.ThumbnailUtils;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Size;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Shows the videos the parent copied to Movies/90sPhone as a wall of big thumbnails. */
public class VideoListActivity extends Activity {
    private static final List<String> EXT = Arrays.asList("mp4", "mkv", "webm", "3gp", "mov", "m4v", "avi");
    private final ExecutorService pool = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private LinearLayout list;
    private boolean loaded;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 16);
        // The bottom strip belongs to the back button, so scrolling content never slides under it.
        root.setPadding(0, Ui.dp(this, 52), 0, Ui.dp(this, Ui.BACK_STRIP_DP));
        root.setBackground(Ui.background());
        root.setClipToPadding(false);

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setClipChildren(false);
        header.setPadding(pad, 0, pad, 0);
        TextView title = Ui.text(this, "My videos", 30, Ui.INK, true);
        title.setPadding(Ui.dp(this, 8), 0, 0, 0);
        header.addView(title);
        root.addView(header);

        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setClipChildren(false);
        list.setClipToPadding(false);
        list.setPadding(pad + Ui.dp(this, 4), Ui.dp(this, 10), pad + Ui.dp(this, 4), Ui.dp(this, 16));
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(list);
        root.addView(scroll, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
        Ui.backButton(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        Ui.immersive(this);
        if (checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.READ_EXTERNAL_STORAGE}, 1);
            return;
        }
        load();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) {
            load();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        pool.shutdownNow();
    }

    static ArrayList<String> findVideos() {
        ArrayList<String> out = new ArrayList<>();
        collect(Store.videoDir(), out, 0);
        java.util.Collections.sort(out, String.CASE_INSENSITIVE_ORDER);
        return out;
    }

    private static void collect(File dir, List<String> out, int depth) {
        File[] files = dir.listFiles();
        if (files == null) {
            return;
        }
        for (File f : files) {
            if (f.isDirectory() && depth < 2) {
                collect(f, out, depth + 1);
            } else if (f.isFile()) {
                String n = f.getName().toLowerCase(Locale.ROOT);
                int dot = n.lastIndexOf('.');
                if (dot > 0 && EXT.contains(n.substring(dot + 1))) {
                    out.add(f.getAbsolutePath());
                }
            }
        }
    }

    /**
     * Small picture for one video. Pulling a frame out of a video is slow on this phone, so
     * each one is made once and kept as a little JPEG in the app's cache.
     */
    private Bitmap thumbnail(File video) {
        File dir = new File(getCacheDir(), "thumbs");
        dir.mkdirs();
        File cached = new File(dir, Integer.toHexString(video.getAbsolutePath().hashCode())
                + "_" + video.length() + ".jpg");
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inPreferredConfig = Bitmap.Config.RGB_565;
        if (cached.exists()) {
            Bitmap b = BitmapFactory.decodeFile(cached.getPath(), o);
            if (b != null) {
                return b;
            }
        }
        try {
            Bitmap full = ThumbnailUtils.createVideoThumbnail(video, new Size(320, 320), null);
            try (FileOutputStream out = new FileOutputStream(cached)) {
                full.compress(Bitmap.CompressFormat.JPEG, 80, out);
            }
            full.recycle();
            return BitmapFactory.decodeFile(cached.getPath(), o);
        } catch (Exception e) {
            // No thumbnail for this file; the plain card stays.
            return null;
        }
    }

    private void load() {
        // Build the wall once per visit; rebuilding it on every return from the player made
        // the phone redo all the thumbnails and stutter.
        if (loaded) {
            return;
        }
        loaded = true;
        list.removeAllViews();
        ArrayList<String> videos = findVideos();
        // A different order every visit, so the same few are not always on top.
        java.util.Collections.shuffle(videos);
        if (videos.isEmpty()) {
            TextView empty = Ui.text(this, "No videos yet.\nAsk a grown-up to add some.", 20, Ui.MUTED, false);
            empty.setPadding(0, Ui.dp(this, 24), 0, 0);
            list.addView(empty);
            return;
        }
        // A picture wall: two big thumbnails per row and no file names, since the child cannot read
        // and camera files are called things like IMG_4542.
        LinearLayout row = null;
        for (int i = 0; i < videos.size(); i++) {
            final int index = i;
            File f = new File(videos.get(i));
            if (i % 2 == 0) {
                row = new LinearLayout(this);
                row.setWeightSum(2f);
                row.setClipChildren(false);
                list.addView(row);
            }
            FrameLayout cell = new FrameLayout(this);
            Ui.card(cell, Color.parseColor("#F1E6D8"), 22);
            cell.setClipToOutline(true);

            ImageView thumb = new ImageView(this);
            thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
            cell.addView(thumb, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

            ImageView play = new ImageView(this);
            play.setImageDrawable(new Ui.Icon(Ui.Icon.PLAY, Color.WHITE));
            play.setBackground(Ui.oval(0x99000000));
            cell.addView(play, new FrameLayout.LayoutParams(Ui.dp(this, 52), Ui.dp(this, 52), Gravity.CENTER));

            cell.setContentDescription("Video " + (i + 1));
            cell.setOnClickListener(v -> startActivity(new Intent(this, PlayerActivity.class)
                    .putStringArrayListExtra("videos", videos).putExtra("index", index)));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(this, 190), 1f);
            int m = Ui.dp(this, 6);
            lp.setMargins(m, m, m, m);
            row.addView(cell, lp);

            pool.execute(() -> {
                Bitmap bmp = thumbnail(f);
                if (bmp != null) {
                    main.post(() -> thumb.setImageBitmap(bmp));
                }
            });
        }
    }
}
