package com.climasim.ui.panels;

import com.climasim.state.AppState;
import com.climasim.state.StateManager;
import com.climasim.ui.UIManager;

import imgui.ImGui;
import imgui.flag.ImGuiCol;
import imgui.flag.ImGuiCond;
import imgui.flag.ImGuiStyleVar;
import imgui.flag.ImGuiWindowFlags;

/**
 * CLIMASIM Welcome Panel — Mission Control Aesthetic
 * Designed to orient first-time users immediately:
 *   - What is this app (real climate data visualizer)
 *   - What can I explore (6 issue domains)
 *   - How do I get there (direct buttons)
 * Visual language: deep space ops center — dark, precise, data-forward
 */
public class WelcomePanel {

    private final StateManager stateManager;
    private float time = 0.0f;

    // Animated data ticker
    private final String[] tickerFacts = {
        "  Arctic ice has declined 13% per decade since 1979  //  ",
        "  CO2 is now 426 ppm — highest in 3 million years  //  ",
        "  Sea level rising at +4.3 mm/year — accelerating  //  ",
        "  2023 was the hottest year in recorded history  //  ",
        "  Amazon lost 17% of forest cover since 1970  //  ",
        "  Ocean pH dropped 0.1 units — 26% more acidic  //  ",
    };
    private float tickerOffset = 0.0f;
    private int   tickerIndex  = 0;
    private float tickerTimer  = 0.0f;

    // Feature cards — each maps to a panel
    private static final Object[][] FEATURES = {
        // { label, sublabel, r, g, b, panelName, particleLayer }
        { "GLOBAL WARMING",   "Temperature anomalies\n1980 - 2100",      1.0f, 0.35f, 0.1f,  "global_warming",  "temperature" },
        { "DEFORESTATION",    "Forest loss by region\nAmazon to Taiga",  0.2f, 0.75f, 0.2f,  "deforestation",   "forest"      },
        { "SEA LEVEL RISE",   "Coastal cities at risk\nSatellite data",  0.1f, 0.55f, 1.0f,  "sea_level",       "sea_level"   },
        { "EXTREME WEATHER",  "EM-DAT disaster events\n1900 - 2024",     1.0f, 0.55f, 0.0f,  "extreme_weather", "disasters"   },
        { "ARCTIC ICE",       "NSIDC sea ice extent\nSince 1979",        0.4f, 0.85f, 1.0f,  "arctic_ice",      null          },
        { "OCEAN ACID",       "pH decline & CO2\nOcean chemistry",       0.5f, 0.2f,  0.9f,  "ocean_acid",      "co2"         },
    };

    public WelcomePanel(StateManager stateManager) {
        this.stateManager = stateManager;
    }

    public void render(float deltaTime) {
        time        += deltaTime;
        tickerTimer += deltaTime;

        // Advance ticker every 4 seconds
        if (tickerTimer > 4.0f) {
            tickerTimer = 0.0f;
            tickerIndex = (tickerIndex + 1) % tickerFacts.length;
        }

        float vpW = ImGui.getMainViewport().getWorkSizeX();
        float vpH = ImGui.getMainViewport().getWorkSizeY();
        float winW = Math.min(vpW * 0.92f, 1050);
        float winH = Math.min(vpH * 0.90f, 680);

        ImGui.setNextWindowPos(
            ImGui.getMainViewport().getWorkPosX() + vpW * 0.5f - winW * 0.5f,
            ImGui.getMainViewport().getWorkPosY() + vpH * 0.5f - winH * 0.5f,
            ImGuiCond.Always
        );
        ImGui.setNextWindowSize(winW, winH);
        ImGui.setNextWindowBgAlpha(0.97f);

        ImGui.pushStyleVar(ImGuiStyleVar.WindowRounding,  16.0f);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding,   0, 0);
        ImGui.pushStyleVar(ImGuiStyleVar.ItemSpacing,     8, 6);
        ImGui.pushStyleColor(ImGuiCol.WindowBg,  0.03f, 0.04f, 0.08f, 0.97f);
        ImGui.pushStyleColor(ImGuiCol.Border,    0.15f, 0.35f, 0.6f,  0.7f);

        int flags = ImGuiWindowFlags.NoResize    | ImGuiWindowFlags.NoMove |
                    ImGuiWindowFlags.NoCollapse  | ImGuiWindowFlags.NoTitleBar |
                    ImGuiWindowFlags.NoScrollbar;

        if (ImGui.begin("##climasim_welcome", flags)) {
            renderTopBar(winW);
            renderHeroSection(winW);
            renderDataTicker(winW, deltaTime);
            renderFeatureGrid(winW);
            renderBottomBar(winW);
        }
        ImGui.end();

        ImGui.popStyleColor(2);
        ImGui.popStyleVar(3);
    }

    // =========================================================================
    // TOP BAR — system status line
    // =========================================================================
    private void renderTopBar(float winW) {
        ImGui.setCursorPos(0, 0);
        ImGui.pushStyleColor(ImGuiCol.ChildBg, 0.06f, 0.08f, 0.14f, 1.0f);
        ImGui.beginChild("##topbar", winW, 36, false);

        ImGui.setCursorPos(16, 10);
        ImGui.pushStyleColor(ImGuiCol.Text, 0.25f, 0.65f, 1.0f, 1.0f);
        ImGui.text("CLIMASIM  //  CLIMATE ANALYSIS PLATFORM");
        ImGui.popStyleColor();

        ImGui.sameLine(winW - 280);
        ImGui.pushStyleColor(ImGuiCol.Text, 0.3f, 0.9f, 0.4f, 1.0f);
        ImGui.text("● SYSTEM NOMINAL");
        ImGui.popStyleColor();

        ImGui.sameLine(winW - 140);
        ImGui.pushStyleColor(ImGuiCol.Text, 0.5f, 0.55f, 0.65f, 1.0f);
        ImGui.text("DATA: NASA/NOAA/IPCC");
        ImGui.popStyleColor();

        ImGui.endChild();
        ImGui.popStyleColor();
    }

    // =========================================================================
    // HERO SECTION — title + live stats
    // =========================================================================
    private void renderHeroSection(float winW) {
        ImGui.setCursorPos(0, 36);
        ImGui.pushStyleColor(ImGuiCol.ChildBg, 0.03f, 0.04f, 0.08f, 1.0f);
        ImGui.beginChild("##hero", winW, 145, false);

        // Big title
        ImGui.setCursorPos(24, 18);
        ImGui.pushStyleColor(ImGuiCol.Text, 0.9f, 0.92f, 1.0f, 1.0f);
        ImGui.text("EARTH'S CLIMATE");
        ImGui.popStyleColor();

        ImGui.setCursorPos(24, 46);
        float pulseA = 0.7f + 0.3f * (float) Math.sin(time * 1.5f);
        ImGui.pushStyleColor(ImGuiCol.Text, 1.0f, 0.6f, 0.15f, pulseA);
        ImGui.text("REAL DATA  //  1980 TO 2100  //  INTERACTIVE");
        ImGui.popStyleColor();

        ImGui.setCursorPos(24, 72);
        ImGui.pushStyleColor(ImGuiCol.Text, 0.45f, 0.55f, 0.75f, 1.0f);
        ImGui.text("Explore 6 climate systems with real satellite data,");
        ImGui.setCursorPos(24, 90);
        ImGui.text("ML projections, and geographic particle visualization.");
        ImGui.popStyleColor();

        // Live stat pills — 4 key numbers
        float[][] statColors = {
            {1.0f, 0.4f, 0.1f},
            {0.3f, 0.8f, 1.0f},
            {0.2f, 0.9f, 0.3f},
            {1.0f, 0.75f, 0.1f},
        };
        String[][] stats = {
            {"+1.2°C", "since 1980"},
            {"426 ppm", "CO2 level"},
            {"-13%/dec", "Arctic ice"},
            {"+101mm", "sea level"},
        };

        float pillW = 130;
        float pillX = winW - (pillW * 4 + 30);

        for (int i = 0; i < 4; i++) {
            float px = pillX + i * (pillW + 6);
            ImGui.setCursorPos(px, 16);
            ImGui.pushStyleColor(ImGuiCol.ChildBg,
                statColors[i][0] * 0.12f,
                statColors[i][1] * 0.12f,
                statColors[i][2] * 0.12f, 1.0f);
            ImGui.pushStyleVar(ImGuiStyleVar.ChildRounding, 8.0f);
            ImGui.pushID("stat_" + i);
            ImGui.beginChild("##stat", pillW, 78, true);

            ImGui.setCursorPos(8, 8);
            ImGui.pushStyleColor(ImGuiCol.Text,
                statColors[i][0], statColors[i][1], statColors[i][2], 1.0f);
            ImGui.text(stats[i][0]);
            ImGui.popStyleColor();

            ImGui.setCursorPos(8, 34);
            ImGui.pushStyleColor(ImGuiCol.Text, 0.55f, 0.6f, 0.75f, 1.0f);
            ImGui.text(stats[i][1]);
            ImGui.popStyleColor();

            // Animated accent bar
            float barFill = 0.4f + 0.3f * (float) Math.sin(time * 1.2f + i * 0.8f);
            ImGui.setCursorPos(8, 56);
            ImGui.pushStyleColor(ImGuiCol.PlotHistogram,
                statColors[i][0], statColors[i][1], statColors[i][2], 0.8f);
            ImGui.pushStyleColor(ImGuiCol.FrameBg, 0.1f, 0.1f, 0.15f, 1.0f);
            ImGui.progressBar(barFill, pillW - 16, 8, "");
            ImGui.popStyleColor(2);

            ImGui.endChild();
            ImGui.popID();
            ImGui.popStyleVar();
            ImGui.popStyleColor();
        }

        ImGui.endChild();
        ImGui.popStyleColor();
    }

    // =========================================================================
    // DATA TICKER — scrolling real fact
    // =========================================================================
    private void renderDataTicker(float winW, float deltaTime) {
        ImGui.setCursorPos(0, 181);
        ImGui.pushStyleColor(ImGuiCol.ChildBg, 0.08f, 0.1f, 0.18f, 1.0f);
        ImGui.beginChild("##ticker", winW, 26, false);

        ImGui.setCursorPos(12, 5);
        ImGui.pushStyleColor(ImGuiCol.Text, 0.25f, 0.65f, 1.0f, 1.0f);
        ImGui.text("LIVE FACT");
        ImGui.popStyleColor();

        ImGui.sameLine(100);
        float factAlpha = 0.6f + 0.4f * (float) Math.abs(Math.sin(tickerTimer * 0.8f));
        ImGui.pushStyleColor(ImGuiCol.Text, 0.85f, 0.9f, 1.0f, factAlpha);
        ImGui.text(tickerFacts[tickerIndex]);
        ImGui.popStyleColor();

        ImGui.endChild();
        ImGui.popStyleColor();
    }

    // =========================================================================
    // FEATURE GRID — 6 climate issue cards, each clickable
    // =========================================================================
    private void renderFeatureGrid(float winW) {
        ImGui.setCursorPos(0, 207);
        ImGui.pushStyleColor(ImGuiCol.ChildBg, 0.03f, 0.04f, 0.08f, 1.0f);
        ImGui.beginChild("##grid_outer", winW, 370, false);

        ImGui.setCursorPos(16, 8);
        ImGui.pushStyleColor(ImGuiCol.Text, 0.4f, 0.5f, 0.7f, 1.0f);
        ImGui.text("SELECT A CLIMATE SYSTEM TO EXPLORE:");
        ImGui.popStyleColor();

        float cardW = (winW - 48) / 3f;
        float cardH = 148;
        float padX  = 16;
        float padY  = 30;

        for (int i = 0; i < FEATURES.length; i++) {
            int   col  = i % 3;
            int   row  = i / 3;
            float cx   = padX + col * (cardW + 8);
            float cy   = padY + row * (cardH + 8);

            ImGui.setCursorPos(cx, cy);
            renderFeatureCard(i, cardW, cardH);
        }

        ImGui.endChild();
        ImGui.popStyleColor();
    }

    private void renderFeatureCard(int idx, float cardW, float cardH) {
        String label       = (String)  FEATURES[idx][0];
        String sublabel    = (String)  FEATURES[idx][1];
        float  r           = (float)   FEATURES[idx][2];
        float  g           = (float)   FEATURES[idx][3];
        float  b           = (float)   FEATURES[idx][4];
        String panelName   = (String)  FEATURES[idx][5];
        String particleLayer = (String)FEATURES[idx][6];

        // Pulse the border on hover via animated alpha
        float pulse = 0.5f + 0.3f * (float) Math.sin(time * 1.8f + idx * 1.1f);

        ImGui.pushID("fc_" + idx);
        ImGui.pushStyleColor(ImGuiCol.ChildBg, r * 0.08f, g * 0.08f, b * 0.08f, 1.0f);
        ImGui.pushStyleVar(ImGuiStyleVar.ChildRounding, 10.0f);
        ImGui.beginChild("##card_" + idx, cardW, cardH, true);

        // Color accent bar at top
        ImGui.setCursorPos(0, 0);
        ImGui.pushStyleColor(ImGuiCol.ChildBg, r, g, b, 0.85f);
        ImGui.pushStyleVar(ImGuiStyleVar.ChildRounding, 0.0f);
        ImGui.beginChild("##accent_" + idx, cardW, 5, false);
        ImGui.endChild();
        ImGui.popStyleVar();
        ImGui.popStyleColor();

        // Label
        ImGui.setCursorPos(12, 14);
        ImGui.pushStyleColor(ImGuiCol.Text, r, g, b, 1.0f);
        ImGui.text(label);
        ImGui.popStyleColor();

        // Sublabel
        ImGui.setCursorPos(12, 36);
        ImGui.pushStyleColor(ImGuiCol.Text, 0.55f, 0.6f, 0.75f, 1.0f);
        ImGui.textWrapped(sublabel);
        ImGui.popStyleColor();

        // Visual indicator — animated severity bar
        ImGui.setCursorPos(12, 85);
        ImGui.pushStyleColor(ImGuiCol.Text, 0.35f, 0.4f, 0.55f, 1.0f);
        ImGui.text("DATA COVERAGE");
        ImGui.popStyleColor();

        ImGui.setCursorPos(12, 100);
        float fill = 0.65f + 0.2f * (float) Math.sin(time * 1.0f + idx * 0.6f);
        ImGui.pushStyleColor(ImGuiCol.PlotHistogram, r, g, b, 0.9f);
        ImGui.pushStyleColor(ImGuiCol.FrameBg, 0.08f, 0.08f, 0.12f, 1.0f);
        ImGui.progressBar(fill, cardW - 24, 6, "");
        ImGui.popStyleColor(2);

        // Launch button
        ImGui.setCursorPos(12, 114);
        ImGui.pushStyleColor(ImGuiCol.Button,        r * 0.25f, g * 0.25f, b * 0.25f, 0.9f);
        ImGui.pushStyleColor(ImGuiCol.ButtonHovered, r * 0.5f,  g * 0.5f,  b * 0.5f,  1.0f);
        ImGui.pushStyleColor(ImGuiCol.ButtonActive,  r,         g,         b,          1.0f);
        ImGui.pushStyleVar(ImGuiStyleVar.FrameRounding, 6.0f);

        if (ImGui.button("EXPLORE  →", cardW - 24, 26)) {
            stateManager.setState(AppState.MAIN_GLOBE);
            UIManager ui = UIManager.getInstance();
            // Close whatever is open first
            ui.setActivePanel(null);
            // Open the target panel directly
            ui.toggleIssuePanel(panelName, particleLayer);
        }

        ImGui.popStyleVar();
        ImGui.popStyleColor(3);

        ImGui.endChild();
        ImGui.popStyleVar();
        ImGui.popStyleColor();
        ImGui.popID();
    }

    // =========================================================================
    // BOTTOM BAR — main entry + credits
    // =========================================================================
    private void renderBottomBar(float winW) {
        ImGui.setCursorPos(0, 577);
        ImGui.pushStyleColor(ImGuiCol.ChildBg, 0.05f, 0.06f, 0.1f, 1.0f);
        ImGui.beginChild("##bottombar", winW, 103, false);

        // Big ENTER button
        float btnW = 220;
        float btnH = 42;
        ImGui.setCursorPos(16, 14);

        float pulse = 0.8f + 0.2f * (float) Math.sin(time * 2.0f);
        ImGui.pushStyleColor(ImGuiCol.Button,        0.15f, 0.5f,  0.25f, pulse);
        ImGui.pushStyleColor(ImGuiCol.ButtonHovered, 0.2f,  0.65f, 0.35f, 1.0f);
        ImGui.pushStyleColor(ImGuiCol.ButtonActive,  0.3f,  0.8f,  0.45f, 1.0f);
        ImGui.pushStyleVar(ImGuiStyleVar.FrameRounding, 10.0f);

        if (ImGui.button("ENTER GLOBE  →", btnW, btnH)) {
            stateManager.setState(AppState.MAIN_GLOBE);
        }
        ImGui.popStyleColor(3);
        ImGui.popStyleVar();

        // Timeline button
        ImGui.setCursorPos(btnW + 28, 14);
        ImGui.pushStyleColor(ImGuiCol.Button,        0.1f, 0.25f, 0.45f, 0.9f);
        ImGui.pushStyleColor(ImGuiCol.ButtonHovered, 0.15f, 0.35f, 0.6f, 1.0f);
        ImGui.pushStyleVar(ImGuiStyleVar.FrameRounding, 10.0f);
        if (ImGui.button("TIMELINE  1980→2100", btnW, btnH)) {
            stateManager.setState(AppState.MAIN_GLOBE);
            stateManager.showTimelineView();
        }
        ImGui.popStyleColor(2);
        ImGui.popStyleVar();

        // Solutions button
        ImGui.setCursorPos(btnW * 2 + 40, 14);
        ImGui.pushStyleColor(ImGuiCol.Button,        0.3f, 0.2f, 0.05f, 0.9f);
        ImGui.pushStyleColor(ImGuiCol.ButtonHovered, 0.45f, 0.3f, 0.08f, 1.0f);
        ImGui.pushStyleVar(ImGuiStyleVar.FrameRounding, 10.0f);
        if (ImGui.button("CLIMATE SOLUTIONS", btnW, btnH)) {
            stateManager.setState(AppState.MAIN_GLOBE);
            stateManager.showSolutionsView();
        }
        ImGui.popStyleColor(2);
        ImGui.popStyleVar();

        // Credits line
        ImGui.setCursorPos(16, 66);
        ImGui.pushStyleColor(ImGuiCol.Text, 0.25f, 0.3f, 0.45f, 1.0f);
        ImGui.text("DATA SOURCES: NASA GISTEMP  //  NOAA Mauna Loa  //  NSIDC  //  EM-DAT  //  FAO  //  IPCC AR6 CMIP6");
        ImGui.popStyleColor();

        ImGui.endChild();
        ImGui.popStyleColor();
    }
}