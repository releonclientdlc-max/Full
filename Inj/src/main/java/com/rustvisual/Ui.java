package com.rustvisual;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

public final class Ui {
    public static int ACC = 0xFF8A1F;
    public static int ACC2 = 0xFFC857;
    private static final int[][] THEMES = {
        {0xFF8A1F, 0xFFC857}, {0x8C9CFF, 0xFF8CE0}, {0x4DA3FF, 0x7CF0FF}, {0x39FF8F, 0x1FD6C8}, {0xFF5C9A, 0xFFB0D0},
        {0x30E0FF, 0x7C8CFF}, {0xFF4D4D, 0xFF9A6B}, {0xFFD166, 0xFF9F43}, {0x7CFFC4, 0x39B5FF}, {0xE6E6F0, 0x9AA0B8}
    };
    public static final int THEME_COUNT = 11; // 10 presets + rainbow
    private Ui() {}

    public static void applyTheme() {
        if (Settings.theme >= THEMES.length) {
            float hue = (time() * Settings.rainbowSpeed / 100f * 0.2f) % 1f;
            ACC = java.awt.Color.HSBtoRGB(hue, 0.55f, 1f) & 0xFFFFFF;
            ACC2 = java.awt.Color.HSBtoRGB((hue + 0.15f) % 1f, 0.45f, 1f) & 0xFFFFFF;
            return;
        }
        int[] t = THEMES[Math.max(0, Settings.theme)];
        ACC = t[0];
        ACC2 = t[1];
    }

    public static int a(int rgb, float alpha) {
        int al = (int) (Math.max(0f, Math.min(1f, alpha)) * 255f);
        return (al << 24) | (rgb & 0xFFFFFF);
    }

    public static float easeOut(float t) { float u = 1f - t; return 1f - u * u * u; }

    /** overshooting ease for panel opening */
    public static float back(float t) {
        float c1 = 1.1f, c3 = c1 + 1f, u = t - 1f;
        return 1f + c3 * u * u * u + c1 * u * u;
    }

    public static int mix(int c1, int c2, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int r = (int) (((c1 >> 16) & 255) * (1 - t) + ((c2 >> 16) & 255) * t);
        int g = (int) (((c1 >> 8) & 255) * (1 - t) + ((c2 >> 8) & 255) * t);
        int b = (int) ((c1 & 255) * (1 - t) + (c2 & 255) * t);
        return (r << 16) | (g << 8) | b;
    }

    public static float time() { return (System.currentTimeMillis() % 1_000_000L) / 1000f; }

    private static int scale() {
        if (Settings.quality == 0) return 1;
        return Math.max(1, (int) Minecraft.getInstance().getWindow().getGuiScale());
    }

    public static float ease(float t, int style) {
        if (style == 1) { float u = 1f - t; return 1f - u * u * u * u; }
        if (style == 2) { float c1 = 1.9f, c3 = c1 + 1f, u = t - 1f; return 1f + c3 * u * u * u + c1 * u * u; }
        return easeOut(t);
    }

    /**
     * Rounded rectangle drawn at PHYSICAL pixel resolution (the GUI matrix is scaled back by 1/guiScale),
     * with anti-aliased corner pixels: no chunky GUI-scale steps.
     */
    public static void rrect(GuiGraphics g, int x, int y, int w, int h, int r, int argb) {
        if (w <= 0 || h <= 0) return;
        int s = scale();
        if (s <= 1) { rrectPx(g, x, y, w, h, r, argb); return; }
        var pose = g.pose();
        pose.pushMatrix();
        pose.scale(1f / s, 1f / s);
        rrectPx(g, x * s, y * s, w * s, h * s, r * s, argb);
        pose.popMatrix();
    }

    private static final java.util.HashMap<Integer, int[][]> RR = new java.util.HashMap<>();

    /** per-radius corner table: runs of rows with equal inset {startRow, rows, full, covQ(0..4)} */
    private static int[][] runs(int r) {
        int[][] t = RR.get(r);
        if (t != null) return t;
        java.util.ArrayList<int[]> out = new java.util.ArrayList<>();
        int[] cur = null;
        for (int i = 0; i < r; i++) {
            double dy = r - i - 0.5;
            double ex = r - Math.sqrt(Math.max(0, r * (double) r - dy * dy));
            int full = (int) Math.ceil(ex);
            double cov = full - ex;
            int cq = (full > 0 && cov > 0.06) ? Math.max(1, (int) Math.round(cov * 4)) : 0;
            if (cur != null && cur[2] == full && cur[3] == cq) cur[1]++;
            else { cur = new int[] {i, 1, full, cq}; out.add(cur); }
        }
        t = out.toArray(new int[0][]);
        if (RR.size() > 256) RR.clear();
        RR.put(r, t);
        return t;
    }

    private static void rrectPx(GuiGraphics g, int x, int y, int w, int h, int r, int argb) {
        r = Math.min(r, Math.min(w, h) / 2);
        if (r <= 0) { g.fill(x, y, x + w, y + h, argb); return; }
        int al = (argb >>> 24) & 255, rgb = argb & 0xFFFFFF;
        g.fill(x, y + r, x + w, y + h - r, argb);
        for (int[] run : runs(r)) {
            int i = run[0], n = run[1], full = run[2], cq = run[3];
            int yt = y + i, yb = y + h - i - n;
            if (x + full < x + w - full) {
                g.fill(x + full, yt, x + w - full, yt + n, argb);
                g.fill(x + full, yb, x + w - full, yb + n, argb);
            }
            if (cq > 0) {
                int c = ((int) (al * cq / 4f) << 24) | rgb;
                g.fill(x + full - 1, yt, x + full, yt + n, c); g.fill(x + w - full, yt, x + w - full + 1, yt + n, c);
                g.fill(x + full - 1, yb, x + full, yb + n, c); g.fill(x + w - full, yb, x + w - full + 1, yb + n, c);
            }
        }
    }

    /** soft radial glow made of concentric circles */
    public static void glow(GuiGraphics g, float cx, float cy, float radius, int rgb, float alpha) {
        int rings = Settings.quality == 0 ? 2 : (Settings.quality == 1 ? 3 : 5);
        for (int k = 0; k < rings; k++) {
            int rr = (int) (radius * (1f - k / (float) rings));
            if (rr < 2) break;
            rrect(g, (int) (cx - rr), (int) (cy - rr), rr * 2, rr * 2, rr, a(rgb, alpha * 0.20f));
        }
    }

    public static void glass(GuiGraphics g, int x, int y, int w, int h, int r, float a) {
        r = Math.max(2, Math.round(r * Settings.cornerRadius / 8f));
        rrect(g, x - 1, y - 1, w + 2, h + 2, r + 1, a(ACC, 0.20f * a * Settings.glowStrength / 100f));
        rrect(g, x, y, w, h, r, a(0x0B0B12, 0.55f * a * Settings.panelAlpha / 74f));
        if (w > 2 * r) g.fill(x + r, y + 1, x + w - r, y + 2, a(0xFFFFFF, 0.10f * a));
    }

    public static void dot(GuiGraphics g, float x, float y, int size, int rgb, float alpha) {
        int h = size / 2;
        g.fill((int) x - h, (int) y - h, (int) x - h + size, (int) y - h + size, a(rgb, alpha));
    }

    public static void line(GuiGraphics g, float x0, float y0, float x1, float y1, int rgb, float alpha) {
        int s = scale();
        float dx = x1 - x0, dy = y1 - y0;
        float len = (float) Math.sqrt(dx * dx + dy * dy);
        if (len < 0.01f) return;
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(x0, y0);
        pose.rotate((float) Math.atan2(dy, dx));
        pose.scale(1f / s, 1f / s);
        g.fill(0, 0, Math.max(1, Math.round(len * s)), 1, a(rgb, alpha));
        pose.popMatrix();
    }
}
