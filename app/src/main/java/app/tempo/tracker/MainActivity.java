package app.tempo.tracker;

import android.app.Activity;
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
    public final class Controls {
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
    @Override protected void onResume(){super.onResume();visible=true;refreshSensor();}
    @Override protected void onPause(){visible=false;refreshSensor();super.onPause();}
    @Override public void onBackPressed(){web.evaluateJavascript("window.goBack && window.goBack()",v->{if ("false".equals(v)) super.onBackPressed();});}
}
