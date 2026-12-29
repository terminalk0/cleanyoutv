package com.gathin.adbar;

import android.accessibilityservice.AccessibilityService;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.ColorDrawable;
import android.media.AudioManager;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;

public final class PlayerBarService extends AccessibilityService {
    static final String ACTION_UPDATE = "com.gathin.adbar.UPDATE";
    static final String PREFS = "adbar_prefs";
    static final String KEY_ENABLED = "enabled";
    static final String KEY_HEIGHT = "height";
    static final String KEY_IN_PLAYER = "in_player";
    static final String DEFAULT_PKG = "ru.kinopoisk.tv";

    private static final long VOL_POLL_MS = 80;
    private static final long VOL_PAIR_GAP_MS = 300;
    private static final long VOL_BURST_END_QUIET_MS = 350;
    private static final long VOL_DOUBLE_MAX_SPAN_MS = 450;

    private WindowManager wm;
    private View bar;
    private WindowManager.LayoutParams lp;
    private boolean inPlayer = false;

    private final Handler volHandler = new Handler(Looper.getMainLooper());
    private AudioManager audio;
    private int lastVolMusic = -1;
    private int lastVolSystem = -1;
    private boolean lastMuted = false;
    private int burstCount = 0;
    private int burstDir = 0;
    private boolean burstLong = false;
    private long burstFirstAt = 0;
    private long burstLastAt = 0;
    private long ignoreVolUntil = 0;

    private final Runnable volTask = new Runnable() {
        @Override
        public void run() {
            try {
                pollVolume();
            } catch (Exception ignored) {
            }
            volHandler.postDelayed(this, VOL_POLL_MS);
        }
    };

    private final BroadcastReceiver updateReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            refresh();
        }
    };

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
        audio = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        registerReceiver(updateReceiver, new IntentFilter(ACTION_UPDATE));
        inPlayer = getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_IN_PLAYER, false);
        refresh();
        initVolumeBaseline();
        volHandler.removeCallbacks(volTask);
        volHandler.post(volTask);
        android.util.Log.i("PlayerBar", "connected, inPlayer=" + inPlayer);
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null || event.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            return;
        }
        CharSequence pkg = event.getPackageName();
        CharSequence cls = event.getClassName();
        applyForeground(pkg != null ? pkg.toString() : "", cls != null ? cls.toString() : "");
    }

    private void applyForeground(String p, String c) {
        String self = getPackageName();
        Boolean nowInPlayer = null;
        if (DEFAULT_PKG.equals(p) && (c.contains("PlayerActivity") || c.startsWith("ru.kinopoisk.player"))) {
            nowInPlayer = Boolean.TRUE;
        } else if (!p.isEmpty() && !self.equals(p) && c.endsWith("Activity")) {
            nowInPlayer = Boolean.FALSE;
        }
        if (nowInPlayer != null && nowInPlayer.booleanValue() != inPlayer) {
            inPlayer = nowInPlayer.booleanValue();
            getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .edit().putBoolean(KEY_IN_PLAYER, inPlayer).apply();
            refresh();
        }
    }

    private void initVolumeBaseline() {
        if (audio == null) return;
        lastVolMusic = audio.getStreamVolume(AudioManager.STREAM_MUSIC);
        lastVolSystem = audio.getStreamVolume(AudioManager.STREAM_SYSTEM);
        lastMuted = audio.isStreamMute(AudioManager.STREAM_MUSIC);
        burstCount = 0;
        burstLong = false;
        burstFirstAt = 0;
        burstLastAt = 0;
        ignoreVolUntil = SystemClock.uptimeMillis() + 500;
    }

    private void pollVolume() {
        if (audio == null) return;
        long now = SystemClock.uptimeMillis();
        int vm = audio.getStreamVolume(AudioManager.STREAM_MUSIC);
        int vs = audio.getStreamVolume(AudioManager.STREAM_SYSTEM);
        boolean m = audio.isStreamMute(AudioManager.STREAM_MUSIC);

        if (lastVolMusic < 0) {
            lastVolMusic = vm;
            lastVolSystem = vs;
            lastMuted = m;
        }

        if (m != lastMuted) {
            lastMuted = m;
            lastVolMusic = vm;
            lastVolSystem = vs;
            burstCount = 0;
            burstLong = false;
            ignoreVolUntil = now + 600;
            return;
        }

        int dm = vm - lastVolMusic;
        int ds = vs - lastVolSystem;
        lastVolMusic = vm;
        lastVolSystem = vs;

        if (dm != 0 || ds != 0) {
            int d = dm != 0 ? dm : ds;
            int ad = Math.abs(d);
            if (now < ignoreVolUntil) {
                burstCount = 0;
                burstLong = false;
            } else if (ad >= 4) {
                burstCount = 0;
                burstLong = true;
                ignoreVolUntil = now + 600;
            } else if (burstCount > 0 && now - burstLastAt <= VOL_PAIR_GAP_MS && Integer.signum(d) == burstDir) {
                burstCount += ad == 2 ? 2 : 1;
                burstLastAt = now;
                if (burstCount >= 3) burstLong = true;
            } else {
                burstCount = ad == 2 ? 2 : 1;
                burstDir = Integer.signum(d);
                burstLong = false;
                burstFirstAt = ad == 2 ? now - 100 : now;
                burstLastAt = now;
            }
        }

        if (burstCount > 0 && now - burstLastAt >= VOL_BURST_END_QUIET_MS) {
            if (!burstLong && burstCount == 2 && burstLastAt - burstFirstAt <= VOL_DOUBLE_MAX_SPAN_MS && inPlayer) {
                setEnabled(burstDir > 0);
            }
            burstCount = 0;
            burstLong = false;
        }
    }

    private void setEnabled(boolean enabled) {
        SharedPreferences prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (prefs.getBoolean(KEY_ENABLED, true) != enabled) {
            prefs.edit().putBoolean(KEY_ENABLED, enabled).apply();
            android.util.Log.i("PlayerBar", "volume gesture set enabled=" + enabled);
        }
        refresh();
    }

    private void refresh() {
        SharedPreferences prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        boolean enabled = prefs.getBoolean(KEY_ENABLED, true);
        int height = prefs.getInt(KEY_HEIGHT, 150);
        boolean show = enabled && inPlayer && height > 0;

        if (show) {
            if (bar == null) {
                bar = new View(this);
                // ~90% opaque (10% transparent) to soften the ad without hiding it completely.
                bar.setBackground(new ColorDrawable(Color.argb(230, 0, 0, 0)));
                lp = new WindowManager.LayoutParams(
                        WindowManager.LayoutParams.MATCH_PARENT,
                        height,
                        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                                | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                                | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                        PixelFormat.TRANSLUCENT);
                lp.gravity = Gravity.BOTTOM | Gravity.LEFT;
                lp.setTitle("adbar");
                try {
                    wm.addView(bar, lp);
                } catch (Exception e) {
                    lp.type = WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY;
                    wm.addView(bar, lp);
                }
            } else {
                lp.height = height;
                wm.updateViewLayout(bar, lp);
            }
        } else {
            removeBar();
        }
    }

    private void removeBar() {
        if (bar != null) {
            wm.removeView(bar);
            bar = null;
        }
    }

    @Override
    public void onInterrupt() {
    }

    @Override
    public boolean onUnbind(Intent intent) {
        volHandler.removeCallbacks(volTask);
        return super.onUnbind(intent);
    }

    @Override
    public void onDestroy() {
        volHandler.removeCallbacks(volTask);
        removeBar();
        try {
            unregisterReceiver(updateReceiver);
        } catch (Exception ignored) {
        }
        super.onDestroy();
    }
}
