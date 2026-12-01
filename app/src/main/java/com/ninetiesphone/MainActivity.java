package com.ninetiesphone;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** The child's home screen: people to "call" on top, then big app cards. */
public class MainActivity extends Activity {
    private Store store;
    private GridLayout grid;
    private LinearLayout callsBox;
    private TextView banner;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        store = new Store(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(Ui.background());
        int pad = Ui.dp(this, 14);
        root.setPadding(0, Ui.dp(this, 52), 0, 0);
        root.setClipToPadding(false);

        FrameLayout header = new FrameLayout(this);
        header.setPadding(pad + Ui.dp(this, 8), 0, pad, 0);
        Family.importSettings(this, store);
        String child = store.childName();
        TextView title = Ui.text(this, child.isEmpty() ? "Hi!" : "Hi " + child + "!", 34, Ui.INK, true);
        greeting = title;
        header.addView(title);
        ImageView lock = new ImageView(this);
        lock.setImageDrawable(new Ui.Icon(Ui.Icon.LOCK, Color.parseColor("#C9BFB2")));
        lock.setContentDescription("Parent settings: press and hold");
        int lp8 = Ui.dp(this, 8);
        lock.setPadding(lp8, lp8, lp8, lp8);
        header.addView(lock, new FrameLayout.LayoutParams(Ui.dp(this, 48), Ui.dp(this, 48),
                Gravity.END | Gravity.CENTER_VERTICAL));
        lock.setOnLongClickListener(v -> {
            openParent();
            return true;
        });
        lock.setOnClickListener(v -> Ui.toast(this, "Press and hold for parents"));
        root.addView(header);

        banner = Ui.button(this, "Kid mode is off. Tap to turn it on", Color.parseColor("#B45309"));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        blp.setMargins(pad, Ui.dp(this, 12), pad, 0);
        banner.setOnClickListener(v -> {
            store.setKidMode(true);
            refresh();
        });
        root.addView(banner, blp);

        callsBox = new LinearLayout(this);
        callsBox.setOrientation(LinearLayout.VERTICAL);
        callsBox.setClipChildren(false);
        grid = new GridLayout(this);
        grid.setColumnCount(2);
        grid.setClipChildren(false);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setClipChildren(false);
        content.setClipToPadding(false);
        content.setPadding(pad, Ui.dp(this, 10), pad, Ui.dp(this, 48));
        content.addView(callsBox);
        content.addView(grid);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
    }

    private TextView greeting;

    private final Runnable returnTick = () -> {
        if (!isFinishing()) {
            refresh();
        }
    };

    @Override
    protected void onPause() {
        super.onPause();
        getWindow().getDecorView().removeCallbacks(returnTick);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!store.hasPin()) {
            startActivity(new Intent(this, ParentActivity.class));
            return;
        }
        Family.importSettings(this, store); // picks up a settings file sent from the computer
        String child = store.childName();
        greeting.setText(child.isEmpty() ? "Hi!" : "Hi " + child + "!");
        Limits.endSession(this);
        stopService(new Intent(this, HomeBubbleService.class));
        refresh();
        // If "My videos" is resting, bring its tile back by itself when the rest is over.
        View decor = getWindow().getDecorView();
        decor.removeCallbacks(returnTick);
        long wait = Limits.msUntilReturn(this, Limits.VID);
        if (wait > 0) {
            decor.postDelayed(returnTick, wait + 500);
        }
        if (getIntent().getBooleanExtra("timeup", false)) {
            getIntent().removeExtra("timeup");
            Ui.toast(this, "Time is finished");
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            Ui.immersive(this);
        }
    }

    @Override
    public void onBackPressed() {
        // The home screen is the bottom of the stack: Back does nothing here.
    }

    private void refresh() {
        Kiosk.grantOwnPermissions(this);
        banner.setVisibility(store.kidMode() ? View.GONE : View.VISIBLE);
        if (store.kidMode()) {
            Kiosk.lock(this, store);
        }
        Ui.immersive(this);
        buildTiles();
    }

    private void openParent() {
        Ui.askPin(this, "Parent PIN", pin -> {
            if (store.checkPin(pin)) {
                startActivity(new Intent(this, ParentActivity.class).putExtra("authed", true));
            } else {
                Ui.toast(this, "Wrong PIN");
            }
        });
    }

    private void buildTiles() {
        grid.removeAllViews();
        callsBox.removeAllViews();
        PackageManager pm = getPackageManager();

        // People first: rows of three picture cards.
        LinearLayout row = null;
        List<Store.Call> calls = store.calls();
        for (int i = 0; i < calls.size(); i++) {
            if (i % 3 == 0) {
                row = new LinearLayout(this);
                row.setWeightSum(3f);
                row.setClipChildren(false);
                callsBox.addView(row);
            }
            row.addView(callTile(calls.get(i), Ui.PASTELS[i % Ui.PASTELS.length]));
        }

        List<String> pkgs = new ArrayList<>(store.apps());
        java.util.Collections.sort(pkgs);
        for (String pkg : pkgs) {
            Intent launch = pm.getLaunchIntentForPackage(pkg);
            if (launch == null) {
                continue;
            }
            try {
                ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
                if (Limits.isTimed(pkg) && Limits.locked(this, Limits.APPS)) {
                    continue; // App time is used up: the tiles are gone until a parent adds time.
                }
                addTile(pm.getApplicationLabel(ai).toString(), pm.getApplicationIcon(ai), 0,
                        v -> openApp(pkg, launch));
            } catch (PackageManager.NameNotFoundException ignored) {
            }
        }
        // Our own screens, each with its own colour and logo.
        if (!Limits.locked(this, Limits.VID)) {
            addTile("My videos", new Ui.Icon(Ui.Icon.PLAY, Color.WHITE), Ui.CORAL, v -> {
                Limits.startSession(this, Limits.VID);
                startActivity(new Intent(this, VideoListActivity.class));
            });
        }
        addTile("Drive", new Ui.TextIcon("\uD83D\uDE97", Color.WHITE), Color.parseColor("#4F5BD5"),
                v -> startActivity(new Intent(this, DriveActivity.class)));
        addTile("Numbers", new Ui.TextIcon("123", Color.WHITE), Color.parseColor("#2FA36B"),
                v -> startActivity(new Intent(this, LearnActivity.class).putExtra("mode", "numbers")));
        addTile("Letters", new Ui.TextIcon("ABC", Color.WHITE), Color.parseColor("#7C5CE0"),
                v -> startActivity(new Intent(this, LearnActivity.class).putExtra("mode", "letters")));
        addTile("Animals", new Ui.Icon(Ui.Icon.PAW, Color.WHITE), Color.parseColor("#D9822B"),
                v -> startActivity(new Intent(this, LearnActivity.class).putExtra("mode", "animals")));
        addTile("Shapes", new Ui.Icon(Ui.Icon.STAR, Color.WHITE), Color.parseColor("#12A5A5"),
                v -> startActivity(new Intent(this, ShapesActivity.class)));
        addTile("Balloons", new Ui.Icon(Ui.Icon.BALLOON, Color.WHITE), Color.parseColor("#E5484D"),
                v -> startActivity(new Intent(this, BalloonActivity.class)));
        addTile("Draw", new Ui.Icon(Ui.Icon.BRUSH, Color.WHITE), Color.parseColor("#D6409F"),
                v -> startActivity(new Intent(this, DrawActivity.class)));
        addTile("Chat", new Ui.TextIcon("💬", Color.WHITE), Color.parseColor("#00A884"),
                v -> startActivity(new Intent(this, ChatActivity.class)));
        addTile("Music", new Ui.TextIcon("♪", Color.WHITE), Color.parseColor("#F2994A"),
                v -> startActivity(new Intent(this, MusicActivity.class)));
        addTile("Camera", new Ui.Icon(Ui.Icon.CAMERA, Color.WHITE), Color.parseColor("#2F86E0"),
                v -> startActivity(new Intent(this, CameraActivity.class)));
    }

    private View callTile(Store.Call c, int tint) {
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER_HORIZONTAL);
        Ui.card(tile, tint, 26);
        tile.setPadding(Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 10));

        // The face sits on a white disc so every picture gets the same clean frame.
        FrameLayout disc = new FrameLayout(this);
        disc.setBackground(Ui.oval(Color.WHITE));
        int dpad = Ui.dp(this, 7);
        disc.setPadding(dpad, dpad, dpad, dpad);
        Bitmap face = Faces.load(this, c.name);
        if (face != null) {
            ImageView iv = new ImageView(this);
            iv.setImageBitmap(face);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            disc.addView(iv);
        } else {
            TextView initial = Ui.text(this, c.name.isEmpty() ? "?" : c.name.substring(0, 1).toUpperCase(),
                    40, Ui.INK, true);
            initial.setGravity(Gravity.CENTER);
            disc.addView(initial, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
        int size = Ui.dp(this, 92);
        tile.addView(disc, new LinearLayout.LayoutParams(size, size));

        TextView t = Ui.text(this, c.name, 19, Ui.INK, true);
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);
        t.setAutoSizeTextTypeUniformWithConfiguration(12, 19, 1, TypedValue.COMPLEX_UNIT_SP);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 30));
        tlp.topMargin = Ui.dp(this, 8);
        tile.addView(t, tlp);
        tile.setContentDescription("Call " + c.name);
        tile.setOnClickListener(v -> startPretendCall(c));

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        int m = Ui.dp(this, 7);
        lp.setMargins(m, m, m, m);
        tile.setLayoutParams(lp);
        return tile;
    }

    private View addTile(String label, Drawable icon, int discColor, View.OnClickListener onClick) {
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER);
        Ui.card(tile, Ui.CARD, 28);
        int pad = Ui.dp(this, 12);
        tile.setPadding(pad, pad, pad, pad);

        ImageView iv = new ImageView(this);
        iv.setImageDrawable(icon);
        int size = Ui.dp(this, 84);
        if (discColor != 0) {
            // Our own icons get a coloured disc so they sit next to real app icons comfortably.
            iv.setBackground(Ui.oval(discColor));
        }
        tile.addView(iv, new LinearLayout.LayoutParams(size, size));

        TextView t = Ui.text(this, label, 20, Ui.INK, true);
        t.setGravity(Gravity.CENTER);
        t.setMaxLines(2);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = Ui.dp(this, 12);
        tile.addView(t, tlp);
        tile.setContentDescription(label);
        tile.setOnClickListener(onClick);

        GridLayout.LayoutParams lp = new GridLayout.LayoutParams(
                GridLayout.spec(GridLayout.UNDEFINED), GridLayout.spec(GridLayout.UNDEFINED, 1f));
        lp.width = 0;
        lp.height = Ui.dp(this, 168);
        int m = Ui.dp(this, 7);
        lp.setMargins(m, m, m, m);
        grid.addView(tile, lp);
        return tile;
    }

    private void openApp(String pkg, Intent launch) {
        if (!Limits.isTimed(pkg)) {
            showHomeBubble();
            startActivity(launch);
            return;
        }
        if (Limits.locked(this, Limits.APPS)) {
            refresh();
            return;
        }
        Limits.startSession(this, Limits.APPS);
        showHomeBubble();
        startActivity(launch);
    }

    /** Other apps get a floating "go home" button, since the system Home button is ignored here. */
    private void showHomeBubble() {
        if (android.provider.Settings.canDrawOverlays(this)) {
            startForegroundService(new Intent(this, HomeBubbleService.class));
        }
    }

    private void startPretendCall(Store.Call c) {
        startActivity(new Intent(this, FakeCallActivity.class)
                .putExtra("name", c.name).putExtra("voice", c.voice));
    }
}
