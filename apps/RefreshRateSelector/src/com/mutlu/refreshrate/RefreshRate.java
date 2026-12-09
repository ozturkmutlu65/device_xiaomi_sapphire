package com.mutlu.refreshrate;

import android.content.ContentResolver;
import android.content.Context;
import android.provider.Settings;

/** Reads and writes the system refresh rate preference (60 / 90 / 120 Hz). */
final class RefreshRate {
    static final int[] RATES = {60, 90, 120};

    private static final String MIN_KEY = "min_refresh_rate";
    private static final String PEAK_KEY = "peak_refresh_rate";
    private static final float DEFAULT_PEAK = 120f;

    private RefreshRate() {}

    /** Returns the currently selected rate, snapped to one of RATES. */
    static int get(Context context) {
        ContentResolver cr = context.getContentResolver();
        // set() writes both keys; peak is the effective upper bound.
        float value = Settings.System.getFloat(cr, PEAK_KEY, DEFAULT_PEAK);
        return snap(value);
    }

    /** Pins both the minimum and peak refresh rate to the given value. */
    static boolean set(Context context, int hz) {
        ContentResolver cr = context.getContentResolver();
        try {
            boolean ok = Settings.System.putFloat(cr, PEAK_KEY, hz);
            ok &= Settings.System.putFloat(cr, MIN_KEY, hz);
            return ok;
        } catch (SecurityException e) {
            return false;
        }
    }

    static int next(int current) {
        for (int i = 0; i < RATES.length; i++) {
            if (RATES[i] == current) {
                return RATES[(i + 1) % RATES.length];
            }
        }
        return RATES[0];
    }

    private static int snap(float value) {
        int best = RATES[0];
        float bestDiff = Float.MAX_VALUE;
        for (int r : RATES) {
            float diff = Math.abs(r - value);
            if (diff < bestDiff) {
                bestDiff = diff;
                best = r;
            }
        }
        return best;
    }
}
