package com.rustvisual;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

import java.util.Random;

/** Animated aurora-style sky drawn above the horizon (under the HUD). */
public final class Sky {
    public static final int[][] PAL = {
        {0x39FF8F, 0x1FD6C8, 0x9B5CFF},
        {0xFFB347, 0xFF5E8A, 0x8A5CFF},
        {0x4D7CFF, 0xB05CFF, 0x30E0FF},
        {0x30F0FF, 0xFF4FD8, 0x7A5CFF}
    };
    private static final float[][] STARS = new float[70][3];
    static {
        Random r = new Random(7);
        for (float[] s : STARS) { s[0] = r.nextFloat() * 360f; s[1] = 4f + r.nextFloat() * 80f; s[2] = r.nextFloat() * 6.28f; }
    }
    private Sky() {}

    public static void render(GuiGraphics g) {
        int mode = Settings.skyMode;
        Minecraft mc = Minecraft.getInstance();
        if (mode <= 0 || mc.player == null || mc.level == null) return;

        int w = mc.getWindow().getGuiScaledWidth();
        int h = mc.getWindow().getGuiScaledHeight();
        float yaw = mc.player.getYRot(), pitch = mc.player.getXRot();
        double focal = Proj.focal(mc, h);
        double horizon = h / 2.0 - Math.tan(Math.toRadians(pitch)) * focal;
        if (horizon <= 0) return;
        int hz = (int) Math.min(horizon, h);

        float t = Ui.time() * Settings.skySpeed / 100f;
        float inten = Settings.skyIntensity / 100f;
        int[] pal = PAL[Math.min(mode, 4) - 1];

        if (Settings.skyStars) for (float[] s : STARS) {
            float dAz = Mth.wrapDegrees(s[0] - yaw);
            if (Math.abs(dAz) > 80f) continue;
            int x = (int) (w / 2.0 + Math.tan(Math.toRadians(dAz)) * focal);
            int y = (int) (h / 2.0 - Math.tan(Math.toRadians(s[1] + pitch)) * focal);
            if (x < 0 || x >= w || y < 0 || y >= hz) continue;
            float al = (0.25f + 0.55f * (0.5f + 0.5f * (float) Math.sin(t * 2f + s[2]))) * inten;
            g.fill(x, y, x + 1, y + 1, Ui.a(0xFFFFFF, al));
        }

        final int step = Settings.quality == 0 ? 8 : (Settings.quality == 1 ? 6 : 4);
        for (int x = 0; x < w; x += step) {
            double az = yaw + Math.toDegrees(Math.atan((x + step / 2.0 - w / 2.0) / focal));
            float v = (0.5f + 0.5f * (float) Math.sin(az * 0.11 + t * 0.5))
                    * (0.65f + 0.35f * (float) Math.sin(az * 0.37 - t * 0.8));
            float wave = (float) Math.sin(az * 0.07 + t * 0.3) * 14f * Settings.skyWave / 100f;
            int bottom = (int) (hz - 30 + wave);
            int top = bottom - (int) (110 * Settings.skyHeight / 100f * (0.6 + 0.4 * v));
            if (bottom <= 0 || top >= bottom) continue;
            int mid = (top + bottom) / 2;
            int yb = Math.min(bottom, hz), ym = Math.min(mid, hz), yt = Math.max(top, 0);
            float aB = v * 0.34f * inten, aM = v * 0.129f * inten;
            // upper half: transparent top -> mid, lower half: mid -> bottom
            if (ym > yt) g.fillGradient(x, yt, x + step, ym, Ui.a(pal[2], 0f), Ui.a(pal[1], aM));
            if (yb > ym) g.fillGradient(x, ym, x + step, yb, Ui.a(pal[1], aM), Ui.a(pal[0], aB));
        }
    }

    /** stars above the horizon (also used by the Time overlay) */
    public static void stars(GuiGraphics g, float inten) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        int w = mc.getWindow().getGuiScaledWidth(), h = mc.getWindow().getGuiScaledHeight();
        float yaw = mc.player.getYRot(), pitch = mc.player.getXRot();
        double focal = Proj.focal(mc, h);
        double horizon = h / 2.0 - Math.tan(Math.toRadians(pitch)) * focal;
        int hz = (int) Math.min(horizon, h);
        float t = Ui.time();
        for (float[] s : STARS) {
            float dAz = Mth.wrapDegrees(s[0] - yaw);
            if (Math.abs(dAz) > 80f) continue;
            int x = (int) (w / 2.0 + Math.tan(Math.toRadians(dAz)) * focal);
            int y = (int) (h / 2.0 - Math.tan(Math.toRadians(s[1] + pitch)) * focal);
            if (x < 0 || x >= w || y < 0 || y >= hz) continue;
            g.fill(x, y, x + 1, y + 1, Ui.a(0xFFFFFF, (0.25f + 0.55f * (0.5f + 0.5f * (float) Math.sin(t * 2f + s[2]))) * inten));
        }
    }

    /** number of times the sky mixin has run (shown in the menu footer) */
    public static int mixinHits = 0;

    /** Animated sky dome colour, called from SkyRendererMixin. */
    public static int tintSky(int original) {
        mixinHits++;
        int mode = Settings.skyMode;
        if (mode <= 0) return original;
        int[] pal = PAL[Math.min(mode, 4) - 1];
        float t = Ui.time() * Settings.skySpeed / 100f;
        float w = 0.5f + 0.5f * (float) Math.sin(t * 0.35f);
        float w2 = 0.5f + 0.5f * (float) Math.sin(t * 0.21f + 2f);
        int c = Ui.mix(Ui.mix(pal[0], pal[1], w), pal[2], w2 * 0.6f);
        c = Ui.mix(0x050814, c, 0.55f);
        int out = Ui.mix(original & 0xFFFFFF, c, Math.min(1f, Settings.skyIntensity / 100f * 0.9f));
        return 0xFF000000 | out;
    }

    /** Animated horizon glow colour; keeps the original alpha. */
    public static int tintGlow(int original) {
        mixinHits++;
        int mode = Settings.skyMode;
        if (mode <= 0) return original;
        int[] pal = PAL[Math.min(mode, 4) - 1];
        float w = 0.5f + 0.5f * (float) Math.sin(Ui.time() * Settings.skySpeed / 100f * 0.5f);
        int c = Ui.mix(pal[0], pal[2], w);
        int out = Ui.mix(original & 0xFFFFFF, c, Math.min(1f, Settings.skyIntensity / 100f * 0.9f));
        return (original & 0xFF000000) | out;
    }
}
