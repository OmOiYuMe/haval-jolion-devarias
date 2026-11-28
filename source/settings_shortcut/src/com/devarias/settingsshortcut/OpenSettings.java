package com.devarias.settingsshortcut;
import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
public class OpenSettings extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Intent i = null;
        try { i = getPackageManager().getLaunchIntentForPackage("com.android.settings"); } catch (Exception e) {}
        if (i == null) i = new Intent(Settings.ACTION_SETTINGS);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try { startActivity(i); } catch (Exception e) {}
        finish();
    }
}
