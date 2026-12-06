package com.mitch.lumen;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.provider.Settings;
import android.util.Log;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;

import java.util.HashMap;
import java.util.Map;

/**
 * Remote app buttons (Netflix, YouTube, Prime Video, Apple TV) and the
 * Settings gear.
 * On this TCL TV those buttons were opened by the Google TV launcher, which
 * is disabled so Lumen can be home. This service catches the button and
 * opens the app itself. Every other key passes through untouched.
 *
 * Map can be changed without a rebuild:
 *   adb shell settings put global lumen_keymap "4062=com.netflix.ninja,176=settings,..."
 * A target is an app package, "settings" (the TV's settings) or
 * "action:<intent action>". Every key press is logged:  adb logcat -s LumenKeys
 */
public class KeyService extends AccessibilityService {
    private static final String TAG = "LumenKeys";

    private static Map<Integer, String> defaults() {
        Map<Integer, String> m = new HashMap<>();
        m.put(4062, "com.netflix.ninja");                      // Netflix
        m.put(4065, "com.google.android.youtube.tv");          // YouTube
        m.put(4099, "com.amazon.amazonvideo.livingroom");      // Prime Video
        m.put(4160, "com.apple.atve.androidtv.appletv");       // Apple TV
        m.put(KeyEvent.KEYCODE_SETTINGS, "settings");          // Settings gear (176)
        return m;
    }

    private Map<Integer, String> map() {
        Map<Integer, String> m = defaults();
        try {
            String s = Settings.Global.getString(getContentResolver(), "lumen_keymap");
            if (s != null && !s.trim().isEmpty()) {
                m.clear();
                for (String part : s.split(",")) {
                    String[] kv = part.trim().split("=");
                    if (kv.length == 2) m.put(Integer.parseInt(kv[0].trim()), kv[1].trim());
                }
            }
        } catch (Exception ignored) { }
        return m;
    }

    @Override
    protected boolean onKeyEvent(KeyEvent e) {
        int code = e.getKeyCode();
        if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0)
            Log.i(TAG, "key " + code + " scan " + e.getScanCode());
        String pkg = map().get(code);
        if (pkg == null) return false;                 // not ours: let the TV handle it
        if (e.getAction() == KeyEvent.ACTION_UP && e.getRepeatCount() == 0) launch(pkg);
        return true;
    }

    private void launch(String pkg) {
        if (pkg.equals("settings")) pkg = "action:" + Settings.ACTION_SETTINGS;
        if (pkg.startsWith("action:")) {
            try {
                startActivity(new Intent(pkg.substring(7)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                Log.i(TAG, "opened " + pkg);
            } catch (Exception ex) { Log.w(TAG, "can't open " + pkg, ex); }
            return;
        }
        PackageManager pm = getPackageManager();
        Intent i = pm.getLeanbackLaunchIntentForPackage(pkg);
        if (i == null) i = pm.getLaunchIntentForPackage(pkg);
        if (i == null) { Log.w(TAG, "not installed: " + pkg); return; }
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        try { startActivity(i); Log.i(TAG, "opened " + pkg); } catch (Exception ex) { Log.w(TAG, "can't open " + pkg, ex); }
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) { }
    @Override public void onInterrupt() { }
}
