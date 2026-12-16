package com.rustvisual;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

/** Smooth TrueType text (assets/rustvisual/font/*.json) instead of the pixel font. */
public final class Fonts {
    private static final Style[] SM = new Style[5], BG = new Style[5];

    private static Style st(boolean big) {
        int i = Math.max(0, Math.min(4, Settings.font));
        Style[] arr = big ? BG : SM;
        if (arr[i] == null)
            arr[i] = Style.EMPTY.withFont(new FontDescription.Resource(
                    Identifier.fromNamespaceAndPath("rustvisual", (big ? "big" : "smooth") + (i == 0 ? "" : String.valueOf(i)))));
        return arr[i];
    }
    private Fonts() {}

    private static final java.util.HashMap<String, Component> CC = new java.util.HashMap<>(), CB = new java.util.HashMap<>();
    private static final java.util.HashMap<String, Integer> WC = new java.util.HashMap<>();
    private static int cachedFont = -1;

    private static void checkCache() {
        if (cachedFont != Settings.font || CC.size() > 600 || CB.size() > 300 || WC.size() > 1200) {
            CC.clear(); CB.clear(); WC.clear(); cachedFont = Settings.font;
        }
    }
    public static Component c(String s) { checkCache(); return CC.computeIfAbsent(s, k -> Component.literal(k).withStyle(st(false))); }
    public static Component big(String s) { checkCache(); return CB.computeIfAbsent(s, k -> Component.literal(k).withStyle(st(true))); }
    public static int w(Font f, String s) { checkCache(); Integer v = WC.get(s); if (v == null) { v = f.width(c(s)); WC.put(s, v); } return v; }
    public static int wBig(Font f, String s) { return f.width(big(s)); }
    /** Trims text with an ellipsis so it fits maxW pixels. */
    public static String fit(Font f, String s, int maxW) {
        if (maxW <= 0) return "";
        if (w(f, s) <= maxW) return s;
        int lo = 1, hi = s.length() - 1, best = 1;
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1;
            if (w(f, s.substring(0, mid) + "…") <= maxW) { best = mid; lo = mid + 1; } else hi = mid - 1;
        }
        return s.substring(0, best) + "…";
    }
    public static void text(GuiGraphics g, Font f, String s, int x, int y, int argb) { g.drawString(f, c(s), x, y, argb, false); }
    public static void textBig(GuiGraphics g, Font f, String s, int x, int y, int argb) { g.drawString(f, big(s), x, y, argb, false); }
}
