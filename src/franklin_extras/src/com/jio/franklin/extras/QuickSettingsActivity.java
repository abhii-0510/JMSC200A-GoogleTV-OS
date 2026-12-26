package com.jio.franklin.extras;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.media.AudioManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.lang.reflect.Method;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Set;

public class QuickSettingsActivity extends Activity {
    private static final String PREF_NAME = "franklin_qs";
    private static final String KEY_LULLABY_END = "lullaby_end_ms";
    private static final int[] LULLABY_MINS = {0, 15, 30, 45};

    private AudioManager audioManager;
    private int maxVol = 15;
    private TextView dateTimeView;
    private TextView volPctView;
    private FrameLayout volFill;
    private FrameLayout volTrack;
    private LinearLayout volBarCard;
    private LinearLayout muteBtn;
    private LinearLayout wifiTile;
    private LinearLayout btTile;
    private LinearLayout displayTile;
    private LinearLayout a11yTile;
    private LinearLayout ramTile;
    private LinearLayout lullabyTile;
    private LinearLayout soundTile;
    private LinearLayout restartTile;
    private boolean confirmRestart = false;
    private int lullabyIdx = 0;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable clockUpdater = new Runnable() {
        @Override
        public void run() {
            if (dateTimeView != null) {
                dateTimeView.setText(new SimpleDateFormat("EEE, d MMM  h:mm a", Locale.US).format(new Date()));
            }
            refreshLullabySummary();
            handler.postDelayed(this, 10000L);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT);
        audioManager = (AudioManager) getSystemService(AUDIO_SERVICE);
        if (audioManager != null) {
            maxVol = Math.max(1, audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
        }

        buildUi();
        refreshAllStates();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshAllStates();
        handler.removeCallbacks(clockUpdater);
        handler.post(clockUpdater);
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(clockUpdater);
        super.onPause();
    }

    private void buildUi() {
        float d = getResources().getDisplayMetrics().density;
        FrameLayout scrim = new FrameLayout(this);
        scrim.setBackgroundColor(0x00000000);
        scrim.setOnClickListener(v -> finish());

        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setBackground(FranklinUiKit.roundBox(this, FranklinUiKit.BG_SHEET, 36, true));
        sheet.setPadding(FranklinUiKit.dp(this, 14), FranklinUiKit.dp(this, 14),
                FranklinUiKit.dp(this, 14), FranklinUiKit.dp(this, 14));
        sheet.setClickable(true);

        FrameLayout.LayoutParams sheetLp = new FrameLayout.LayoutParams(
                FranklinUiKit.dp(this, 404),
                ViewGroup.LayoutParams.WRAP_CONTENT);
        sheetLp.gravity = Gravity.END | Gravity.CENTER_VERTICAL;
        sheetLp.rightMargin = FranklinUiKit.dp(this, 18);
        sheetLp.topMargin = FranklinUiKit.dp(this, 16);
        sheetLp.bottomMargin = FranklinUiKit.dp(this, 16);
        scrim.addView(sheet, sheetLp);

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(content);
        sheet.addView(scroll, new LinearLayout.LayoutParams(-1, -2));

        // Header
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(FranklinUiKit.dp(this, 4), 0, FranklinUiKit.dp(this, 4), FranklinUiKit.dp(this, 8));

        TextView headerTitle = new TextView(this);
        headerTitle.setText("Quick Settings");
        headerTitle.setTextColor(FranklinUiKit.TEXT_PRIMARY);
        headerTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        headerTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        header.addView(headerTitle, new LinearLayout.LayoutParams(0, -2, 1f));

        dateTimeView = new TextView(this);
        dateTimeView.setTextColor(FranklinUiKit.TEXT_SECONDARY);
        dateTimeView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        header.addView(dateTimeView);
        content.addView(header);

        int gap = FranklinUiKit.dp(this, 3);
        int blockGap = FranklinUiKit.dp(this, 7);

        // Top 2x2 Concentric Grid
        wifiTile = FranklinUiKit.makeTile(this, "\uD83D\uDCF6", "Wi-Fi", "Checking...", 20, 6, 6, 6,
                v -> launchSettingsAction(Settings.ACTION_WIFI_SETTINGS));
        btTile = FranklinUiKit.makeTile(this, "\uD83D\uDD17", "Bluetooth", "Checking...", 6, 20, 6, 6,
                v -> launchSettingsAction(Settings.ACTION_BLUETOOTH_SETTINGS));
        displayTile = FranklinUiKit.makeTile(this, "\uD83D\uDDA5", "Display & sound", "1080p 60Hz", 6, 6, 6, 20,
                v -> {
                    startActivity(new Intent(this, DisplayResolutionActivity.class));
                    finish();
                });
        a11yTile = FranklinUiKit.makeTile(this, "\u267F", "Accessibility", "Captions off", 6, 6, 20, 6,
                v -> toggleCaptions());

        content.addView(pairRow(wifiTile, btTile, gap, gap));
        content.addView(pairRow(displayTile, a11yTile, gap, blockGap));

        // Volume Pill Control Row
        LinearLayout volRow = new LinearLayout(this);
        volRow.setOrientation(LinearLayout.HORIZONTAL);
        volRow.setGravity(Gravity.CENTER_VERTICAL);

        muteBtn = FranklinUiKit.makeTile(this, "\uD83D\uDD0A", "", null, 20, 20, 20, 20, v -> toggleMute());
        muteBtn.setPadding(FranklinUiKit.dp(this, 8), FranklinUiKit.dp(this, 6),
                FranklinUiKit.dp(this, 2), FranklinUiKit.dp(this, 6));
        LinearLayout.LayoutParams muteLp = new LinearLayout.LayoutParams(
                FranklinUiKit.dp(this, 42), FranklinUiKit.dp(this, 42));
        muteLp.rightMargin = FranklinUiKit.dp(this, 6);
        volRow.addView(muteBtn, muteLp);

        volBarCard = new LinearLayout(this);
        volBarCard.setOrientation(LinearLayout.HORIZONTAL);
        volBarCard.setGravity(Gravity.CENTER_VERTICAL);
        volBarCard.setFocusable(true);
        volBarCard.setFocusableInTouchMode(true);
        volBarCard.setClickable(true);
        volBarCard.setBackground(FranklinUiKit.cardBackground(
                this, FranklinUiKit.BG_CARD, 0xFF2B2E38, 20, 20, 20, 20, false));
        volBarCard.setPadding(FranklinUiKit.dp(this, 12), FranklinUiKit.dp(this, 8),
                FranklinUiKit.dp(this, 14), FranklinUiKit.dp(this, 8));

        volTrack = new FrameLayout(this);
        volTrack.setBackground(FranklinUiKit.roundBox(this, 0xFF343844, 999, false));
        volTrack.setClipToOutline(true);
        volTrack.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), FranklinUiKit.dp(QuickSettingsActivity.this, 999));
            }
        });

        volFill = new FrameLayout(this);
        volFill.setBackgroundColor(FranklinUiKit.TEXT_PRIMARY);
        volTrack.addView(volFill, new FrameLayout.LayoutParams(0, -1));

        LinearLayout.LayoutParams trackLp = new LinearLayout.LayoutParams(0, FranklinUiKit.dp(this, 14), 1f);
        trackLp.rightMargin = FranklinUiKit.dp(this, 10);
        volBarCard.addView(volTrack, trackLp);

        volPctView = new TextView(this);
        volPctView.setText("74%");
        volPctView.setTextColor(FranklinUiKit.TEXT_PRIMARY);
        volPctView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        volPctView.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        volBarCard.addView(volPctView);

        volBarCard.setOnKeyListener((v, keyCode, event) -> {
            if (event.getAction() == KeyEvent.ACTION_DOWN) {
                if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
                    stepVolume(1);
                    return true;
                } else if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT) {
                    stepVolume(-1);
                    return true;
                } else if (keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER) {
                    toggleMute();
                    return true;
                }
            }
            return false;
        });

        LinearLayout.LayoutParams volRowLp = new LinearLayout.LayoutParams(-1, -2);
        volRowLp.bottomMargin = blockGap;
        volRow.addView(volBarCard, new LinearLayout.LayoutParams(0, FranklinUiKit.dp(this, 42), 1f));
        content.addView(volRow, volRowLp);

        // Quick Links + Firmware Actions
        LinearLayout homeTile = FranklinUiKit.makeTile(this, "\uD83C\uDFE0", "Launcher", "Home settings", 20, 6, 6, 6,
                v -> openHomeSettings());
        LinearLayout allTile = FranklinUiKit.makeTile(this, "\u2699", "TV Settings", "System settings", 6, 20, 6, 6,
                v -> launchTvSettings());
        content.addView(pairRow(homeTile, allTile, gap, gap));

        ramTile = FranklinUiKit.makeTile(this, "\u26A1", "Optimize RAM", "Free memory", 6, 6, 6, 20,
                v -> optimizeRam());
        soundTile = FranklinUiKit.makeTile(this, "\uD83D\uDD14", "System sounds", "Off", 6, 6, 20, 6,
                v -> toggleSystemSounds());
        content.addView(pairRow(ramTile, soundTile, gap, blockGap));

        // Bottom Power / Dream 2x2 Grid (Fits completely on 1080p)
        LinearLayout dreamTile = FranklinUiKit.makeTile(this, "\uD83D\uDDBC", "Screensaver", "Start now", 20, 6, 6, 6,
                v -> startScreensaver());
        lullabyTile = FranklinUiKit.makeTile(this, "\uD83C\uDF19", "Lullaby", "Off", 6, 20, 6, 6,
                v -> cycleLullaby());
        LinearLayout sleepTile = FranklinUiKit.makeTile(this, "\u23FB", "Sleep", "Standby", 6, 6, 6, 20,
                v -> goToSleep());
        restartTile = FranklinUiKit.makeTile(this, "\u21BB", "Restart", "Reboot box", 6, 6, 20, 6,
                v -> handleRestartClick());

        content.addView(pairRow(dreamTile, lullabyTile, gap, gap));
        content.addView(pairRow(sleepTile, restartTile, gap, 0));

        sheet.setAlpha(0f);
        sheet.setTranslationX(FranklinUiKit.dp(this, 32));
        sheet.animate().alpha(1f).translationX(0f).setDuration(180).start();

        setContentView(scrim);
        wifiTile.requestFocus();
    }

    private LinearLayout pairRow(View left, View right, int innerGap, int bottomMargin) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams lpL = new LinearLayout.LayoutParams(0, -1, 1f);
        lpL.rightMargin = innerGap;
        row.addView(left, lpL);
        LinearLayout.LayoutParams lpR = new LinearLayout.LayoutParams(0, -1, 1f);
        row.addView(right, lpR);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(-1, -2);
        rowLp.bottomMargin = bottomMargin;
        row.setLayoutParams(rowLp);
        return row;
    }

    private void refreshAllStates() {
        refreshWifi();
        refreshBluetooth();
        refreshDisplay();
        refreshCaptions();
        refreshVolume();
        refreshRam();
        refreshLullabySummary();
        refreshSoundEffects();
    }

    private void refreshWifi() {
        String title = "Wi-Fi";
        String sub = "Disconnected";
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
            Network net = cm != null ? cm.getActiveNetwork() : null;
            NetworkCapabilities nc = (cm != null && net != null) ? cm.getNetworkCapabilities(net) : null;
            if (nc != null && nc.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) {
                title = "Ethernet";
                sub = "Connected";
            } else if (nc != null && nc.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                title = "Wi-Fi connected";
                String ssid = "Online";
                String band = "";
                try {
                    WifiManager wm = (WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE);
                    WifiInfo info = wm != null ? wm.getConnectionInfo() : null;
                    if (info != null) {
                        int freq = info.getFrequency();
                        if (freq >= 4900) band = "5 GHz";
                        else if (freq >= 2400) band = "2.4 GHz";
                        String raw = info.getSSID();
                        if (raw != null) raw = raw.replace("\"", "");
                        if (raw != null && !raw.isEmpty() && !"<unknown ssid>".equals(raw)) ssid = raw;
                    }
                } catch (Throwable ignored) {}
                sub = band.isEmpty() ? ssid : band + " \u00B7 " + ssid;
                if ("Online".equals(ssid)) {
                    new Thread(() -> {
                        String line = SysExec.runRootOutput("dumpsys wifi | grep -m1 'mWifiInfo'");
                        if (line != null && line.contains("SSID: ")) {
                            int sIdx = line.indexOf("SSID: ") + 6;
                            int eIdx = line.indexOf(',', sIdx);
                            String parsedSsid = (eIdx > sIdx) ? line.substring(sIdx, eIdx).trim() : "";
                            if (!parsedSsid.isEmpty() && !"<unknown ssid>".equals(parsedSsid)) {
                                String b = line.contains("Frequency: 5") ? "5 GHz" : "2.4 GHz";
                                handler.post(() -> FranklinUiKit.updateTileSub(wifiTile, b + " \u00B7 " + parsedSsid));
                            }
                        }
                    }).start();
                }
            } else {
                WifiManager wm = (WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE);
                sub = (wm != null && wm.isWifiEnabled()) ? "Disconnected" : "Off";
            }
        } catch (Throwable ignored) {}
        FranklinUiKit.updateTileTitle(wifiTile, title);
        FranklinUiKit.updateTileSub(wifiTile, sub);
    }

    private void refreshBluetooth() {
        String sub = "Off";
        try {
            BluetoothAdapter ba = BluetoothAdapter.getDefaultAdapter();
            if (ba != null && ba.isEnabled()) {
                Set<BluetoothDevice> bonded = ba.getBondedDevices();
                int count = bonded == null ? 0 : bonded.size();
                sub = count > 0 ? count + " paired" : "On";
            }
        } catch (Throwable ignored) {}
        FranklinUiKit.updateTileSub(btTile, sub);
    }

    private void refreshDisplay() {
        String sub = "Auto";
        try {
            android.graphics.Point pt = new android.graphics.Point();
            getWindowManager().getDefaultDisplay().getRealSize(pt);
            int rate = Math.round(getWindowManager().getDefaultDisplay().getRefreshRate());
            int h = Math.min(pt.x, pt.y);
            String label = h >= 2160 ? "2160p 4K" : (h >= 1440 ? "1440p" : (h >= 1080 ? "1080p" : (h + "p")));
            sub = label + " \u00B7 " + rate + "Hz";
        } catch (Throwable ignored) {}
        FranklinUiKit.updateTileSub(displayTile, sub);
    }

    private void refreshCaptions() {
        boolean on = Settings.Secure.getInt(getContentResolver(), "accessibility_captioning_enabled", 0) == 1;
        FranklinUiKit.updateTileSub(a11yTile, on ? "Captions on" : "Captions off");
    }

    private void toggleCaptions() {
        int cur = Settings.Secure.getInt(getContentResolver(), "accessibility_captioning_enabled", 0);
        int next = cur == 1 ? 0 : 1;
        Settings.Secure.putInt(getContentResolver(), "accessibility_captioning_enabled", next);
        refreshCaptions();
    }

    private void refreshVolume() {
        if (audioManager == null) return;
        int cur = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC);
        boolean muted = audioManager.isStreamMute(AudioManager.STREAM_MUSIC) || cur == 0;
        int pct = Math.round((cur * 100f) / maxVol);
        volPctView.setText(muted ? "Muted" : pct + "%");
        FranklinUiKit.updateTileTitle(muteBtn, muted ? "\uD83D\uDD07" : "\uD83D\uDD0A");
        volTrack.post(() -> {
            int tw = volTrack.getWidth();
            if (tw > 0) {
                ViewGroup.LayoutParams lp = volFill.getLayoutParams();
                lp.width = muted ? 0 : Math.max(FranklinUiKit.dp(this, 8), (tw * pct) / 100);
                volFill.setLayoutParams(lp);
            }
        });
    }

    private void stepVolume(int delta) {
        if (audioManager == null) return;
        int cur = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC);
        int next = Math.max(0, Math.min(maxVol, cur + delta));
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, next, 0);
        refreshVolume();
    }

    private void toggleMute() {
        if (audioManager == null) return;
        boolean muted = audioManager.isStreamMute(AudioManager.STREAM_MUSIC);
        audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC,
                muted ? AudioManager.ADJUST_UNMUTE : AudioManager.ADJUST_MUTE, 0);
        refreshVolume();
    }

    private void refreshRam() {
        try {
            ActivityManager am = (ActivityManager) getSystemService(ACTIVITY_SERVICE);
            ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
            if (am != null) {
                am.getMemoryInfo(mi);
                long usedMb = (mi.totalMem - mi.availMem) / (1024L * 1024L);
                long totalMb = mi.totalMem / (1024L * 1024L);
                FranklinUiKit.updateTileSub(ramTile, usedMb + " / " + totalMb + " MB");
            }
        } catch (Throwable ignored) {}
    }

    private void optimizeRam() {
        FranklinUiKit.updateTileSub(ramTile, "Cleaning...");
        new Thread(() -> {
            if (!SysExec.sendIpcCommand("ram_clear")) {
                SysExec.runRoot("/data/adb/modules/jio_stb_optimize/clear_ram_now.sh quiet");
            }
            try { Thread.sleep(250); } catch (InterruptedException ignored) {}
            handler.post(() -> {
                refreshRam();
                Toast.makeText(this, "Background memory optimized", Toast.LENGTH_SHORT).show();
            });
        }).start();
    }

    private void refreshSoundEffects() {
        boolean on = Settings.System.getInt(getContentResolver(), Settings.System.SOUND_EFFECTS_ENABLED, 0) == 1;
        FranklinUiKit.updateTileSub(soundTile, on ? "On" : "Off");
    }

    private void toggleSystemSounds() {
        int cur = Settings.System.getInt(getContentResolver(), Settings.System.SOUND_EFFECTS_ENABLED, 0);
        Settings.System.putInt(getContentResolver(), Settings.System.SOUND_EFFECTS_ENABLED, cur == 1 ? 0 : 1);
        refreshSoundEffects();
    }

    private void refreshLullabySummary() {
        SharedPreferences sp = getSharedPreferences(PREF_NAME, MODE_PRIVATE);
        long endMs = sp.getLong(KEY_LULLABY_END, 0L);
        long now = System.currentTimeMillis();
        if (endMs > now) {
            long remMin = Math.max(1, (endMs - now + 59999L) / 60000L);
            FranklinUiKit.updateTileSub(lullabyTile, remMin + "m left");
        } else {
            sp.edit().remove(KEY_LULLABY_END).apply();
            FranklinUiKit.updateTileSub(lullabyTile, "Off");
        }
    }

    private void cycleLullaby() {
        lullabyIdx = (lullabyIdx + 1) % LULLABY_MINS.length;
        int mins = LULLABY_MINS[lullabyIdx];
        AlarmManager am = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
        PendingIntent pi = PendingIntent.getBroadcast(this, 77,
                new Intent(this, LullabyReceiver.class), PendingIntent.FLAG_UPDATE_CURRENT);
        SharedPreferences sp = getSharedPreferences(PREF_NAME, MODE_PRIVATE);
        if (mins == 0) {
            if (am != null) am.cancel(pi);
            sp.edit().remove(KEY_LULLABY_END).apply();
            FranklinUiKit.updateTileSub(lullabyTile, "Off");
        } else {
            long end = System.currentTimeMillis() + mins * 60_000L;
            if (am != null) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, end, pi);
            sp.edit().putLong(KEY_LULLABY_END, end).apply();
            FranklinUiKit.updateTileSub(lullabyTile, mins + "m timer");
        }
    }

    private void startScreensaver() {
        finish();
        new Thread(() -> {
            try {
                Class<?> sm = Class.forName("android.os.ServiceManager");
                IBinder b = (IBinder) sm.getMethod("getService", String.class).invoke(null, "dreams");
                Class<?> stub = Class.forName("android.service.dreams.IDreamManager$Stub");
                Object dm = stub.getMethod("asInterface", IBinder.class).invoke(null, b);
                Method dream = dm.getClass().getMethod("dream");
                dream.invoke(dm);
                return;
            } catch (Throwable ignored) {}
            if (!SysExec.sendIpcCommand("dream")) {
                SysExec.runRoot("am start -a android.intent.action.MAIN -n com.android.systemui/.Somnambulator");
            }
        }).start();
    }

    private void goToSleep() {
        finish();
        new Thread(() -> {
            if (!SysExec.sendIpcCommand("sleep")) SysExec.runRoot("input keyevent 223");
        }).start();
    }

    private void handleRestartClick() {
        if (!confirmRestart) {
            confirmRestart = true;
            FranklinUiKit.updateTileSub(restartTile, "Press again");
            handler.postDelayed(() -> {
                confirmRestart = false;
                FranklinUiKit.updateTileSub(restartTile, "Reboot box");
            }, 3500L);
        } else {
            finish();
            new Thread(() -> {
                if (!SysExec.sendIpcCommand("reboot")) SysExec.runRoot("svc power reboot");
            }).start();
        }
    }

    private void openHomeSettings() {
        try {
            Intent i = new Intent("com.gathin.tvhome.ACTION_LAUNCHER_SETTINGS");
            if (i.resolveActivity(getPackageManager()) != null) {
                startActivity(i);
                finish();
                return;
            }
            startActivity(new Intent(Settings.ACTION_HOME_SETTINGS));
            finish();
        } catch (Throwable t) {
            launchSettingsAction(Settings.ACTION_SETTINGS);
        }
    }

    private void launchTvSettings() {
        try {
            Intent aosp = new Intent().setClassName("com.android.tv.settings", "com.android.tv.settings.MainSettings");
            if (aosp.resolveActivity(getPackageManager()) != null) {
                startActivity(aosp);
                finish();
                return;
            }
        } catch (Throwable ignored) {}
        launchSettingsAction(Settings.ACTION_SETTINGS);
    }

    private void launchSettingsAction(String action) {
        try {
            startActivity(new Intent(action));
            finish();
        } catch (Throwable t) {
            Toast.makeText(this, "Settings unavailable", Toast.LENGTH_SHORT).show();
        }
    }
}
