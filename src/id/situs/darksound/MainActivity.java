package id.situs.darksound;

import android.app.Activity;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.media.AudioManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import java.util.Locale;

/** Shows the page that is packed in the app (folder assets) and tells it which way you turn. */
public class MainActivity extends Activity implements SensorEventListener {
    private WebView web;
    private SensorManager sensors;
    private boolean wanted; // a test is running
    private final float[] up = new float[3]; // points away from the ground, seen from the phone
    private boolean upKnown;
    private double heading; // degrees, growing to the right
    private long last, told; // nanoseconds

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        sensors = getSystemService(SensorManager.class);
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        web = new WebView(this);
        web.setBackgroundColor(getColor(R.color.body));
        web.setOverScrollMode(View.OVER_SCROLL_NEVER);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true); // the last scores
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setTextZoom(100);
        web.addJavascriptInterface(new Shell(), "DarkSoundShell");
        setContentView(web);
        hideSystemBars();
        web.loadUrl("file:///android_asset/index.html");
    }

    @Override
    protected void onResume() {
        super.onResume();
        web.onResume();
        listen();
    }

    @Override
    protected void onPause() {
        sensors.unregisterListener(this);
        web.onPause(); // the page sees that it is hidden and stops the test
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        web.destroy();
        super.onDestroy();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) hideSystemBars();
    }

    @SuppressWarnings("deprecation")
    private void hideSystemBars() {
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController c = getWindow().getInsetsController();
            if (c == null) return;
            c.hide(WindowInsets.Type.systemBars());
            c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        } else {
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_FULLSCREEN);
        }
    }

    private void listen() {
        sensors.unregisterListener(this);
        last = 0;
        upKnown = false;
        if (!wanted) return;
        Sensor gravity = sensors.getDefaultSensor(Sensor.TYPE_GRAVITY);
        if (gravity == null) gravity = sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        Sensor gyro = sensors.getDefaultSensor(Sensor.TYPE_GYROSCOPE);
        if (gravity == null || gyro == null) return; // the page notices that nothing comes
        sensors.registerListener(this, gravity, SensorManager.SENSOR_DELAY_GAME);
        sensors.registerListener(this, gyro, SensorManager.SENSOR_DELAY_GAME);
    }

    /** The part of the phone's turning that goes around the vertical line, added up. It works however you hold the phone, and needs no compass. */
    @Override
    public void onSensorChanged(SensorEvent e) {
        float[] v = e.values;
        if (e.sensor.getType() != Sensor.TYPE_GYROSCOPE) {
            float keep = upKnown && e.sensor.getType() == Sensor.TYPE_ACCELEROMETER ? 0.9f : 0;
            for (int i = 0; i < 3; i++) up[i] = up[i] * keep + v[i] * (1 - keep);
            upKnown = true;
            return;
        }
        double g = Math.sqrt(up[0] * up[0] + up[1] * up[1] + up[2] * up[2]);
        if (last != 0 && g > 1) {
            double left = (v[0] * up[0] + v[1] * up[1] + v[2] * up[2]) / g; // radians a second; the sensor counts to the left
            heading -= Math.toDegrees(left) * Math.min(0.2, (e.timestamp - last) / 1e9);
        }
        last = e.timestamp;
        if (e.timestamp - told < 15_000_000L) return;
        told = e.timestamp;
        web.evaluateJavascript(String.format(Locale.ROOT, "window.darkSoundTurn&&darkSoundTurn(%.2f)", heading), null);
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {}

    private final class Shell {
        /** A test starts or ends: keep the screen on and listen to the sensors only then. */
        @JavascriptInterface
        public void awake(boolean on) {
            runOnUiThread(() -> {
                wanted = on;
                if (on) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                listen();
            });
        }
    }
}
