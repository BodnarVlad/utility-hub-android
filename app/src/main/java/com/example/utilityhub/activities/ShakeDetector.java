package com.example.utilityhub.activities;

final class ShakeDetector {
    private static final float GRAVITY = 9.80665f;
    private static final long PAIR_LIMIT_MS = 500;
    private static final long MIN_PULSE_SEPARATION_MS = 75;
    private static final long COOLDOWN_MS = 1000;
    private boolean above;
    private long firstPulse = Long.MIN_VALUE;
    private long lastShake = Long.MIN_VALUE;

    boolean sample(float x, float y, float z, long now, float sensitivity) {
        float g = (float) Math.sqrt(x * x + y * y + z * z) / GRAVITY;
        if (g < sensitivity - 0.25f) above = false;
        if (g < sensitivity || above) return false;
        above = true;
        if (lastShake != Long.MIN_VALUE && now - lastShake < COOLDOWN_MS) return false;
        if (firstPulse == Long.MIN_VALUE || now - firstPulse > PAIR_LIMIT_MS) {
            firstPulse = now;
            return false;
        }
        if (now - firstPulse < MIN_PULSE_SEPARATION_MS) return false;
        firstPulse = Long.MIN_VALUE;
        lastShake = now;
        return true;
    }

    void reset() {
        firstPulse = Long.MIN_VALUE;
        lastShake = Long.MIN_VALUE;
        above = false;
    }
}
