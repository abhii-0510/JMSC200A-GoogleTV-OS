package com.jio.franklin.extras;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.media.AudioManager;
import android.os.Handler;
import android.os.Looper;

public class LullabyReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        PendingResult pr = goAsync();
        final AudioManager am = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        final int startVol = am != null ? am.getStreamVolume(AudioManager.STREAM_MUSIC) : 0;
        final Handler h = new Handler(Looper.getMainLooper());
        final int[] step = {0};
        Runnable fade = new Runnable() {
            @Override
            public void run() {
                step[0]++;
                if (am != null && startVol > 0 && step[0] <= 5) {
                    int target = Math.max(0, startVol - (startVol * step[0]) / 5);
                    am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0);
                    h.postDelayed(this, 600L);
                    return;
                }
                new Thread(() -> {
                    if (!SysExec.sendIpcCommand("sleep")) SysExec.runRoot("input keyevent 223");
                    if (am != null && startVol > 0) {
                        am.setStreamVolume(AudioManager.STREAM_MUSIC, startVol, 0);
                    }
                    pr.finish();
                }).start();
            }
        };
        h.post(fade);
    }
}
