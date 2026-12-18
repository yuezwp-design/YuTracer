package com.yuez.yutracer;

// v3.0.0 design tokens (pure logic, JVM-testable): one radius set,
// one icon geometry, one touch/type floor for the whole app.
// Flat lists + hairlines replace cards; only sticky notes, PDU
// envelopes and code blocks keep a bounded surface.
class UiTokens {
    static final int RADIUS = 10;        // every surface/control
    static final int RADIUS_SHEET = 16;  // bottom-sheet top corners
    static final int RADIUS_DRAWER = 16; // drawer outer corners
    static final int RADIUS_PILL = 999;  // true circles only
    static final int RADIUS_DOT = 3;     // handles / status dots
    static final int TOUCH_DP = 40;      // minimum hit target
    static final int ROW_DP = 46;        // standard list row
    static final int ROW_COMPACT_DP = 44;
    // v3.0.2 true-compact size system (384dp device, 360dp floor).
    // Visual heights are pressed down; hit targets stay >=40dp.
    static final int TOPBAR_DP = 48;
    static final float TITLE_SP = 16f;
    static final float BODY_SP = 14f;
    static final float SECONDARY_SP = 12f;
    static final int ROW2_DP = 54;       // two-line row cap
    static final int BUTTON_DP = 40;
    static final int INPUT_DP = 40;
    static final int SEG_DP = 40;        // tabs / segmented (touch floor)
    static final int SWITCH_ROW_DP = 46;
    static final int SHEET_PAD_DP = 14;
    static final float AI_BODY_SP = 14.5f;
    static final float AI_LINE = 1.4f;
    static final int TOOL_ROW_DP = 36;
    static final int THINK_ROW_DP = 32;
    // One type scale: legacy oversize requests collapse onto it.
    static float fontFor(float sp) {
        // monotonic: hierarchy never inverts (H4 < H3 < H2 < title)
        if (sp >= 16f) return 16f;
        return Math.max(MIN_SP, sp);
    }
    static final float MIN_SP = 11f;     // type floor
    static final float ICON_GLYPH_DP = 20f;  // optical glyph box
    static final float ICON_STROKE_DP = 1.6f; // one stroke weight
    // v3.0.5: expand/enter chevrons are small thin glyphs matched to
    // 11.5-14sp row text, never the full 20dp icon box (Yue真机截图).
    static final int CHEVRON_DP = 16;
    static final float CHEVRON_STROKE_DP = 1.3f;
    static final int ICON_TOUCH_DP = 40;
    static final int PAGE_PAD_DP = 16;
    static final int CONTEXT_DEFAULT = 1000000; // 1M

    // Any legacy radius request collapses onto the token set:
    // dots/handles stay small, true circles stay round, every
    // other surface/control is exactly RADIUS.
    static int radiusFor(int requested) {
        if (requested <= RADIUS_DOT) return requested;
        if (requested >= RADIUS_PILL) return RADIUS;
        return RADIUS;
    }
    static int pillRadius() { return RADIUS_PILL; }

    // WCAG contrast ratio between two ARGB colours.
    static double contrast(int fg, int bg) {
        double a = luminance(fg), b = luminance(bg);
        double hi = Math.max(a, b), lo = Math.min(a, b);
        return (hi + 0.05) / (lo + 0.05);
    }
    static double luminance(int c) {
        double r = channel((c >> 16) & 0xFF);
        double g = channel((c >> 8) & 0xFF);
        double b = channel(c & 0xFF);
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }
    static double channel(int v) {
        double s = v / 255.0;
        return s <= 0.03928 ? s / 12.92
            : Math.pow((s + 0.055) / 1.055, 2.4);
    }

    // Estimated label width in dp: CJK glyphs are 1em, ASCII
    // ~0.55em, spaces 0.3em. Used by 360/384dp fit assertions.
    static float labelWidthDp(String s, float sp, float fontScale) {
        float w = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == ' ') w += 0.30f;
            else if (c < 128) w += 0.55f;
            else w += 1.0f;
        }
        return w * sp * fontScale;
    }
    // AI bottom controls row: plus40 + model(flex, ONE line,
    // shrink to 11sp floor, never wraps/truncates) + thinking +
    // web + expand40 + send40 + 5 gaps of 3 + card pad 12 +
    // page pad 16. Model name deepseek-v4.1-flash fits at 11sp.
    static float aiModelAvailDp(int widthDp, float fontScale) {
        float fixed = 40 + 40 + 40 + 5 * 2 + 10 + 16;
        float think = labelWidthDp("思考·深", 11.5f, fontScale) + 8;
        float web = labelWidthDp("联网", 11.5f, fontScale) + 8;
        return widthDp - fixed - think - web;
    }
    static boolean aiControlsFit(int widthDp, float fontScale) {
        return labelWidthDp("deepseek-v4.1-flash", MIN_SP, fontScale)
            <= aiModelAvailDp(widthDp, fontScale) + 6;
    }
    // Equal cells (tool row / tray tabs) keep >=40dp touch and
    // the label fits at the 11sp floor or wraps to two lines.
    static boolean cellFits(int widthDp, int cells, String label,
            float fontScale) {
        float cell = (widthDp - 24f) / cells;
        if (cell < TOUCH_DP) return false;
        return labelWidthDp(label, MIN_SP, fontScale) <= cell * 2 - 4;
    }
}
