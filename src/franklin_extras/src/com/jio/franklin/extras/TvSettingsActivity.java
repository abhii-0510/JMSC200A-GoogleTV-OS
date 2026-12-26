package com.jio.franklin.extras;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Toast;

public class TvSettingsActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try {
            Intent tv = new Intent().setClassName("com.android.tv.settings", "com.android.tv.settings.MainSettings");
            if (tv.resolveActivity(getPackageManager()) != null) {
                startActivity(tv);
                finish();
                return;
            }
        } catch (Throwable ignored) {}
        try {
            startActivity(new Intent(Settings.ACTION_SETTINGS));
        } catch (Throwable t) {
            Toast.makeText(this, "TV Settings unavailable", Toast.LENGTH_SHORT).show();
        }
        finish();
    }
}
