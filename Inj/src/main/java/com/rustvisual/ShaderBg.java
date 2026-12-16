package com.rustvisual;

import net.minecraft.client.gui.GuiGraphics;

import java.util.Random;

/** Procedural "shader" background for the title screen: night gradient, aurora ribbons, stars, mountains, fireflies. */
public final class ShaderBg {
    private static final float[][] STARS = new float[90][3];
    static {
        Random r = new Random(11);
        for (float[] s : STARS) { s[0] = r.nextFloat(); s[1] = r.nextFloat() * 0.6f; s[2] = r.nextFloat() * 6.28f; }
    }
    private ShaderBg() {}

    private static int sh(float p, int w, float f) { return (int) (p * w * 0.06f * f); }

    /** px, py: smoothed mouse offset (-0.5..0.5 * strength); every layer moves by its own factor = real parallax */
    public static void draw(GuiGraphics g, int w, int h, float t, float px, float py) {
        int mode = Settings.skyMode <= 0 ? 1 : Settings.skyMode;
        int[] pal = Sky.PAL[Math.min(mode, 4) - 1];

        g.fillGradient(0, 0, w, h / 2, 0xFF03040B, 0xFF060A16);
        g.fillGradient(0, h / 2, w, h, 0xFF060A16, 0xFF0E1426);
        int stx = sh(px, w, 0.15f), sty = sh(py, h, 0.15f);
        for (float[] s : STARS) {
            float al = 0.3f + 0.6f * (0.5f + 0.5f * (float) Math.sin(t * 1.6f + s[2]));
            int x = (((int) (s[0] * w) + stx) % w + w) % w, y = (int) (s[1] * h) + sty;
            g.fill(x, y, x + 1, y + 1, Ui.a(0xFFFFFF, al));
        }

        // moon
        float mxp = w * 0.78f + sh(px, w, 0.25f), myp = h * 0.20f + sh(py, h, 0.25f);
        Ui.glow(g, mxp, myp, 78f, 0xBFD4FF, 0.30f);
        Ui.rrect(g, (int) mxp - 14, (int) myp - 14, 28, 28, 14, Ui.a(0xEAF2FF, 0.95f));
        Ui.rrect(g, (int) mxp - 6, (int) myp - 5, 7, 7, 3, Ui.a(0xC9D6EE, 0.9f));
        Ui.rrect(g, (int) mxp + 3, (int) myp + 3, 5, 5, 2, Ui.a(0xC9D6EE, 0.9f));

        // shooting star every 9 s
        float ph = (t % 9f) / 9f;
        if (ph < 0.10f) {
            float k = ph / 0.10f;
            float x0 = w * 0.12f + k * w * 0.30f, y0 = h * 0.08f + k * h * 0.18f;
            Ui.line(g, x0 - 38, y0 - 17, x0, y0, 0xFFFFFF, 0.8f * (1f - k * 0.6f));
        }

        // aurora ribbons (mid-depth)
        final int step = Settings.quality == 0 ? 10 : (Settings.quality == 1 ? 8 : 6);
        int aur = sh(px, w, 0.5f);
        for (int layer = 0; layer < 3; layer++) {
            int col = pal[layer];
            for (int x = 0; x < w; x += step) {
                int xs = x - aur;
                double cy = h * (0.30 + 0.06 * layer) + Math.sin(xs * 0.011 + t * 0.35 + layer * 2.1) * h * 0.07
                        + Math.sin(xs * 0.027 - t * 0.55 + layer) * h * 0.03 + sh(py, h, 0.5f);
                double th = h * 0.20 * (0.65 + 0.35 * Math.sin(xs * 0.019 + t * 0.3 + layer * 1.7));
                float inten = 0.5f + 0.5f * (float) Math.sin(xs * 0.013 - t * 0.4 + layer * 3.0);
                int ym = (int) cy;
                g.fillGradient(x, (int) (cy - th), x + step, ym, Ui.a(col, 0f), Ui.a(col, 0.26f * inten));
                g.fillGradient(x, ym, x + step, (int) (cy + th * 0.5), Ui.a(col, 0.15f * inten), Ui.a(col, 0f));
            }
        }

        // mountains: far and near layers
        int m1s = sh(px, w, 0.8f), m2s = sh(px, w, 1.2f), msy = sh(py, h, 0.8f);
        for (int x = 0; x < w; x += 4) {
            int xa = x - m1s, xb = x - m2s;
            double far = h * 0.74 + Math.sin(xa * 0.012) * h * 0.035 + Math.sin(xa * 0.031 + 1) * h * 0.02 + Math.sin(xa * 0.0065 + 2) * h * 0.05 + msy;
            g.fill(x, (int) far, x + 4, h, 0xCC0C1020);
            double near = h * 0.83 + Math.sin(xb * 0.02 + 3) * h * 0.025 + Math.sin(xb * 0.009) * h * 0.03 + msy * 1.4;
            g.fill(x, (int) near, x + 4, h, 0xFF05060C);
        }

        // pine silhouettes (foreground)
        int ps = sh(px, w, 1.8f);
        for (int i = 0; i < 16; i++) {
            int x = (int) ((i + 0.5f) / 16f * w + Math.sin(i * 12.9) * w * 0.03) + ps;
            int th = (int) (h * (0.10f + 0.06f * (0.5f + 0.5f * (float) Math.sin(i * 7.3))));
            int base = h + sh(py, h, 1.8f);
            int seg = Math.max(2, th / 6);
            for (int L = 0; L < 6; L++) {
                int lw = (int) (th * 0.55f * (1f - L / 6f)) + 3;
                int ly = base - th + L * seg;
                g.fill(x - lw, ly, x + lw, ly + seg + 1, 0xFF020308);
            }
            g.fill(x - 2, base - 6, x + 2, base, 0xFF020308);
        }

        // fireflies (nearest layer)
        int fsx = sh(px, w, 2.4f), fsy = sh(py, h, 2.4f);
        for (int i = 0; i < 28; i++) {
            float fx = (float) (((i * 0.0371 + t * 0.012 * (1 + i % 3)) % 1.0) * w) + fsx;
            float fy = (float) (h * (0.55 + 0.35 * (0.5 + 0.5 * Math.sin(t * 0.4 + i * 1.7)))) + fsy;
            float al = 0.4f + 0.6f * (0.5f + 0.5f * (float) Math.sin(t * 1.3 + i));
            g.fill((int) fx - 2, (int) fy - 2, (int) fx + 4, (int) fy + 4, Ui.a(pal[i % 3], al * 0.12f));
            g.fill((int) fx, (int) fy, (int) fx + 2, (int) fy + 2, Ui.a(0xFFFFFF, al * 0.85f));
        }
    }

    /** Depth layers drawn over any background: light rays, drifting fog, parallax dust, vignette. */
    public static void atmosphere(GuiGraphics g, int w, int h, float t, float px, float py) {
        int[] pal = Sky.PAL[Math.max(0, Math.min(3, Settings.skyMode - 1))];
        // light rays (slanted translucent bands)
        for (int k = 0; k < 3; k++) {
            float cx = (float) (w * (0.2 + 0.3 * k) + Math.sin(t * 0.13 + k * 2) * w * 0.06) - px * w * 0.04f;
            float bw = w * 0.10f;
            float al = 0.035f + 0.02f * (float) Math.sin(t * 0.4 + k);
            for (int y = 0; y < h; y += 8) {
                float x = cx + y * 0.22f;
                g.fill((int) x, y, (int) (x + bw), y + 8, Ui.a(pal[k % 3], al * (1f - y / (float) h * 0.6f)));
            }
        }
        // fog bands
        for (int b = 0; b < 3; b++) {
            float yy = h * (0.55f + 0.12f * b) - py * h * 0.02f * (b + 1);
            for (int x = 0; x < w; x += 16) {
                float v = 0.5f + 0.5f * (float) Math.sin(x * 0.012 + t * 0.2 * (b + 1) + b * 3);
                g.fill(x, (int) (yy + Math.sin(x * 0.01 + t * 0.15) * 6), x + 16, (int) (yy + 14 + 8 * v), Ui.a(0xC8D4FF, 0.020f + 0.020f * v));
            }
        }
        // dust at three depths (parallax)
        for (int i = 0; i < 60; i++) {
            float depth = 0.4f + (i % 3) * 0.6f;
            float fx = (float) (((i * 0.0713 + t * 0.008 * depth) % 1.0) * w) - px * w * 0.05f * depth;
            float fy = (float) (((i * 0.1317 - t * 0.010 * depth) % 1.0 + 1.0) % 1.0 * h) - py * h * 0.05f * depth;
            float al = 0.25f + 0.5f * (0.5f + 0.5f * (float) Math.sin(t * 1.5 + i));
            int sz = depth > 1.2f ? 3 : 2;
            g.fill((int) fx, (int) fy, (int) fx + sz, (int) fy + sz, Ui.a(0xFFFFFF, al * 0.55f));
        }
        Overlays.vignette(g, w, h, 0.16f);
    }
}
