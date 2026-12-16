package com.rustvisual;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/** Fog (horizon haze) and Ambience (colour grading + vignette), both drawn as translucent overlays. */
public final class Overlays {
    private static final int[] FOGC = {0xDDE6FF, 0x7FA8FF, 0xA77CFF, 0xFF7FD0, 0x7CFFC4};
    private Overlays() {}

    public static void fog(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (!Settings.fog || mc.player == null) return;
        int w = mc.getWindow().getGuiScaledWidth(), h = mc.getWindow().getGuiScaledHeight();
        double focal = Proj.focal(mc, h);
        double horizon = h / 2.0 - Math.tan(Math.toRadians(mc.player.getXRot())) * focal;
        float d = Settings.fogDensity / 100f;
        int col = FOGC[Math.max(0, Math.min(4, Settings.fogColor))];
        float t = Ui.time();
        g.fill(0, 0, w, h, Ui.a(col, d * 0.07f));
        final int step = 12;
        float prev = fogAlpha(0, h, horizon, d, t);
        for (int y = 0; y < h; y += step) {
            float next = fogAlpha(y + step, h, horizon, d, t);
            if (prev > 0.006f || next > 0.006f) g.fillGradient(0, y, w, Math.min(h, y + step), Ui.a(col, prev), Ui.a(col, next));
            prev = next;
        }
    }

    private static float fogAlpha(int y, int h, double horizon, float d, float t) {
        double dist = Math.abs(y - horizon) / (h * Settings.fogHeight / 100f);
        return (float) (d * 0.50 * Math.exp(-dist * dist * 2.0)) * (0.88f + 0.12f * (float) Math.sin(y * 0.03 + t * 0.6));
    }

    public static void ambience(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        int mode = Settings.ambience;
        if (mode <= 0 || mc.player == null) return;
        int w = mc.getWindow().getGuiScaledWidth(), h = mc.getWindow().getGuiScaledHeight();
        float s = Settings.ambStrength / 100f;
        float a = 0.04f + 0.16f * s;
        switch (mode) {
            case 1 -> g.fill(0, 0, w, h, Ui.a(0xFFAA55, a));
            case 2 -> g.fill(0, 0, w, h, Ui.a(0x5588FF, a));
            case 3, 4 -> {
                int top = mode == 3 ? 0xFF3CC8 : 0xFF7A45, bot = mode == 3 ? 0x30E0FF : 0x3A2A80;
                g.fillGradient(0, 0, w, h, Ui.a(top, a * 1.1f), Ui.a(bot, a * 1.1f));
            }
            case 5 -> g.fill(0, 0, w, h, Ui.a(java.awt.Color.HSBtoRGB(Settings.ambHue / 360f, 0.7f, 1f) & 0xFFFFFF, a));
            default -> { }
        }
        if (Settings.ambVignette) vignette(g, w, h, 0.05f + 0.10f * s);
    }

    public static void vignette(GuiGraphics g, int w, int h, float v) {
        for (int i = 0; i < 8; i++) {
            float f = 1f - i / 8f;
            int c = Ui.a(0x000000, v * f * f);
            g.fill(0, i * 6, w, i * 6 + 6, c);
            g.fill(0, h - i * 6 - 6, w, h - i * 6, c);
            g.fill(i * 6, 0, i * 6 + 6, h, c);
            g.fill(w - i * 6 - 6, 0, w - i * 6, h, c);
        }
    }

    public static void vignette(GuiGraphics g, int w, int h, int rgb, float v) {
        for (int i = 0; i < 8; i++) {
            float f = 1f - i / 8f;
            int c = Ui.a(rgb, v * f * f);
            g.fill(0, i * 6, w, i * 6 + 6, c);
            g.fill(0, h - i * 6 - 6, w, h - i * 6, c);
            g.fill(i * 6, 0, i * 6 + 6, h, c);
            g.fill(w - i * 6 - 6, 0, w - i * 6, h, c);
        }
    }

    /** "Time of day" look (visual overlay; the real world time is not changed). */
    public static void time(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        int mode = Settings.timeMode;
        if (mode <= 0 || mc.player == null) return;
        int w = mc.getWindow().getGuiScaledWidth(), h = mc.getWindow().getGuiScaledHeight();
        float s = Settings.timeStrength / 100f;
        switch (mode) {
            case 1 -> g.fill(0, 0, w, h, Ui.a(0xFFF2C8, 0.05f * s));
            case 2, 3 -> {
                int top = mode == 2 ? 0x4A3A6E : 0x2B1B4D, bot = mode == 2 ? 0xFFA86B : 0xFF6A3D;
                g.fillGradient(0, 0, w, h, Ui.a(top, 0.30f * s), Ui.a(bot, 0.30f * s));
            }
            default -> {
                g.fill(0, 0, w, h, Ui.a(mode == 4 ? 0x060C2A : 0x02040F, (mode == 4 ? 0.40f : 0.58f) * s));
                Sky.stars(g, s);
            }
        }
    }
}
