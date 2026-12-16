package com.rustvisual;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * Click GUI with 5 layouts (Columns / Windows / Sidebar / Tabs / Dock), 5 looks (Glass / Solid / Neon / Minimal / Aurora),
 * 7 open and 7 close animations. Choice settings: left click = next value, right click = previous value.
 */
public class MenuScreen extends Screen {
    private static final int COLS = 5, HEADER = 26, ROWH = 20, GAP = 10;
    private static final int MUTED = 0x9AA0B8;

    /** kind: 0 module row, 1 toggle/mode/button setting, 2 slider */
    private record Hit(int x, int y, int w, int h, int kind, Module m, Setting s, int cy0, int cy1) {}
    private record CatHit(int x, int y, int w, int h, int cat) {}
    private record Panel(int idx, int cat, List<Module> mods, int x, int y, int w, int maxH) {}

    private final List<List<Module>> cols = new ArrayList<>();
    private final List<Hit> hits = new ArrayList<>();
    private final List<CatHit> catHits = new ArrayList<>();
    private final List<float[]> parts = new ArrayList<>();
    private final List<float[]> rips = new ArrayList<>();
    private final Random rnd = new Random();
    private final float[] scroll = new float[8], scrollT = new float[8], catSel = new float[COLS];
    private final int[][] rect = new int[8][6]; // px, py, pw, ph, viewH, contentH
    private final int[][] hdr = new int[8][4];  // header rect per panel (window dragging)
    private String search = "";
    private float openT = 0f, catFade = 1f;
    private boolean closing = false;
    private long last = System.nanoTime();
    private Module binding = null;
    private Setting dragS = null;
    private int dragX = 0, dragW = 1, selCat = 0, winDrag = -1;

    public MenuScreen() {
        super(Component.literal("Rust Visual"));
        for (int i = 0; i < COLS; i++) cols.add(new ArrayList<>());
        for (Module m : Modules.ALL) cols.get(m.cat).add(m);
        catSel[0] = 1f;
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override
    public void onClose() {
        closing = true;
        Config.save(Minecraft.getInstance());
    }

    private double tx(double x) { return (x - width / 2.0) / (Settings.menuScale / 100.0) + width / 2.0; }
    private double ty(double y) { return (y - height / 2.0) / (Settings.menuScale / 100.0) + height / 2.0; }

    private static float getWin(int i, boolean y) {
        switch (i) {
            case 0: return y ? Settings.winY0 : Settings.winX0;
            case 1: return y ? Settings.winY1 : Settings.winX1;
            case 2: return y ? Settings.winY2 : Settings.winX2;
            case 3: return y ? Settings.winY3 : Settings.winX3;
            default: return y ? Settings.winY4 : Settings.winX4;
        }
    }
    private static void setWin(int i, boolean y, float v) {
        switch (i) {
            case 0: if (y) Settings.winY0 = v; else Settings.winX0 = v; break;
            case 1: if (y) Settings.winY1 = v; else Settings.winX1 = v; break;
            case 2: if (y) Settings.winY2 = v; else Settings.winX2 = v; break;
            case 3: if (y) Settings.winY3 = v; else Settings.winX3 = v; break;
            default: if (y) Settings.winY4 = v; else Settings.winX4 = v; break;
        }
    }

    private static int setH(Setting s) { return s.type == Setting.Type.SLIDER ? 25 : (s.type == Setting.Type.BUTTON ? 21 : 18); }
    private static int settingsH(Module m) {
        if (m.settings.isEmpty()) return 0;
        int h = 4;
        for (Setting s : m.settings) h += setH(s);
        return h;
    }

    private void icon(GuiGraphics g, int c, int cx, int cy, int col) {
        switch (c) {
            case 0 -> {
                for (int i = 0; i < 9; i++) g.fill(cx - 4 + i, cy + 4 - i, cx - 3 + i + 1, cy + 5 - i, col);
                for (int j = 0; j < 4; j++) g.fill(cx - 4 + j, cy + 1 + j, cx - 3 + j, cy + 2 + j, col);
            }
            case 1 -> {
                g.fill(cx - 5, cy, cx + 1, cy + 1, col);
                for (int i = 0; i < 4; i++) g.fill(cx + 3 - i, cy - i, cx + 4 - i, cy + i + 1, col);
            }
            case 2 -> {
                for (int i = 0; i < 28; i++) {
                    double a = i * Math.PI * 2 / 28;
                    int x = cx + (int) Math.round(Math.cos(a) * 5), y = cy + (int) Math.round(Math.sin(a) * 5);
                    g.fill(x, y, x + 1, y + 1, col);
                }
                g.fill(cx - 5, cy, cx + 6, cy + 1, col);
                g.fill(cx, cy - 5, cx + 1, cy + 6, col);
            }
            case 3 -> {
                Ui.rrect(g, cx - 2, cy - 5, 5, 5, 2, col);
                Ui.rrect(g, cx - 4, cy + 1, 9, 5, 2, col);
            }
            default -> {
                for (int i = 0; i < 24; i++) {
                    double a = i * Math.PI * 2 / 24;
                    int x = cx + (int) Math.round(Math.cos(a) * 3.5), y = cy + (int) Math.round(Math.sin(a) * 3.5);
                    g.fill(x, y, x + 1, y + 1, col);
                }
                for (int i = 0; i < 8; i++) {
                    double a = i * Math.PI / 4;
                    int x = cx + (int) Math.round(Math.cos(a) * 5.5), y = cy + (int) Math.round(Math.sin(a) * 5.5);
                    g.fill(x - 1, y - 1, x + 1, y + 1, col);
                }
            }
        }
    }

    private String bindText(Module m) {
        if (!m.hasToggle()) return "";
        if (binding == m) return Lang.t("press");
        return m.bind > 0 ? "[" + Modules.keyName(m.bind) + "]" : "";
    }

    private void ripple(double mx, double my, int x, int y, int w, int h) {
        if (Settings.ripples) rips.add(new float[]{(float) mx, (float) my, 0f, x, y, w, h});
    }

    private void selectCat(int c) {
        if (c == selCat) return;
        selCat = c;
        catFade = 0f;
        for (int i = 0; i < 8; i++) { scroll[i] = 0f; scrollT[i] = 0f; }
        Sounds.click();
    }

    // ------------------------------------------------------------------ layout

    private boolean matches(Module m) {
        if (search.isEmpty()) return true;
        String q = search.toLowerCase();
        if (Lang.t(m.key).toLowerCase().contains(q) || m.key.toLowerCase().contains(q)) return true;
        for (Setting s : m.settings) if (Lang.t(s.key).toLowerCase().contains(q)) return true;
        return false;
    }

    private static char keyChar(int k) {
        boolean ru = Settings.lang == 1;
        if (k >= GLFW.GLFW_KEY_A && k <= GLFW.GLFW_KEY_Z)
            return ru ? "фисвуапршолдьтщзйкыегмцчня".charAt(k - GLFW.GLFW_KEY_A) : (char) ('a' + (k - GLFW.GLFW_KEY_A));
        if (k >= GLFW.GLFW_KEY_0 && k <= GLFW.GLFW_KEY_9) return (char) ('0' + (k - GLFW.GLFW_KEY_0));
        if (k == GLFW.GLFW_KEY_SPACE) return ' ';
        if (ru) {
            switch (k) {
                case GLFW.GLFW_KEY_LEFT_BRACKET: return 'х';
                case GLFW.GLFW_KEY_RIGHT_BRACKET: return 'ъ';
                case GLFW.GLFW_KEY_SEMICOLON: return 'ж';
                case GLFW.GLFW_KEY_APOSTROPHE: return 'э';
                case GLFW.GLFW_KEY_COMMA: return 'б';
                case GLFW.GLFW_KEY_PERIOD: return 'ю';
                case GLFW.GLFW_KEY_GRAVE_ACCENT: return 'ё';
                default: break;
            }
        }
        return 0;
    }

    private List<Panel> buildPanels() {
        List<Panel> list = new ArrayList<>();
        int layout = Settings.layout;
        catHits.clear();
        if (!search.isEmpty()) {
            List<Integer> cs = new ArrayList<>();
            List<List<Module>> fl = new ArrayList<>();
            for (int c = 0; c < COLS; c++) {
                List<Module> l = new ArrayList<>();
                for (Module m : cols.get(c)) if (matches(m)) l.add(m);
                if (!l.isEmpty()) { cs.add(c); fl.add(l); }
            }
            int n = Math.max(1, cs.size());
            int pw = Math.min(150, (width - GAP * (n + 1)) / n);
            int x0 = (width - (n * pw + (n - 1) * GAP)) / 2;
            for (int i = 0; i < cs.size(); i++) list.add(new Panel(cs.get(i), cs.get(i), fl.get(i), x0 + i * (pw + GAP), 20, pw, height - 56));
            return list;
        }
        if (layout <= 1) {
            int pw = Math.min(150, (width - GAP * (COLS + 1)) / COLS);
            int x0 = (width - (COLS * pw + (COLS - 1) * GAP)) / 2;
            for (int c = 0; c < COLS; c++) {
                int x = x0 + c * (pw + GAP), y = 20;
                if (layout == 1) { x += (int) getWin(c, false); y += (int) getWin(c, true); }
                list.add(new Panel(c, c, cols.get(c), x, y, pw, height - 56));
            }
        } else if (layout == 2) {
            int sw = 112, pw = Math.min(170, (width - sw - GAP * 5) / 3);
            int x0 = (width - (sw + GAP + 3 * pw + 2 * GAP)) / 2;
            for (int c = 0; c < COLS; c++) catHits.add(new CatHit(x0 + 6, 20 + 34 + c * 26, sw - 12, 24, c));
            for (int k = 0; k < 3; k++) {
                List<Module> sub = new ArrayList<>();
                List<Module> all = cols.get(selCat);
                for (int i = k; i < all.size(); i += 3) sub.add(all.get(i));
                list.add(new Panel(k, selCat, sub, x0 + sw + GAP + k * (pw + GAP), 20, pw, height - 56));
            }
        } else if (layout == 3) {
            int pw = Math.min(200, (width - GAP * 3) / 2);
            int x0 = (width - (2 * pw + GAP)) / 2;
            int bx = 0, totalW = 0;
            int[] ws = new int[COLS];
            for (int c = 0; c < COLS; c++) { ws[c] = Fonts.w(font, Lang.t("cat." + c)) + 36; totalW += ws[c] + 6; }
            bx = (width - totalW + 6) / 2;
            for (int c = 0; c < COLS; c++) { catHits.add(new CatHit(bx, 22, ws[c], 22, c)); bx += ws[c] + 6; }
            for (int k = 0; k < 2; k++) {
                List<Module> sub = new ArrayList<>();
                List<Module> all = cols.get(selCat);
                for (int i = k; i < all.size(); i += 2) sub.add(all.get(i));
                list.add(new Panel(k, selCat, sub, x0 + k * (pw + GAP), 54, pw, height - 90));
            }
        } else {
            int pw = Math.min(230, width - 40);
            int bw = 70, total = COLS * bw + (COLS - 1) * 6, bx = (width - total) / 2;
            for (int c = 0; c < COLS; c++) catHits.add(new CatHit(bx + c * (bw + 6), height - 56, bw, 28, c));
            list.add(new Panel(0, selCat, cols.get(selCat), (width - pw) / 2, 20, pw, height - 96));
        }
        return list;
    }

    // ------------------------------------------------------------------ render

    @Override
    public void render(GuiGraphics g, int rawMx, int rawMy, float pt) {
        long now = System.nanoTime();
        float dt = Math.min((now - last) / 1e9f, 0.05f);
        last = now;
        float sp = Settings.animSpeed / 100f;
        if (closing) {
            openT = Math.max(0f, openT - dt * 2.4f * sp);
            if (openT <= 0f) { Minecraft.getInstance().setScreen(null); return; }
        } else {
            openT = Math.min(1f, openT + dt * 1.4f * sp);
        }
        catFade = Math.min(1f, catFade + dt * 5f);
        float fa = Math.min(1f, openT * 1.5f);
        float tt = Ui.time();
        float ms = Settings.menuScale / 100f;
        int mx = (int) tx(rawMx), my = (int) ty(rawMy);

        if (Settings.menuBlur) { try { renderBlurredBackground(g); } catch (IllegalStateException ignored) { /* blur already applied this frame */ } }
        g.fill(0, 0, width, height, Ui.a(0x05060C, Settings.menuDim / 100f * fa));
        if (Settings.menuGlow) {
            Ui.glow(g, width * 0.22f + (float) Math.sin(tt * 0.31) * width * 0.08f, height * 0.40f + (float) Math.cos(tt * 0.23) * height * 0.10f, 120f, Ui.ACC, 0.22f * fa);
            Ui.glow(g, width * 0.78f + (float) Math.cos(tt * 0.27) * width * 0.08f, height * 0.62f + (float) Math.sin(tt * 0.35) * height * 0.10f, 120f, Ui.ACC2, 0.18f * fa);
        }
        renderParticles(g, dt, fa);

        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(width / 2f, height / 2f);
        pose.scale(ms, ms);
        pose.translate(-width / 2f, -height / 2f);
        hits.clear();

        List<Panel> panels = buildPanels();
        drawCatBar(g, dt, mx, my, fa);
        drawSearch(g, fa, tt);
        for (Panel p : panels) drawPanel(g, p, dt, sp, mx, my, tt);

        for (Iterator<float[]> it = rips.iterator(); it.hasNext(); ) {
            float[] r = it.next();
            r[2] += dt * 2.4f;
            if (r[2] >= 1f) { it.remove(); continue; }
            g.enableScissor((int) r[3], (int) r[4], (int) (r[3] + r[5]), (int) (r[4] + r[6]));
            int rad = (int) (6 + Ui.easeOut(r[2]) * 52);
            Ui.rrect(g, (int) r[0] - rad, (int) r[1] - rad, rad * 2, rad * 2, rad, Ui.a(Ui.ACC, (1f - r[2]) * 0.30f));
            g.disableScissor();
        }
        pose.popMatrix();

        String hint = Lang.t("hint");
        Fonts.text(g, font, hint, (width - Fonts.w(font, hint)) / 2, height - 22, Ui.a(MUTED, 0.9f * fa));
        String st = Lang.t("hook") + ": " + Hook.status(Minecraft.getInstance()) + "   " + Lang.t("mixin") + ": " + Hook.mixinStatus();
        Fonts.text(g, font, st, (width - Fonts.w(font, st)) / 2, height - 11, Ui.a(MUTED, 0.6f * fa));
    }

    private void drawCatBar(GuiGraphics g, float dt, int mx, int my, float fa) {
        int layout = Settings.layout;
        if (layout < 2 || catHits.isEmpty()) return;
        float a = Ui.easeOut(Mth.clamp(openT * 1.6f, 0f, 1f));
        for (int c = 0; c < COLS; c++) catSel[c] += ((c == selCat ? 1f : 0f) - catSel[c]) * Math.min(1f, dt * 12f);

        if (layout == 2) { // sidebar panel
            int x0 = catHits.get(0).x - 6, sw = catHits.get(0).w + 12;
            int hgt = 34 + COLS * 26 + 8;
            Ui.rrect(g, x0 - 1, 19, sw + 2, hgt + 2, 9, Ui.a(0xFFFFFF, 0.07f * a));
            Ui.rrect(g, x0, 20, sw, hgt, 8, Ui.a(0x262836, Settings.panelAlpha / 100f * a));
            Fonts.text(g, font, "RUST VISUAL", x0 + 12, 28, Ui.a(0xFFFFFF, a));
            for (int i = 0; i < 40; i++) g.fill(x0 + 12 + i, 41, x0 + 13 + i, 42, Ui.a(Ui.mix(Ui.ACC, Ui.ACC2, i / 40f), a));
        }
        for (CatHit h : catHits) {
            float s = catSel[h.cat];
            boolean hover = mx >= h.x && mx <= h.x + h.w && my >= h.y && my <= h.y + h.h;
            int pillA = layout == 2 ? 6 : 10;
            if (s > 0.01f || hover) Ui.rrect(g, h.x, h.y, h.w, h.h, pillA, Ui.a(Ui.ACC, (0.22f * s + (hover ? 0.08f : 0f)) * a));
            if (s > 0.01f) Ui.glow(g, h.x + h.w / 2f, h.y + h.h / 2f, 26f, Ui.ACC, 0.30f * s * a);
            icon(g, h.cat, h.x + 14, h.y + h.h / 2, Ui.a(Ui.mix(0xAAB0C8, 0xFFFFFF, s), a));
            Fonts.text(g, font, Lang.t("cat." + h.cat), h.x + 26, h.y + (h.h - 9) / 2 + 1, Ui.a(Ui.mix(0xAAB0C8, 0xFFFFFF, s), a));
        }
    }

    private void drawPanel(GuiGraphics g, Panel p, float dt, float sp, int mx, int my, float tt) {
        var pose = g.pose();
        int look = Settings.look;
        int cr = Math.max(2, (int) Settings.cornerRadius);

        // look parameters
        int bodyRgb = 0x262836, headRgb = 0x12131B, rowRgb = 0x14151D, rowHov = 0x2E3146;
        float bodyA = Settings.panelAlpha / 100f, headA = 0.86f, rowA = 0.66f;
        boolean neon = false, aurora = false, minimal = false;
        switch (look) {
            case 1 -> { bodyRgb = 0x1B1C26; bodyA = 0.97f; headRgb = 0x111219; headA = 1f; rowRgb = 0x252733; rowHov = 0x353849; rowA = 0.95f; }
            case 2 -> { bodyRgb = 0x0B0C13; bodyA = 0.88f; headRgb = 0x07080D; headA = 0.95f; rowRgb = 0x10111A; rowHov = 0x1A1C2A; rowA = 0.85f; neon = true; }
            case 3 -> { bodyA = 0f; headA = 0f; rowRgb = 0x14151D; rowHov = 0x2A2D40; rowA = 0.55f; minimal = true; }
            case 4 -> { bodyRgb = 0x20222E; bodyA = 0.70f; headA = 0.5f; aurora = true; }
            default -> { }
        }

        List<Module> mods = p.mods;
        float pOpen = Mth.clamp(openT * 1.6f - p.idx * 0.14f, 0f, 1f);
        float e = Ui.ease(pOpen, Settings.animStyle), a = Ui.easeOut(pOpen);
        if (a <= 0.01f) return;
        a *= catFade;

        float contentF = 4;
        for (Module m : mods) contentF += ROWH + settingsH(m) * m.openA;
        int contentH = (int) contentF + 2;
        int ph = Math.min(p.maxH, HEADER + 6 + contentH);
        int pw = p.w, px = p.x, py = p.y;

        int st = (closing && Settings.closeStyle > 0) ? Settings.closeStyle - 1 : Settings.openStyle;
        float sx = 1f, sy = 1f, pivX = px + pw / 2f, pivY = py + ph / 2f;
        switch (st) {
            case 0 -> py += (int) ((1f - e) * -46f);
            case 1 -> { sx = 0.86f + 0.14f * Math.min(e, 1.2f); sy = sx; }
            case 2 -> py += (int) ((1f - e) * 46f);
            case 3 -> { }
            case 4 -> { sx = 0.6f + 0.4f * Math.min(e, 1.15f); sy = sx; pivX = width / 2f; pivY = height / 2f; }
            case 5 -> px += (p.idx % 2 == 0 ? -1 : 1) * (int) ((1f - e) * 80f);
            default -> sx = Math.max(0.03f, Math.min(e, 1.1f));
        }
        if (Settings.layout >= 2) { py += (int) ((1f - catFade) * 8f); }

        int viewTop = py + HEADER + 2, viewBot = py + ph - 3, viewH = Math.max(1, viewBot - viewTop);
        int i = p.idx;
        rect[i][0] = px; rect[i][1] = py; rect[i][2] = pw; rect[i][3] = ph; rect[i][4] = viewH; rect[i][5] = contentH;
        hdr[i][0] = px; hdr[i][1] = py; hdr[i][2] = pw; hdr[i][3] = HEADER;
        scrollT[i] = Mth.clamp(scrollT[i], 0f, Math.max(0, contentH - viewH));
        scroll[i] += (scrollT[i] - scroll[i]) * Math.min(1f, dt * 12f);

        boolean scaled = sx != 1f || sy != 1f;
        if (scaled) {
            pose.pushMatrix();
            pose.translate(pivX, pivY);
            pose.scale(sx, sy);
            pose.translate(-pivX, -pivY);
        }

        // body
        if (!minimal) {
            int shadowLayers = Settings.quality == 0 ? 0 : (Settings.quality == 1 ? 2 : 4);
            if (look != 1) for (int k = shadowLayers; k >= 1; k--) Ui.rrect(g, px - k * 2, py - k * 2 + 5, pw + 4 * k, ph + 4 * k, cr + k * 2, Ui.a(0x000000, 0.026f * a));
            if (neon) {
                for (int k = 3; k >= 1; k--) Ui.rrect(g, px - k * 2, py - k * 2, pw + 4 * k, ph + 4 * k, cr + k * 2, Ui.a(Ui.ACC, 0.06f * a));
                Ui.rrect(g, px - 1, py - 1, pw + 2, ph + 2, cr + 1, Ui.a(Ui.ACC, 0.85f * a));
            } else {
                Ui.rrect(g, px - 1, py - 1, pw + 2, ph + 2, cr + 1, Ui.a(look == 1 ? 0x3A3D50 : 0xFFFFFF, (look == 1 ? 0.9f : 0.07f) * a));
            }
            Ui.rrect(g, px, py, pw, ph, cr, Ui.a(bodyRgb, bodyA * a));
            int hc = Ui.a(headRgb, headA * a);
            Ui.rrect(g, px, py, pw, HEADER, cr, hc);
            g.fill(px, py + HEADER - cr, px + pw, py + HEADER, hc);
            if (aurora) {
                for (int xx = cr; xx < pw - cr; xx += 4) {
                    float k = 0.5f + 0.5f * (float) Math.sin(xx * 0.04 - tt * 1.6);
                    g.fill(px + xx, py, px + xx + 4, py + HEADER, Ui.a(Ui.mix(Ui.ACC, Ui.ACC2, k), 0.30f * a));
                }
            }
        }
        for (int xx = 0; xx < pw - 16; xx += 4) {
            float k = 0.5f + 0.5f * (float) Math.sin(xx * 0.06 - tt * 2.2 + p.idx);
            g.fill(px + 8 + xx, py + HEADER, px + 12 + xx, py + HEADER + 1, Ui.a(Ui.mix(Ui.ACC, Ui.ACC2, k), (neon ? 1f : 0.85f) * a));
        }
        String title = Lang.t("cat." + p.cat);
        Fonts.text(g, font, title, px + (pw - Fonts.w(font, title)) / 2, py + 9, Ui.a(neon ? Ui.ACC : 0xFFFFFF, a));
        icon(g, p.cat, px + 12, py + 13, Ui.a(neon ? Ui.ACC : 0xFFFFFF, 0.85f * a));
        int enN = 0, totN = 0;
        for (Module m : mods) if (m.hasToggle()) { totN++; if (m.enabled()) enN++; }
        if (totN > 0 && pw >= 118) {
            String cn = enN + "/" + totN;
            int cw = Fonts.w(font, cn) + 10;
            Ui.rrect(g, px + pw - cw - 6, py + 6, cw, 14, 7, Ui.a(Ui.ACC, 0.18f * a));
            Fonts.text(g, font, cn, px + pw - cw - 1, py + 9, Ui.a(enN > 0 ? Ui.ACC : MUTED, a));
        }

        // module list
        g.enableScissor(px, viewTop, px + pw, viewBot);
        int y = viewTop + 2 - (int) scroll[i];
        for (Module m : mods) {
            m.openA += ((m.open ? 1f : 0f) - m.openA) * Math.min(1f, dt * 12f * sp);
            m.enA += ((m.enabled() ? 1f : 0f) - m.enA) * Math.min(1f, dt * 14f);
            int rx = px + 4, rw = pw - 8;
            boolean hover = mx >= rx && mx <= rx + rw && my >= Math.max(y, viewTop) && my <= Math.min(y + ROWH - 2, viewBot);
            m.hovA += ((hover ? 1f : 0f) - m.hovA) * Math.min(1f, dt * 14f);

            Ui.rrect(g, rx, y, rw, ROWH - 2, 5, Ui.a(Ui.mix(rowRgb, rowHov, m.hovA), rowA * a));
            if (neon) Ui.rrect(g, rx, y, rw, ROWH - 2, 5, Ui.a(Ui.ACC, (0.10f + 0.25f * m.enA) * a));
            if (Settings.spotlight && m.hovA > 0.02f) {
                g.enableScissor(rx, y, rx + rw, y + ROWH - 2);
                Ui.glow(g, mx, my, 38f, Ui.ACC, 0.55f * m.hovA * a);
                g.disableScissor();
            }
            if (m.enA > 0.01f) {
                Ui.rrect(g, rx, y + 3, 2, ROWH - 8, 1, Ui.a(Ui.ACC, m.enA * a));
                Ui.rrect(g, rx, y, rw, ROWH - 2, 5, Ui.a(Ui.ACC, 0.08f * m.enA * a));
            }
            int nameCol = Ui.mix(0xE6E8F2, Ui.ACC, m.enA);
            int right = rx + rw - 8;
            if (!m.settings.isEmpty()) {
                int pcx = rx + rw - 10, pcy = y + (ROWH - 2) / 2;
                g.fill(pcx - 3, pcy, pcx + 4, pcy + 1, Ui.a(MUTED, a));
                g.fill(pcx, pcy - 3, pcx + 1, pcy + 4, Ui.a(MUTED, a * (1f - m.openA)));
                right = pcx - 8;
            }
            if (m.primary != null) {
                String pv = Lang.t(m.primary.modes[(int) Math.round(m.primary.get.getAsDouble())]);
                Fonts.text(g, font, pv, right - Fonts.w(font, pv), y + 6, Ui.a(Ui.ACC, a));
                right -= Fonts.w(font, pv) + 6;
            }
            String bt = bindText(m);
            if (!bt.isEmpty()) {
                Fonts.text(g, font, bt, right - Fonts.w(font, bt), y + 6, Ui.a(binding == m ? Ui.ACC : MUTED, a));
                right -= Fonts.w(font, bt) + 6;
            }
            Fonts.text(g, font, Fonts.fit(font, Lang.t(m.key), right - (rx + 8)), rx + 8, y + 6, Ui.a(nameCol, a));
            hits.add(new Hit(rx, y, rw, ROWH - 2, 0, m, null, viewTop, viewBot));
            y += ROWH;

            float sh = settingsH(m) * m.openA;
            if (sh > 0.5f) {
                int sy0 = y, sEnd = y + (int) sh;
                g.enableScissor(px, sy0, px + pw, sEnd);
                int yy = sy0 + 2;
                float sa = a * m.openA;
                for (Setting s : m.settings) {
                    if (s.anim < 0) s.anim = s.norm();
                    s.anim += (s.norm() - s.anim) * Math.min(1f, dt * 14f);
                    int sx2 = rx + 6, sw = rw - 12, hgt = setH(s);
                    int cy0 = Math.max(viewTop, sy0), cy1 = Math.min(viewBot, sEnd);
                    String lab = Lang.t(s.key);
                    switch (s.type) {
                        case TOGGLE -> {
                            Fonts.text(g, font, Fonts.fit(font, lab, sw - 34), sx2, yy + 4, Ui.a(0xDADDEA, sa));
                            int tx = sx2 + sw - 24, ty = yy + 3;
                            Ui.rrect(g, tx, ty, 24, 11, 5, Ui.a(Ui.mix(0x2A2D3C, Ui.ACC, s.anim), sa));
                            Ui.rrect(g, tx + 1 + (int) (s.anim * 12f), ty + 1, 9, 9, 4, Ui.a(0xFFFFFF, sa));
                            hits.add(new Hit(rx, yy, rw, hgt, 1, m, s, cy0, cy1));
                        }
                        case BUTTON -> {
                            Ui.rrect(g, sx2, yy + 1, sw, 16, 7, Ui.a(Ui.ACC, 0.22f * sa));
                            Fonts.text(g, font, lab, sx2 + (sw - Fonts.w(font, lab)) / 2, yy + 5, Ui.a(0xFFFFFF, sa));
                            hits.add(new Hit(rx, yy, rw, hgt, 1, m, s, cy0, cy1));
                        }
                        case MODE -> {
                            String val = Lang.t(s.modes[(int) Math.round(s.get.getAsDouble())]);
                            int vw = Fonts.w(font, val) + 12;
                            Fonts.text(g, font, Fonts.fit(font, lab, sw - vw - 6), sx2, yy + 4, Ui.a(0xDADDEA, sa));
                            Ui.rrect(g, sx2 + sw - vw, yy + 1, vw, 14, 6, Ui.a(Ui.ACC, 0.20f * sa));
                            Fonts.text(g, font, val, sx2 + sw - vw + 6, yy + 4, Ui.a(0xFFFFFF, sa));
                            hits.add(new Hit(rx, yy, rw, hgt, 1, m, s, cy0, cy1));
                        }
                        default -> {
                            String val = String.valueOf(Math.round(s.get.getAsDouble()));
                            int vw = Fonts.w(font, val);
                            Fonts.text(g, font, Fonts.fit(font, lab, sw - vw - 6), sx2, yy + 1, Ui.a(0xDADDEA, sa));
                            Fonts.text(g, font, val, sx2 + sw - vw, yy + 1, Ui.a(0xB4BEFF, sa));
                            int ty = yy + 15;
                            Ui.rrect(g, sx2, ty, sw, 4, 2, Ui.a(0x2A2D3C, sa));
                            int fw = Math.max(4, (int) (sw * s.anim));
                            for (int k = 0; k < fw; k++)
                                g.fill(sx2 + k, ty + 1, sx2 + k + 1, ty + 3, Ui.a(Ui.mix(Ui.ACC, Ui.ACC2, k / (float) sw), sa));
                            Ui.rrect(g, sx2, ty, Math.min(fw, 4), 4, 2, Ui.a(Ui.ACC, sa));
                            Ui.glow(g, sx2 + fw, ty + 2, 11f, Ui.ACC, 0.6f * sa);
                            Ui.rrect(g, sx2 + fw - 4, ty - 2, 8, 8, 4, Ui.a(0xFFFFFF, sa));
                            hits.add(new Hit(sx2, yy, sw, hgt, 2, m, s, cy0, cy1));
                        }
                    }
                    yy += hgt;
                }
                g.disableScissor();
            }
            y += (int) sh;
        }
        g.disableScissor();

        if (contentH > viewH) {
            int th = Math.max(12, viewH * viewH / contentH);
            int tyy = viewTop + 2 + (int) ((viewH - 4 - th) * (scroll[i] / Math.max(1f, contentH - viewH)));
            Ui.rrect(g, px + pw - 4, tyy, 2, th, 1, Ui.a(0xFFFFFF, 0.35f * a));
        }
        if (scaled) pose.popMatrix();
    }

    private void renderParticles(GuiGraphics g, float dt, float e) {
        int max = (int) Settings.menuParticleCount;
        if (Settings.menuParticles && parts.size() < max && rnd.nextFloat() < 0.6f)
            parts.add(new float[]{rnd.nextFloat() * width, height + 4, (rnd.nextFloat() - 0.5f) * 12f, -(15f + rnd.nextFloat() * 35f), 1f});
        for (Iterator<float[]> it = parts.iterator(); it.hasNext(); ) {
            float[] p = it.next();
            p[0] += p[2] * dt; p[1] += p[3] * dt; p[4] -= dt * 0.25f;
            if (p[4] <= 0f || p[1] < -4f) { it.remove(); continue; }
            Ui.rrect(g, (int) p[0] - 2, (int) p[1] - 2, 5, 5, 2, Ui.a(0xDDE2FF, p[4] * 0.10f * e));
            Ui.rrect(g, (int) p[0], (int) p[1], 2, 2, 1, Ui.a(0xFFFFFF, p[4] * 0.70f * e));
        }
    }

    // ------------------------------------------------------------------ input

    private Hit hitAt(double mx, double my) {
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit h = hits.get(i);
            if (mx >= h.x && mx <= h.x + h.w && my >= Math.max(h.y, h.cy0) && my <= Math.min(h.y + h.h, h.cy1)) return h;
        }
        return null;
    }

    private void slide(double mx) {
        double t = Math.max(0, Math.min(1, (mx - dragX) / (double) dragW));
        dragS.set.accept(dragS.min + t * (dragS.max - dragS.min));
    }

    /** next (btn 0) or previous (btn 1) value of a choice setting */
    private static void cycle(Setting s, int btn) {
        long n = (long) (s.max + 1), cur = Math.round(s.get.getAsDouble());
        s.set.accept(btn == 0 ? (cur + 1) % n : (cur + n - 1) % n);
        Sounds.click();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent ev, boolean dbl) {
        if (closing) return false;
        double mx = tx(ev.x()), my = ty(ev.y());
        int btn = ev.button();

        for (CatHit c : catHits)
            if (mx >= c.x && mx <= c.x + c.w && my >= c.y && my <= c.y + c.h) { if (btn == 0) selectCat(c.cat); return true; }

        Hit h = hitAt(mx, my);
        if (h == null) {
            if (Settings.layout == 1 && btn == 0)
                for (int i = 0; i < COLS; i++)
                    if (mx >= hdr[i][0] && mx <= hdr[i][0] + hdr[i][2] && my >= hdr[i][1] && my <= hdr[i][1] + hdr[i][3]) { winDrag = i; return true; }
            return false;
        }
        ripple(mx, my, h.x, Math.max(h.y, h.cy0), h.w, Math.min(h.y + h.h, h.cy1) - Math.max(h.y, h.cy0));
        for (int k = 0; k < 5; k++)
            parts.add(new float[]{(float) mx, (float) my, (rnd.nextFloat() - 0.5f) * 70f, (rnd.nextFloat() - 0.5f) * 70f, 0.7f});

        if (h.kind == 0) {
            Module m = h.m;
            boolean onPlus = mx >= h.x + h.w - 22 && !m.settings.isEmpty();
            if (btn == 2) { if (m.hasToggle()) binding = m; }
            else if (onPlus) { m.open = !m.open; Sounds.click(); }
            else if (m.primary != null) { if (btn == 0 || btn == 1) cycle(m.primary, btn); }
            else if (btn == 1 || !m.hasToggle()) { if (!m.settings.isEmpty()) { m.open = !m.open; Sounds.click(); } }
            else if (btn == 0) m.toggle();
            return true;
        }
        Setting s = h.s;
        if (h.kind == 1) {
            if (s.type == Setting.Type.TOGGLE) { if (btn == 0) { s.set.accept(s.get.getAsDouble() > 0.5 ? 0 : 1); Sounds.click(); } }
            else if (s.type == Setting.Type.BUTTON) { if (btn == 0) { s.set.accept(1); Sounds.click(); } }
            else if (btn == 0 || btn == 1) cycle(s, btn);
            return true;
        }
        if (btn == 0) { dragS = s; dragX = h.x; dragW = h.w; slide(mx); }
        else if (btn == 1) { s.set.accept(s.def); Sounds.click(); }
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent ev, double dx, double dy) {
        if (dragS != null) { slide(tx(ev.x())); return true; }
        if (winDrag >= 0) {
            float k = 100f / Settings.menuScale;
            setWin(winDrag, false, getWin(winDrag, false) + (float) dx * k);
            setWin(winDrag, true, getWin(winDrag, true) + (float) dy * k);
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent ev) {
        if (winDrag >= 0) Config.save(Minecraft.getInstance());
        dragS = null;
        winDrag = -1;
        return false;
    }

    @Override
    public boolean mouseScrolled(double rawMx, double rawMy, double sx, double sy) {
        double mx = tx(rawMx), my = ty(rawMy);
        for (int c = 0; c < 8; c++) {
            int[] r = rect[c];
            if (r[2] > 0 && mx >= r[0] && mx <= r[0] + r[2] && my >= r[1] && my <= r[1] + r[3]) {
                scrollT[c] = Mth.clamp(scrollT[c] - (float) sy * 20f, 0f, Math.max(0, r[5] - r[4]));
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean keyPressed(KeyEvent ev) {
        if (binding != null) {
            int k = ev.key();
            if (k == GLFW.GLFW_KEY_ESCAPE || k == GLFW.GLFW_KEY_DELETE || k == GLFW.GLFW_KEY_RIGHT_SHIFT) binding.bind = -1;
            else binding.bind = k;
            binding = null;
            Config.save(Minecraft.getInstance());
            return true;
        }
        int k = ev.key();
        if (k == GLFW.GLFW_KEY_ESCAPE && !search.isEmpty()) { search = ""; return true; }
        if (k == GLFW.GLFW_KEY_BACKSPACE) { if (!search.isEmpty()) search = search.substring(0, search.length() - 1); return true; }
        char ch = keyChar(k);
        if (ch != 0 && search.length() < 24) { search += ch; for (int i = 0; i < 8; i++) { scroll[i] = 0f; scrollT[i] = 0f; } return true; }
        return super.keyPressed(ev);
    }

    private void drawSearch(GuiGraphics g, float fa, float tt) {
        boolean has = !search.isEmpty();
        String txt = has ? search : Lang.t("searchHint");
        int tw = Math.max(150, Fonts.w(font, txt) + 26), x = (width - tw) / 2, y = 3;
        Ui.rrect(g, x - 1, y - 1, tw + 2, 17, 8, Ui.a(Ui.ACC, (has ? 0.55f : 0.18f) * fa));
        Ui.rrect(g, x, y, tw, 15, 7, Ui.a(0x0B0B12, 0.80f * fa));
        Fonts.text(g, font, txt, x + 10, y + 3, Ui.a(has ? 0xFFFFFF : MUTED, fa));
        if (has && ((int) (tt * 2f)) % 2 == 0) g.fill(x + 11 + Fonts.w(font, txt), y + 3, x + 12 + Fonts.w(font, txt), y + 12, Ui.a(Ui.ACC, fa));
    }
}
