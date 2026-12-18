package com.climasim.ui.panels;

import com.climasim.state.AppState;
import com.climasim.state.StateManager;
import com.climasim.ui.UIManager;
import com.climasim.ui.UILayoutManager;

import imgui.ImDrawList;
import imgui.ImGui;
import imgui.ImVec2;
import imgui.flag.ImGuiCol;
import imgui.flag.ImGuiCond;
import imgui.flag.ImGuiStyleVar;
import imgui.flag.ImGuiWindowFlags;
import com.climasim.globe.TextureLoader;

/**
 * CLIMASIM Welcome Panel — visual-first redesign.
 *
 * Replaces the old text-heavy cards/ticker with:
 *  - an animated ImDrawList "globe" with orbiting dots per climate system
 *  - 4 radial gauges carrying the real headline numbers
 *  - 6 feature cards, each with a small hand-drawn vector icon instead of
 *    a paragraph of description
 *
 * ImDrawList calls here follow the same pattern already used in
 * CityLabelRenderer.java (addCircleFilled / addText, ABGR color packing).
 */
public class WelcomePanel {

    private final StateManager stateManager;
    private float time = 0.0f;
    private int logoTextureId = -1;
    private boolean logoLoadAttempted = false;

    private static final float HERO_H = 190f;
    private static final float BAR_H  = 84f;


    private static final int ICON_THERMOMETER = 0;
    private static final int ICON_TREE        = 1;
    private static final int ICON_WAVES       = 2;
    private static final int ICON_LIGHTNING   = 3;
    private static final int ICON_SNOWFLAKE   = 4;
    private static final int ICON_BUBBLES     = 5;

    // { label, r, g, b, panelName, particleLayer, iconType, badgeValue }
    private static final Object[][] FEATURES = {
        { "WARMING",   1.0f, 0.35f, 0.1f,  "global_warming",  "temperature", ICON_THERMOMETER, "+1.2°C"   },
        { "FORESTS",   0.2f, 0.75f, 0.2f,  "deforestation",   "forest",      ICON_TREE,         "-17%"    },
        { "SEA LEVEL", 0.1f, 0.55f, 1.0f,  "sea_level",       "sea_level",   ICON_WAVES,        "+101mm"  },
        { "WEATHER",   1.0f, 0.55f, 0.0f,  "extreme_weather", "disasters",   ICON_LIGHTNING,    "443/yr"  },
        { "ARCTIC",    0.4f, 0.85f, 1.0f,  "arctic_ice",      "temperature", ICON_SNOWFLAKE,    "-13%/dec"},
        { "OCEAN pH",  0.5f, 0.2f,  0.9f,  "ocean_acid",      "ocean_ph",   ICON_BUBBLES,      "-0.1"    },
    };

    public WelcomePanel(StateManager stateManager) {
        this.stateManager = stateManager;
    }

    public void render(float deltaTime) {
        time += deltaTime;
        ensureLogoLoaded();  

        UILayoutManager.Layout layout = UIManager.getInstance().getUILayoutManager().get();
        UILayoutManager.Rect rail = layout.leftPrimary;
        float winW = rail.width;
        float winH = rail.height + UILayoutManager.RAIL_GAP + layout.leftInsight.height;

        UIManager.applyPanelBounds(new UILayoutManager.Rect(rail.x, rail.y, winW, winH));

        ImGui.pushStyleVar(ImGuiStyleVar.WindowRounding, 8.0f);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 0, 0);
        ImGui.pushStyleColor(ImGuiCol.WindowBg, 0.02f, 0.03f, 0.07f, 0.94f);
        ImGui.pushStyleColor(ImGuiCol.Border, 0.15f, 0.35f, 0.6f, 0.6f);

        int flags = ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove |
                    ImGuiWindowFlags.NoCollapse | ImGuiWindowFlags.NoTitleBar |
                    ImGuiWindowFlags.NoScrollbar;

        if (ImGui.begin("##climasim_welcome", flags)) {
            renderLogoBackground(winW, winH);
            renderOrbitHero(winW);
            renderFeatureGrid(winW, winH);
            renderBottomBar(winW, winH);
        }
        ImGui.end();

        ImGui.popStyleColor(2);
        ImGui.popStyleVar(2);
    }
    private void ensureLogoLoaded() {
        if (logoLoadAttempted) return;
        logoLoadAttempted = true;
        try {
            logoTextureId = TextureLoader.loadTexture("textures/icons/earth_512.png");
        } catch (Exception e) {
            System.err.println("WelcomePanel: failed to load logo texture: " + e.getMessage());
            logoTextureId = -1;
        }
    }
    private void renderLogoBackground(float winW, float winH) {
        if (logoTextureId < 0) return;
        ImVec2 winPos = ImGui.getWindowPos();
        ImDrawList dl = ImGui.getWindowDrawList();

        // Scales to the larger dimension so it fully covers the panel, like
        // CSS "background-size: cover" — centered, faint enough that text
        // drawn on top of it stays readable.
        float size = Math.max(winW, winH) * 1.15f;
        float x0 = winPos.x + (winW - size) * 0.5f;
        float y0 = winPos.y + (winH - size) * 0.5f;

        int tint = rgba(1f, 1f, 1f, 0.16f); // watermark strength — raise/lower to taste
        dl.addImage(logoTextureId, x0, y0, x0 + size, y0 + size, 0f, 0f, 1f, 1f, tint);
    }

    // =========================================================================
    // HERO — animated globe with orbiting hotspots, replaces the old
    // title+paragraph block. Real numbers still shown, as radial gauges.
    // =========================================================================
    private void renderOrbitHero(float winW) {
        ImGui.setCursorPos(0, 0);
        ImGui.pushStyleColor(ImGuiCol.ChildBg, 0.03f, 0.04f, 0.09f, 1.0f);
        ImGui.beginChild("##hero", winW, HERO_H, false);

        ImGui.setCursorPos(16, 12);
        ImGui.pushStyleColor(ImGuiCol.ChildBg, 0.03f, 0.04f, 0.09f, 0.55f);
        ImGui.text("CLIMASIM");
        ImGui.popStyleColor();

        ImGui.setCursorPos(winW - 90.0f, 8.0f);
        ImGui.pushStyleColor(ImGuiCol.Button, 0.30f, 0.10f, 0.14f, 1.0f);
        ImGui.pushStyleColor(ImGuiCol.ButtonHovered, 0.72f, 0.16f, 0.22f, 1.0f);
        ImGui.pushStyleColor(ImGuiCol.ButtonActive, 0.55f, 0.08f, 0.12f, 1.0f);
        if (ImGui.button("Exit", 72.0f, 28.0f)) UIManager.getInstance().requestExit();
        ImGui.popStyleColor(3);

        ImGui.setCursorPos(0.0f, 0.0f);
        ImVec2 origin = ImGui.getCursorScreenPos();
        ImDrawList dl = ImGui.getWindowDrawList();

        float cx = origin.x + winW * 0.5f;
        float cy = origin.y + HERO_H * 0.42f;
        float coreR = Math.min(46.0f, winW * 0.12f);

        // Soft outer rings standing in for atmosphere
        for (int i = 3; i >= 0; i--) {
            float ringR = coreR + i * 9;
            float a = 0.10f + (3 - i) * 0.05f;
            dl.addCircle(cx, cy, ringR, rgba(0.3f, 0.6f, 1.0f, a), 48, 1.5f);
        }
        dl.addCircleFilled(cx, cy, coreR, rgba(0.15f, 0.35f, 0.65f, 0.9f));
        dl.addCircle(cx, cy, coreR, rgba(0.4f, 0.75f, 1.0f, 0.9f), 48, 2.0f);

        // Latitude rings for texture
        for (int i = 1; i <= 2; i++) {
            float r = coreR * (1.0f - i * 0.28f);
            dl.addCircle(cx, cy, r, rgba(0.5f, 0.8f, 1.0f, 0.25f), 32, 1.0f);
        }

        // One orbiting dot per climate system, colored to match its card
        for (int i = 0; i < FEATURES.length; i++) {
            float r = (float) FEATURES[i][1];
            float g = (float) FEATURES[i][2];
            float b = (float) FEATURES[i][3];
            float orbitR = coreR + 26 + (i % 3) * 16;
            float speed  = 0.35f + (i * 0.11f);
            float angle  = time * speed + i * 1.15f;
            float px = cx + orbitR * (float) Math.cos(angle);
            float py = cy + orbitR * 0.55f * (float) Math.sin(angle);

            dl.addCircleFilled(px, py, 4.0f, rgba(r, g, b, 0.95f));
            dl.addCircle(px, py, 7.0f, rgba(r, g, b, 0.35f), 16, 1.5f);
        }

        // "System alive" heartbeat pulse
        float pulseT = (time * 0.6f) % 1.0f;
        float pulseR = coreR + 8 + pulseT * 60;
        float pulseA = (1.0f - pulseT) * 0.5f;
        dl.addCircle(cx, cy, pulseR, rgba(0.3f, 0.7f, 1.0f, pulseA), 48, 2.0f);

        // 4 radial gauges carrying the real headline numbers
        String[]  gaugeLabels = {"+1.2°C", "426ppm", "-13%", "+101mm"};
        float[]   gaugeFills  = {0.55f, 0.65f, 0.7f, 0.5f};
        float[][] gaugeColors = {
            {1.0f, 0.4f, 0.1f}, {0.3f, 0.8f, 1.0f}, {0.2f, 0.9f, 0.3f}, {1.0f, 0.75f, 0.1f}
        };
        if (winW >= 640.0f) {
            float gStartX  = 250f;
            float gSpacing = (winW - gStartX - 30f) / 4f;
            for (int i = 0; i < 4; i++) {
                float gx = origin.x + gStartX + i * gSpacing + gSpacing * 0.5f;
                drawRadialGauge(dl, gx, cy, 30, gaugeFills[i], gaugeColors[i], gaugeLabels[i]);
            }
        } else {
            dl.addText(origin.x + 16.0f, origin.y + 142.0f, rgba(1f, 0.72f, 0.38f, 1f),
                "Temp +1.2 C  |  CO2 426 ppm");
            dl.addText(origin.x + 16.0f, origin.y + 160.0f, rgba(0.52f, 0.86f, 1f, 1f),
                "Ice -13%  |  Sea +101 mm");
        }

        ImGui.setCursorPos(16, HERO_H - 26);
        ImGui.pushStyleColor(ImGuiCol.Text, 0.4f, 0.45f, 0.6f, 0.8f);
        ImGui.text("Click a system below to explore");
        ImGui.popStyleColor();

        ImGui.endChild();
        ImGui.popStyleColor();
    }

    private void drawRadialGauge(ImDrawList dl, float cx, float cy, float radius,
                                  float fill, float[] color, String value) {
        int segments = 40;
        float startAngle = (float) (Math.PI * 0.75);
        float sweep      = (float) (Math.PI * 1.5);

        drawArc(dl, cx, cy, radius, startAngle, sweep, rgba(1f, 1f, 1f, 0.08f), 6f, segments);
        drawArc(dl, cx, cy, radius, startAngle, sweep * Math.max(0.02f, fill),
            rgba(color[0], color[1], color[2], 0.95f), 6f, segments);

        dl.addCircleFilled(cx, cy, radius - 12,
            rgba(color[0] * 0.15f, color[1] * 0.15f, color[2] * 0.15f, 0.9f));

        ImVec2 ts = ImGui.calcTextSize(value);
        dl.addText(cx - ts.x * 0.5f, cy - ts.y * 0.5f, rgba(1f, 1f, 1f, 0.95f), value);
    }

    private void drawArc(ImDrawList dl, float cx, float cy, float r,
                          float startAngle, float sweep, int color, float thickness, int segments) {
        float prevX = cx + r * (float) Math.cos(startAngle);
        float prevY = cy + r * (float) Math.sin(startAngle);
        for (int i = 1; i <= segments; i++) {
            float t = startAngle + sweep * (i / (float) segments);
            float x = cx + r * (float) Math.cos(t);
            float y = cy + r * (float) Math.sin(t);
            dl.addLine(prevX, prevY, x, y, color, thickness);
            prevX = x; prevY = y;
        }
    }

    private int rgba(float r, float g, float b, float a) {
        // ABGR packing — matches CityLabelRenderer's applyAlpha()/textCol convention
        int ri = clamp255(r), gi = clamp255(g), bi = clamp255(b), ai = clamp255(a);
        return (ai << 24) | (bi << 16) | (gi << 8) | ri;
    }
    private int clamp255(float v) { return Math.max(0, Math.min(255, (int) (v * 255))); }

    // =========================================================================
    // FEATURE GRID — icon-first cards
    // =========================================================================
    private void renderFeatureGrid(float winW, float winH) {
        float gridH = winH - HERO_H - BAR_H;
        ImGui.setCursorPos(0, HERO_H);
        ImGui.pushStyleColor(ImGuiCol.ChildBg, 0.02f, 0.03f, 0.07f, 0.45f);
        ImGui.beginChild("##grid", winW, gridH, false);

        int columns = winW < 500.0f ? 2 : 3;
        int rows = (FEATURES.length + columns - 1) / columns;
        float cardW = (winW - 48.0f) / columns;
        float cardH = (gridH - 24.0f) / rows;
        float padX = 20, padY = 12;

        for (int i = 0; i < FEATURES.length; i++) {
            int col = i % columns, row = i / columns;
            float cx = padX + col * (cardW + 8);
            float cy = padY + row * (cardH + 8);
            ImGui.setCursorPos(cx, cy);
            renderFeatureCard(i, cardW, cardH);
        }

        ImGui.endChild();
        ImGui.popStyleColor();
    }

    private void renderFeatureCard(int idx, float cardW, float cardH) {
        String label = (String) FEATURES[idx][0];
        float  r     = (float)  FEATURES[idx][1];
        float  g     = (float)  FEATURES[idx][2];
        float  b     = (float)  FEATURES[idx][3];
        String panel = (String) FEATURES[idx][4];
        String layer = (String) FEATURES[idx][5];
        int    icon  = (int)    FEATURES[idx][6];
        String badge = (String) FEATURES[idx][7];

        ImGui.pushID("card_" + idx);
        ImGui.pushStyleColor(ImGuiCol.ChildBg, r * 0.09f, g * 0.09f, b * 0.09f, 0.65f);
        ImGui.pushStyleColor(ImGuiCol.Border, r, g, b, 0.5f);
        ImGui.pushStyleVar(ImGuiStyleVar.ChildRounding, 12.0f);
        ImGui.pushStyleVar(ImGuiStyleVar.ChildBorderSize, 1.5f);
        ImGui.beginChild("##cardinner_" + idx, cardW, cardH, true);

        ImVec2 origin = ImGui.getCursorScreenPos();
        ImDrawList dl = ImGui.getWindowDrawList();

        float iconCx   = origin.x + cardW * 0.28f;
        float iconCy   = origin.y + cardH * 0.42f;
        float iconSize = Math.min(cardW, cardH) * 0.34f;
        drawFeatureIcon(dl, icon, iconCx, iconCy, iconSize, r, g, b, time + idx);

        ImGui.setCursorPos(cardW * 0.5f, cardH * 0.30f);
        ImGui.pushStyleColor(ImGuiCol.Text, r, g, b, 1.0f);
        ImGui.text(label);
        ImGui.popStyleColor();

        ImGui.setCursorPos(cardW * 0.5f, cardH * 0.52f);
        ImGui.pushStyleColor(ImGuiCol.Text, 0.85f, 0.9f, 1.0f, 1.0f);
        ImGui.text(badge);
        ImGui.popStyleColor();

        // Whole-card invisible click target
        ImGui.setCursorPos(0, 0);
        ImGui.pushStyleColor(ImGuiCol.Button, 0, 0, 0, 0);
        ImGui.pushStyleColor(ImGuiCol.ButtonHovered, r, g, b, 0.12f);
        ImGui.pushStyleColor(ImGuiCol.ButtonActive, r, g, b, 0.22f);
        if (ImGui.button("##click_" + idx, cardW, cardH)) {
            stateManager.setState(AppState.MAIN_GLOBE);
            UIManager ui = UIManager.getInstance();
            ui.setActivePanel(null);
            ui.toggleIssuePanel(panel, layer);
        }
        ImGui.popStyleColor(3);

        ImGui.endChild();
        ImGui.popStyleVar(2);
        ImGui.popStyleColor(2);
        ImGui.popID();
    }

    // =========================================================================
    // ICONS — one small vector glyph per climate system
    // =========================================================================
    private void drawFeatureIcon(ImDrawList dl, int icon, float cx, float cy,
                                  float size, float r, float g, float b, float t) {
        int col    = rgba(r, g, b, 0.95f);
        int colDim = rgba(r, g, b, 0.25f);

        switch (icon) {
            case ICON_THERMOMETER: {
                float stemW = size * 0.22f;
                float x0 = cx - stemW * 0.5f, x1 = cx + stemW * 0.5f;
                float yTop = cy - size * 0.7f, yBulb = cy + size * 0.35f;
                float bulbR = size * 0.34f;
                dl.addRectFilled(x0, yTop, x1, yBulb, colDim, stemW * 0.5f);
                float fillLevel = 0.5f + 0.3f * (float) Math.sin(t * 1.2f);
                float fillY = yBulb - (yBulb - yTop) * fillLevel;
                dl.addRectFilled(x0, fillY, x1, yBulb, col, stemW * 0.5f);
                dl.addCircleFilled(cx, yBulb, bulbR, col);
                break;
            }
            case ICON_TREE: {
                float trunkW = size * 0.18f;
                dl.addRectFilled(cx - trunkW * 0.5f, cy, cx + trunkW * 0.5f, cy + size * 0.5f,
                    rgba(0.4f, 0.25f, 0.1f, 0.9f));
                dl.addTriangleFilled(cx, cy - size * 0.7f,
                    cx - size * 0.55f, cy + size * 0.05f,
                    cx + size * 0.55f, cy + size * 0.05f, col);
                dl.addTriangleFilled(cx, cy - size * 0.35f,
                    cx - size * 0.4f, cy + size * 0.2f,
                    cx + size * 0.4f, cy + size * 0.2f, rgba(r, g, b, 0.7f));
                break;
            }
            case ICON_WAVES: {
                for (int w = 0; w < 3; w++) {
                    float phase = t * (1.2f + w * 0.3f);
                    float wy = cy - size * 0.2f + w * size * 0.32f;
                    float prevX = cx - size * 0.7f;
                    float prevY = wy + (float) Math.sin(phase) * size * 0.12f;
                    for (int i = 1; i <= 20; i++) {
                        float xr = i / 20f;
                        float x = cx - size * 0.7f + xr * size * 1.4f;
                        float y = wy + (float) Math.sin(phase + xr * 6.0f) * size * 0.12f;
                        dl.addLine(prevX, prevY, x, y, rgba(r, g, b, 0.4f + w * 0.2f), 2.0f);
                        prevX = x; prevY = y;
                    }
                }
                break;
            }
            case ICON_LIGHTNING: {
                dl.addTriangleFilled(cx - size * 0.15f, cy - size * 0.7f,
                    cx + size * 0.25f, cy - size * 0.7f,
                    cx - size * 0.05f, cy, col);
                dl.addTriangleFilled(cx - size * 0.05f, cy,
                    cx + size * 0.35f, cy,
                    cx - size * 0.15f, cy + size * 0.7f, col);
                float pulse = 0.4f + 0.4f * (float) Math.abs(Math.sin(t * 3.0f));
                dl.addCircle(cx, cy, size * 0.8f, rgba(r, g, b, pulse * 0.3f), 24, 1.5f);
                break;
            }
            case ICON_SNOWFLAKE: {
                for (int i = 0; i < 6; i++) {
                    float ang = (float) (Math.PI * i / 3.0);
                    float ex = cx + size * 0.6f * (float) Math.cos(ang);
                    float ey = cy + size * 0.6f * (float) Math.sin(ang);
                    dl.addLine(cx, cy, ex, ey, col, 2.0f);
                    float bx = cx + size * 0.35f * (float) Math.cos(ang);
                    float by = cy + size * 0.35f * (float) Math.sin(ang);
                    float pang = ang + (float) (Math.PI / 2);
                    dl.addLine(bx, by,
                        bx + size * 0.15f * (float) Math.cos(pang),
                        by + size * 0.15f * (float) Math.sin(pang), col, 1.5f);
                    dl.addLine(bx, by,
                        bx - size * 0.15f * (float) Math.cos(pang),
                        by - size * 0.15f * (float) Math.sin(pang), col, 1.5f);
                }
                dl.addCircleFilled(cx, cy, size * 0.08f, col);
                break;
            }
            case ICON_BUBBLES: {
                for (int i = 0; i < 5; i++) {
                    float seed = i * 1.7f;
                    float bt = (t * 0.5f + seed) % 2.0f;
                    float bx = cx + ((i % 2 == 0) ? -1 : 1) * size * (0.15f + 0.1f * i);
                    float by = cy + size * 0.6f - bt * size * 0.7f;
                    float br = size * (0.08f + 0.03f * (i % 3));
                    float alpha = 1.0f - (bt / 2.0f);
                    dl.addCircle(bx, by, br, rgba(r, g, b, Math.max(0, alpha)), 12, 1.5f);
                }
                break;
            }
        }
    }

    // =========================================================================
    // BOTTOM BAR — 3 nav actions
    // =========================================================================
    private void renderBottomBar(float winW, float winH) {
        ImGui.setCursorPos(0, winH - BAR_H);
        ImGui.pushStyleColor(ImGuiCol.ChildBg, 0.04f, 0.05f, 0.09f, 0.55f);
        ImGui.beginChild("##bottombar", winW, BAR_H, false);

        float margin = 20, gap = 12;
        float btnW = (winW - margin * 2 - gap * 2) / 3f;
        float btnH = 52;
        float btnY = (BAR_H - btnH) * 0.5f;

        ImGui.setCursorPos(margin, btnY);
        renderNavButton(0, btnW, btnH, "ENTER  GLOBE", 0.2f, 0.65f, 0.35f);

        ImGui.setCursorPos(margin + btnW + gap, btnY);
        renderNavButton(1, btnW, btnH, "TIMELINE", 0.2f, 0.5f, 0.8f);

        ImGui.setCursorPos(margin + (btnW + gap) * 2, btnY);
        renderNavButton(2, btnW, btnH, "SOLUTIONS", 0.8f, 0.55f, 0.15f);


        ImGui.endChild();
        ImGui.popStyleColor();
    }

    private void renderNavButton(int idx, float w, float h, String label,
                                  float r, float g, float b) {
        ImGui.pushID("nav_" + idx);
        ImGui.pushStyleColor(ImGuiCol.Button,        r * 0.3f,  g * 0.3f,  b * 0.3f,  0.9f);
        ImGui.pushStyleColor(ImGuiCol.ButtonHovered, r * 0.55f, g * 0.55f, b * 0.55f, 1.0f);
        ImGui.pushStyleColor(ImGuiCol.ButtonActive,  r,         g,         b,         1.0f);
        ImGui.pushStyleVar(ImGuiStyleVar.FrameRounding, 10.0f);

        boolean clicked = ImGui.button(label, w, h);

        ImGui.popStyleVar();
        ImGui.popStyleColor(3);
        ImGui.popID();

        if (clicked) {
            if (idx == 3) {
                UIManager.getInstance().requestExit();
                return;
            }
            stateManager.setState(AppState.MAIN_GLOBE);
            switch (idx) {
                case 1: stateManager.showTimelineView();  break;
                case 2: stateManager.showSolutionsView(); break;
                default: break;
            }
        }
    }
}
