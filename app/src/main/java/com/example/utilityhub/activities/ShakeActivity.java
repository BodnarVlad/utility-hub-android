package com.example.utilityhub.activities;

import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.os.SystemClock;
import android.widget.ArrayAdapter;
import com.example.utilityhub.ThemedActivity;
import com.example.utilityhub.databinding.ActivityShakeBinding;
import java.util.Locale;

public final class ShakeActivity extends ThemedActivity implements SensorEventListener {
    private static final float[] THRESHOLDS = {2.8f, 2.35f, 1.95f};
    private final ShakeDetector detector = new ShakeDetector();
    private ActivityShakeBinding binding;
    private SensorManager sensors;
    private Sensor accelerometer;
    private CountDownTimer timer;
    private int currentDuration;
    private long deadline;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        binding = ActivityShakeBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        sensors = (SensorManager) getSystemService(SENSOR_SERVICE);
        accelerometer = sensors == null ? null : sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        binding.back.setOnClickListener(view -> finish());
        var options = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item,
            new String[]{"Низька чутливість", "Середня чутливість", "Висока чутливість"});
        options.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        binding.sensitivity.setAdapter(options);
        binding.sensitivity.setSelection(1);
        binding.duration.setValue(20);
        binding.duration.addOnChangeListener((view, value, user) -> durationLabel());
        binding.listen.setEnabled(accelerometer != null);
        binding.listen.setOnCheckedChangeListener((view, active) -> {
            detector.reset();
            if (active) startSensor();
            else if (sensors != null) sensors.unregisterListener(this);
        });
        binding.manual.setOnClickListener(view -> toggleTimer());
        durationLabel();
        resetScreen(accelerometer == null ? "Акселерометр недоступний. Таймер працює вручну." : "Готово до запуску");
        if (state != null) {
            currentDuration = state.getInt("duration");
            deadline = state.getLong("deadline");
            if (deadline > 0) schedule();
        }
    }

    @Override protected void onResume() {
        super.onResume();
        if (binding.listen.isChecked()) startSensor();
        if (deadline > 0 && timer == null) schedule();
    }

    @Override protected void onPause() {
        if (sensors != null) sensors.unregisterListener(this);
        if (timer != null) timer.cancel();
        timer = null;
        detector.reset();
        super.onPause();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        state.putInt("duration", currentDuration);
        state.putLong("deadline", deadline);
        super.onSaveInstanceState(state);
    }

    private void startSensor() {
        if (accelerometer == null || !sensors.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_GAME)) {
            binding.listen.setChecked(false);
            if (deadline == 0) binding.state.setText("Не вдалося ввімкнути датчик. Скористайтеся кнопкою таймера.");
        }
    }

    private void durationLabel() {
        binding.durationLabel.setText(String.format(Locale.getDefault(), "Тривалість: %d с", (int) binding.duration.getValue()));
    }

    @Override public void onSensorChanged(SensorEvent event) {
        int sensitivity = Math.max(0, binding.sensitivity.getSelectedItemPosition());
        if (detector.sample(event.values[0], event.values[1], event.values[2],
                            event.timestamp / 1_000_000, THRESHOLDS[sensitivity])) toggleTimer();
    }

    @Override public void onAccuracyChanged(Sensor sensor, int accuracy) {}

    private void toggleTimer() {
        if (deadline > 0) {
            if (timer != null) timer.cancel();
            resetScreen("Таймер скасовано");
            return;
        }
        currentDuration = (int) binding.duration.getValue() * 1000;
        deadline = SystemClock.elapsedRealtime() + currentDuration;
        schedule();
    }

    private void schedule() {
        long remaining = deadline - SystemClock.elapsedRealtime();
        if (remaining <= 0) { resetScreen("Час вийшов"); return; }
        binding.state.setText("Таймер працює");
        binding.manual.setText("Скасувати таймер");
        update(remaining);
        timer = new CountDownTimer(remaining, 200) {
            @Override public void onTick(long millis) { update(millis); }
            @Override public void onFinish() { resetScreen("Час вийшов"); }
        }.start();
    }

    private void update(long remaining) {
        binding.time.setText(String.format(Locale.getDefault(), "%02d с", (remaining + 999) / 1000));
        binding.progress.setProgress((int) (100 - 100 * remaining / currentDuration));
    }

    private void resetScreen(String state) {
        deadline = 0;
        timer = null;
        binding.state.setText(state);
        binding.time.setText("00 с");
        binding.progress.setProgress(0);
        binding.manual.setText("Запустити таймер");
    }
}
