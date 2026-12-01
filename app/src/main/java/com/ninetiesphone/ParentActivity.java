package com.ninetiesphone;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** PIN-protected settings: call buttons, allowed apps, and leaving kid mode. */
public class ParentActivity extends Activity {
    private static final int BLUE = Color.parseColor("#2F6FED");
    private static final int GREY = Color.parseColor("#495057");
    private static final int RED = Color.parseColor("#C92A2A");

    private Store store;
    private LinearLayout list;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        store = new Store(this);
        // Only reachable through the PIN prompt, or on first run when no PIN exists yet.
        if (store.hasPin() && !getIntent().getBooleanExtra("authed", false)) {
            finish();
            return;
        }
        ScrollView scroll = new ScrollView(this);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 20);
        list.setPadding(pad, Ui.dp(this, 40), pad, pad);
        scroll.addView(list);
        setContentView(scroll);
        if (!store.hasPin()) {
            choosePin(true);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (list != null) {
            build();
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        // Leaving this screen for any reason closes it, so the PIN is needed again.
        if (store.hasPin() && !isChangingConfigurations()) {
            finish();
        }
    }

    private void build() {
        list.removeAllViews();
        list.addView(Ui.text(this, "Parent settings", 28, Ui.INK, true));

        String state = Kiosk.isOwner(this)
                ? (store.kidMode() ? "Kid mode is ON and the phone is locked to it." : "Kid mode is OFF.")
                : "Kid mode works, but the strong lock is not set up yet, so Home and Recents can leave it.";
        addGap(8);
        list.addView(Ui.text(this, state, 16, Ui.MUTED, false));

        section("Your child");
        String child = store.childName();
        list.addView(Ui.text(this, child.isEmpty() ? "No name set. The home screen just says \"Hi!\"."
                : "Name: " + child, 16, Ui.MUTED, false));
        addButton(child.isEmpty() ? "Set your child's name (optional)" : "Change the name", BLUE, v -> askChildName());

        section("Pretend-call buttons");
        List<Store.Call> calls = store.calls();
        if (calls.isEmpty()) {
            list.addView(Ui.text(this, "None yet.", 16, Ui.MUTED, false));
        }
        for (int i = 0; i < calls.size(); i++) {
            final int idx = i;
            Store.Call c = calls.get(i);
            row(c.name + "   (" + ("male".equals(c.voice) ? "man's" : "woman's") + " voice)", "Voice", BLUE,
                    v -> {
                        List<Store.Call> now = store.calls();
                        Store.Call old = now.get(idx);
                        now.set(idx, new Store.Call(old.name, "male".equals(old.voice) ? "female" : "male"));
                        store.setCalls(now);
                        build();
                    }, "Remove", RED, v -> {
                        List<Store.Call> now = store.calls();
                        now.remove(idx);
                        store.setCalls(now);
                        build();
                    });
        }
        for (Store.Call c : calls) {
            int n = Family.voices(this, c.name).size();
            addButton("Record " + c.name + "'s voice" + (n > 0 ? "  (" + n + " recorded)" : "  (optional)"), GREY,
                    v -> startActivity(new Intent(this, RecordActivity.class)
                            .putExtra("name", c.name).putExtra("authed", true)));
        }
        addButton("Add a pretend-call button", BLUE, v -> addCall());
        addGap(6);
        list.addView(Ui.text(this, "These never place a real call: the phone rings, then a voice says hello. "
                + "Record as many clips of the person's own voice as you like, or leave it and a built-in voice speaks. "
                + "A photo for each button is added from the computer with scripts/family.sh; "
                + "without one the button shows the first letter of the name.", 14, Ui.MUTED, false));

        section("Apps on the home screen");
        list.addView(Ui.text(this, store.apps().size() + " chosen", 16, Ui.MUTED, false));
        addButton("Choose apps", BLUE, v -> chooseApps());

        section("Screen time");
        list.addView(Ui.text(this, "Each has its own clock. When the time is used up, its tile disappears "
                + "from the home screen until you give fresh time here.", 16, Ui.MUTED, false));
        timeControls("Other apps", Limits.APPS);
        timeControls("My videos", Limits.VID);

        section("Videos");
        list.addView(Ui.text(this, "Copy videos into the folder Movies/90sPhone on the phone. "
                + "They appear under \"My videos\".", 16, Ui.MUTED, false));

        section("PIN");
        addButton("Change PIN", GREY, v -> choosePin(false));

        section("Mode");
        addButton("Back to kid mode", BLUE, v -> {
            store.setKidMode(true);
            finish();
        });
        addButton("Open phone settings", GREY, v -> leaveTo(new Intent(Settings.ACTION_SETTINGS)));
        addButton("Exit kid mode (full phone)", RED, v -> {
            Intent home = otherHome();
            if (home == null) {
                Ui.toast(this, "No other home screen found");
                return;
            }
            leaveTo(home);
        });
        if (Kiosk.isOwner(this)) {
            addButton("Remove the kiosk lock completely", GREY, v -> new AlertDialog.Builder(this)
                    .setTitle("Remove the kiosk lock?")
                    .setMessage("90sPhone becomes an ordinary app again: Home, Recents and swipe-up will "
                            + "leave it. Setting the lock again needs the computer.")
                    .setPositiveButton("Remove", (d, w) -> {
                        Kiosk.removeOwner(this);
                        build();
                        // Android still lists 90sPhone as the default Home app; let the parent
                        // pick the phone's usual one (an app cannot hand that choice over itself).
                        try {
                            startActivity(new Intent(android.provider.Settings.ACTION_HOME_SETTINGS));
                            Ui.toast(this, "Choose your usual Home app");
                        } catch (RuntimeException ignored) {
                            // no such settings screen on this phone
                        }
                    })
                    .setNegativeButton("Cancel", null)
                    .show());
        }
    }

    /** Turns kid mode off, drops the lock, then opens the given screen. */
    private void leaveTo(Intent target) {
        store.setKidMode(false);
        Kiosk.unlock(this);
        target.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(target);
        } catch (RuntimeException e) {
            Ui.toast(this, "Could not open it");
        }
    }

    private Intent otherHome() {
        Intent q = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
        for (ResolveInfo r : getPackageManager().queryIntentActivities(q, 0)) {
            if (!r.activityInfo.packageName.equals(getPackageName())
                    && !r.activityInfo.packageName.equals("com.android.settings")) {
                return new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                        .setComponent(new ComponentName(r.activityInfo.packageName, r.activityInfo.name));
            }
        }
        return null;
    }

    private void choosePin(boolean firstRun) {
        Ui.askPin(this, firstRun ? "Choose a parent PIN (4 to 8 digits)" : "New PIN (4 to 8 digits)", first -> {
            if (first.length() < 4) {
                Ui.toast(this, "Use at least 4 digits");
                if (firstRun) {
                    choosePin(true);
                }
                return;
            }
            Ui.askPin(this, "Type it again", second -> {
                if (first.equals(second)) {
                    store.setPin(first);
                    Ui.toast(this, "PIN saved");
                    build();
                } else {
                    Ui.toast(this, "The two PINs did not match");
                    if (firstRun) {
                        choosePin(true);
                    }
                }
            });
        });
    }

    private void askChildName() {
        LinearLayout box = new LinearLayout(this);
        int pad = Ui.dp(this, 24);
        box.setPadding(pad, Ui.dp(this, 8), pad, 0);
        EditText name = new EditText(this);
        name.setHint("First name, or leave empty");
        name.setText(store.childName());
        name.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        box.addView(name, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        new AlertDialog.Builder(this)
                .setTitle("Your child's name")
                .setView(box)
                .setPositiveButton("Save", (d, w) -> {
                    store.setChildName(name.getText().toString());
                    build();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void addCall() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 24);
        box.setPadding(pad, Ui.dp(this, 8), pad, 0);
        EditText name = new EditText(this);
        name.setHint("Name, for example Grandma");
        name.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        box.addView(name);
        new AlertDialog.Builder(this)
                .setTitle("New pretend-call button")
                .setView(box)
                .setPositiveButton("Woman's voice", (d, w) -> saveCall(name.getText().toString(), "female"))
                .setNeutralButton("Man's voice", (d, w) -> saveCall(name.getText().toString(), "male"))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void saveCall(String rawName, String voice) {
        String n = rawName.trim();
        if (n.isEmpty()) {
            Ui.toast(this, "A name is needed");
            return;
        }
        List<Store.Call> now = store.calls();
        now.add(new Store.Call(n, voice));
        store.setCalls(now);
        build();
    }

    private void chooseApps() {
        PackageManager pm = getPackageManager();
        Intent q = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> found = pm.queryIntentActivities(q, 0);
        List<String> pkgs = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        found.sort((a, c) -> a.loadLabel(pm).toString().compareToIgnoreCase(c.loadLabel(pm).toString()));
        for (ResolveInfo r : found) {
            String pkg = r.activityInfo.packageName;
            if (pkg.equals(getPackageName()) || pkgs.contains(pkg)) {
                continue;
            }
            pkgs.add(pkg);
            labels.add(r.loadLabel(pm).toString());
        }
        Set<String> chosen = store.apps();
        boolean[] checked = new boolean[pkgs.size()];
        for (int i = 0; i < pkgs.size(); i++) {
            checked[i] = chosen.contains(pkgs.get(i));
        }
        new AlertDialog.Builder(this)
                .setTitle("Apps your child can open")
                .setMultiChoiceItems(labels.toArray(new String[0]), checked, (d, which, on) -> {
                    if (on) {
                        chosen.add(pkgs.get(which));
                    } else {
                        chosen.remove(pkgs.get(which));
                    }
                })
                .setPositiveButton("Save", (d, w) -> {
                    store.setApps(chosen);
                    build();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void timeControls(String label, String group) {
        addGap(10);
        long back = Limits.msUntilReturn(this, group);
        String state = !Limits.locked(this, group) ? (Limits.remainingMs(this, group) / 60000) + " min left"
                : back > 0 ? "time is used up, comes back in " + (back / 60000 + 1) + " min"
                : "time is used up, tile hidden";
        list.addView(Ui.text(this, label + ": " + state, 17, Ui.INK, true));
        addButton(label + " limit: " + Limits.limitMin(this, group) + " minutes (tap to change)", BLUE, v -> {
            int cur = Limits.limitMin(this, group);
            int nextMin = Limits.CHOICES_MIN[0];
            for (int i = 0; i < Limits.CHOICES_MIN.length; i++) {
                if (Limits.CHOICES_MIN[i] == cur) {
                    nextMin = Limits.CHOICES_MIN[(i + 1) % Limits.CHOICES_MIN.length];
                }
            }
            Limits.setLimitMin(this, group, nextMin);
            build();
        });
        addButton("Give fresh " + label + " time now", GREY, v -> {
            Limits.unlock(this, group);
            build();
        });
    }

    private void section(String title) {
        addGap(28);
        list.addView(Ui.text(this, title, 20, Ui.INK, true));
        addGap(6);
    }

    private void addGap(int dp) {
        View v = new View(this);
        list.addView(v, new LinearLayout.LayoutParams(1, Ui.dp(this, dp)));
    }

    private void addButton(String label, int color, View.OnClickListener l) {
        TextView b = Ui.button(this, label, color);
        b.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 10);
        list.addView(b, lp);
    }

    private void row(String label, String action, int color, View.OnClickListener l,
                     String action2, int color2, View.OnClickListener l2) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(android.view.Gravity.CENTER_VERTICAL);
        TextView t = Ui.text(this, label, 17, Ui.INK, false);
        r.addView(t, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView b = Ui.button(this, action, color);
        b.setTextSize(15);
        b.setOnClickListener(l);
        r.addView(b);
        TextView b2 = Ui.button(this, action2, color2);
        b2.setTextSize(15);
        b2.setOnClickListener(l2);
        LinearLayout.LayoutParams b2lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        b2lp.leftMargin = Ui.dp(this, 8);
        r.addView(b2, b2lp);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 8);
        list.addView(r, lp);
    }
}
