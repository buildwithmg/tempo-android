package app.tempo.tracker;

import android.app.Activity;
import android.content.Intent;
import android.os.Build;
import android.provider.Settings;
import org.json.*;
import android.os.Bundle;
import android.os.SystemClock;
import android.hardware.*;
import android.view.*;
import android.webkit.*;

public class MainActivity extends Activity implements SensorEventListener {
    private WebView web;
    private SensorManager sensors;
    private Sensor motion;
    private boolean armed, visible;
    private long armedAt;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        sensors = (SensorManager)getSystemService(SENSOR_SERVICE);
        motion = sensors.getDefaultSensor(Sensor.TYPE_GYROSCOPE);
        web = new WebView(this);
        web.setBackgroundColor(0xff161817);
        getWindow().setStatusBarColor(0xff161817);
        getWindow().setNavigationBarColor(0xff161817);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.getSettings().setAllowContentAccess(false);
        web.setWebChromeClient(new WebChromeClient());
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) { return true; }
        });
        web.addJavascriptInterface(new Controls(), "Device");
        setContentView(web);
        web.loadUrl("file:///android_asset/index.html");
    }
    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        web.evaluateJavascript("window.openReminder && window.openReminder()",null);
    }
    private final android.content.SharedPreferences.OnSharedPreferenceChangeListener waterChanged =
        (prefs,key) -> {
            if (key != null && key.startsWith(WaterActions.LOG))
                web.post(() -> web.evaluateJavascript("window.syncWater && window.syncWater()",null));
        };
    @Override protected void onStart() {
        super.onStart();
        WaterActions.store(this).registerOnSharedPreferenceChangeListener(waterChanged);
    }
    @Override protected void onStop() {
        WaterActions.store(this).unregisterOnSharedPreferenceChangeListener(waterChanged);
        super.onStop();
    }
    public final class Controls {
        @JavascriptInterface public String waterLogs() {
            try { return WaterActions.logs(MainActivity.this); } catch (JSONException e) { return "[]"; }
        }
        @JavascriptInterface public String reminderTarget() {
            Intent intent = getIntent();
            if (!"app.tempo.OPEN".equals(intent.getAction()) || intent.getData()==null) return "";
            String target = intent.getData().getSchemeSpecificPart();
            intent.setAction(null);
            return target;
        }
        @JavascriptInterface public String reminders() {
            JSONArray all = new JSONArray();
            for (Object raw : Reminders.store(MainActivity.this).getAll().values()) {
                try { all.put(new JSONObject((String)raw)); } catch(JSONException ignored) {}
            }
            return all.toString();
        }
        @JavascriptInterface public boolean reminderAccess() { return Reminders.enabled(MainActivity.this); }
        @JavascriptInterface public void allowReminders() {
            runOnUiThread(() -> {
                if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED &&
                    (!getPreferences(0).getBoolean("askedNotifications",false) || shouldShowRequestPermissionRationale(android.Manifest.permission.POST_NOTIFICATIONS))) {
                    getPreferences(0).edit().putBoolean("askedNotifications",true).apply();
                    requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},1);
                } else {
                    startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.parse("package:"+getPackageName())));
                }
            });
        }
        @JavascriptInterface public boolean saveReminder(String raw) {
            try {
                JSONObject r=new JSONObject(raw);
                String id=r.getString("id");
                Reminders.schedule(MainActivity.this,id,r);
                boolean saved=Reminders.store(MainActivity.this).edit().putString(id,raw).commit();
                if (saved) {
                    WaterActions.cancel(MainActivity.this,id);
                    getSystemService(android.app.NotificationManager.class).cancel(id,1);
                }
                return saved;
            } catch(JSONException e) { return false; }
        }
        @JavascriptInterface public void removeReminder(String id) { Reminders.remove(MainActivity.this,id); }

        @JavascriptInterface public boolean hasGyro() { return motion != null; }
        @JavascriptInterface public void display(boolean full, boolean detect) {
            runOnUiThread(() -> {
                web.setKeepScreenOn(full);
                getWindow().getDecorView().setSystemUiVisibility(full ? 5894 : 0);
                if (detect == armed) return;
                armed = detect;
                refreshSensor();
            });
        }
    }
    private void refreshSensor() {
        sensors.unregisterListener(this);
        if (armed && visible && motion != null) {
            armedAt = SystemClock.elapsedRealtime();
            sensors.registerListener(this, motion, SensorManager.SENSOR_DELAY_GAME);
        }
    }
    @Override public void onSensorChanged(SensorEvent event) {
        if (!armed || SystemClock.elapsedRealtime()-armedAt < 1800) return;
        float x=event.values[0], y=event.values[1], z=event.values[2];
        if (x*x+y*y+z*z > 2.25f) {
            armed=false;
            sensors.unregisterListener(this);
            web.evaluateJavascript("window.onPickup && window.onPickup()",null);
        }
    }
    @Override public void onAccuracyChanged(Sensor s,int accuracy) {}
    @Override public void onRequestPermissionsResult(int requestCode,String[] permissions,int[] results) {
        super.onRequestPermissionsResult(requestCode,permissions,results);
        if (requestCode==1) web.evaluateJavascript("window.refreshReminders && window.refreshReminders()",null);
    }
    @Override protected void onResume(){super.onResume();if(web!=null) web.evaluateJavascript("window.syncWater && window.syncWater();window.refreshReminders && window.refreshReminders()",null);visible=true;refreshSensor();}
    @Override protected void onPause(){visible=false;refreshSensor();super.onPause();}
    @Override public void onBackPressed(){web.evaluateJavascript("window.goBack && window.goBack()",v->{if ("false".equals(v)) super.onBackPressed();});}
}
