package com.jio.franklin.extras;

import android.app.Activity;
import android.os.Bundle;
import android.os.IBinder;

public class StartDreamActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        new Thread(() -> {
            try {
                Class<?> sm = Class.forName("android.os.ServiceManager");
                IBinder b = (IBinder) sm.getMethod("getService", String.class).invoke(null, "dreams");
                Class<?> stub = Class.forName("android.service.dreams.IDreamManager$Stub");
                Object dm = stub.getMethod("asInterface", IBinder.class).invoke(null, b);
                dm.getClass().getMethod("dream").invoke(dm);
            } catch (Throwable t) {
                SysExec.sendIpcCommand("dream");
            }
            runOnUiThread(this::finish);
        }).start();
    }
}
