package com.rustvisual;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

public final class Setting {
    public enum Type { TOGGLE, SLIDER, MODE, BUTTON }

    public final String key;
    public final Type type;
    public final DoubleSupplier get;
    public final DoubleConsumer set;
    public final double min, max;
    public final String[] modes;
    public float anim = -1f;
    /** value at creation = compiled-in default (right click on a slider resets to it) */
    public final double def;

    private Setting(String key, Type type, DoubleSupplier get, DoubleConsumer set, double min, double max, String[] modes) {
        this.key = key; this.type = type; this.get = get; this.set = set; this.min = min; this.max = max; this.modes = modes;
        this.def = get.getAsDouble();
    }

    public static Setting toggle(String key, BooleanSupplier g, Consumer<Boolean> s) {
        return new Setting(key, Type.TOGGLE, () -> g.getAsBoolean() ? 1 : 0, v -> s.accept(v > 0.5), 0, 1, null);
    }
    public static Setting slider(String key, DoubleSupplier g, DoubleConsumer s, double min, double max) {
        return new Setting(key, Type.SLIDER, g, s, min, max, null);
    }
    public static Setting mode(String key, String prefix, int n, IntSupplier g, IntConsumer s) {
        String[] ks = new String[n];
        for (int i = 0; i < n; i++) ks[i] = prefix + i;
        return new Setting(key, Type.MODE, g::getAsInt, v -> s.accept((int) Math.round(v)), 0, n - 1, ks);
    }

    public static Setting button(String key, Runnable r) {
        return new Setting(key, Type.BUTTON, () -> 0, v -> r.run(), 0, 1, null);
    }

    public float norm() { return (float) ((get.getAsDouble() - min) / (max - min)); }
}
