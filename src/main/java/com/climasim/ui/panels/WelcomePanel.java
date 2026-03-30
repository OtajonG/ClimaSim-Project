package com.climasim.ui.panels;

import com.climasim.state.AppState;
import com.climasim.state.StateManager;

import imgui.ImGui;
import imgui.flag.ImGuiCol;
import imgui.flag.ImGuiStyleVar;
import imgui.flag.ImGuiWindowFlags;

/**
 * Premium Welcome Panel - Modern, animated, immersive climate visualization intro
 */
public class WelcomePanel {
    private StateManager stateManager;
    private float animationTime = 0.0f;
    private float pulseScale = 1.0f;
    private float pulseDirection = 1.0f;
    private int selectedTab = 0;
    private final String[] tabs = {"🌍 Overview", "📊 Features", "🌱 Impact", "💡 Action"};
    
    // Data statistics for visual impact
    private final String[] stats = {
        "+1.5°C", "Global Warming",
        "420 ppm", "CO₂ Levels", 
        "1500+", "Species at Risk",
        "30 cm", "Sea Level Rise (since 1993)"
    };

    public WelcomePanel(StateManager stateManager) {
        this.stateManager = stateManager;
    }

    public void render(float deltaTime) {
        animationTime += deltaTime;
        
        // Pulsing animation
        pulseScale += pulseDirection * deltaTime * 1.5f;
        if (pulseScale > 1.2f) { pulseScale = 1.2f; pulseDirection = -1.0f; }
        if (pulseScale < 0.8f) { pulseScale = 0.8f; pulseDirection = 1.0f; }
        
        // Center window with gradient background
        float windowWidth = 950;
        float windowHeight = 620;
        
        ImGui.setNextWindowPos(
            ImGui.getMainViewport().getWorkPosX() + (ImGui.getMainViewport().getWorkSizeX() * 0.5f) - windowWidth * 0.5f,
            ImGui.getMainViewport().getWorkPosY() + (ImGui.getMainViewport().getWorkSizeY() * 0.5f) - windowHeight * 0.5f,
            imgui.flag.ImGuiCond.Always
        );
        ImGui.setNextWindowSize(windowWidth, windowHeight);
        
        ImGui.pushStyleVar(ImGuiStyleVar.WindowRounding, 25.0f);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 20, 20);
        
        // Dark gradient background
        ImGui.pushStyleColor(ImGuiCol.WindowBg, 0.05f, 0.05f, 0.12f, 0.98f);
        ImGui.pushStyleColor(ImGuiCol.Border, 0.3f, 0.5f, 0.8f, 0.5f);
        
        if (ImGui.begin("##welcome_window",
                ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoMove | ImGuiWindowFlags.NoCollapse | ImGuiWindowFlags.NoTitleBar)) {
            
            // ==================== TOP DECORATION ====================
            ImGui.pushStyleColor(ImGuiCol.Text, 0.4f, 0.8f, 1.0f, 1.0f);
            ImGui.text("✦ CLIMASIM ✦");
            ImGui.popStyleColor();
            ImGui.separator();
            
            // ==================== ANIMATED TITLE ====================
            ImGui.spacing();
            ImGui.pushStyleColor(ImGuiCol.Text,
                0.3f + 0.3f * (float) Math.sin(animationTime * 1.5),
                0.5f + 0.4f * (float) Math.sin(animationTime * 1.2),
                0.9f, 1.0f);
            
            ImGui.setCursorPosX((ImGui.getWindowWidth() - 400) * 0.5f);
            ImGui.pushFont(ImGui.getFont()); // Would need larger font if available
            ImGui.text("🌍 CLIMATE SIMULATOR 2050");
            ImGui.popFont();
            ImGui.popStyleColor();
            
            ImGui.setCursorPosX((ImGui.getWindowWidth() - 280) * 0.5f);
            ImGui.textColored(0.7f, 0.7f, 0.9f, 0.9f, "Visualizing Earth's Climate Future");
            
            ImGui.spacing();
            ImGui.spacing();
            
            // ==================== STATS DASHBOARD ====================
            ImGui.pushStyleColor(ImGuiCol.Text, 0.9f, 0.9f, 1.0f, 1.0f);
            ImGui.text("📊 REAL-TIME CLIMATE INDICATORS");
            ImGui.popStyleColor();
            ImGui.separator();
            ImGui.spacing();
            
            // Animated stats cards
            for (int i = 0; i < stats.length; i += 2) {
                ImGui.pushID("stat_" + i);
                
                float cardWidth = (ImGui.getWindowWidth() - 40) / 4;
                float startX = ImGui.getCursorPosX();
                
                ImGui.pushStyleColor(ImGuiCol.ChildBg, 0.1f, 0.12f, 0.18f, 0.9f);
                ImGui.pushStyleVar(ImGuiStyleVar.ChildRounding, 12.0f);
                
                ImGui.beginChild("stat_card", cardWidth - 5, 85, true);
                
                // Pulsing effect for first stat
                float alpha = (i == 0) ? 0.7f + 0.3f * (float) Math.sin(animationTime * 3) : 1.0f;
                ImGui.textColored(1.0f, 0.6f, 0.2f, alpha, stats[i]);
                ImGui.setCursorPosY(ImGui.getCursorPosY() + 5);
                ImGui.textColored(0.7f, 0.8f, 1.0f, 0.9f, stats[i + 1]);
                
                ImGui.endChild();
                ImGui.popStyleVar();
                ImGui.popStyleColor();
                
                ImGui.sameLine(startX + cardWidth);
                ImGui.popID();
            }
            
            ImGui.spacing();
            ImGui.spacing();
            
            // ==================== TAB BAR ====================
            ImGui.pushStyleVar(ImGuiStyleVar.ItemSpacing, 8, 8);
            
            float tabWidth = (ImGui.getWindowWidth() - 40) / tabs.length;
            for (int i = 0; i < tabs.length; i++) {
                ImGui.pushID("tab_" + i);
                
                // Tab styling
                if (selectedTab == i) {
                    ImGui.pushStyleColor(ImGuiCol.Button, 0.2f, 0.5f, 0.8f, 1.0f);
                    ImGui.pushStyleColor(ImGuiCol.ButtonHovered, 0.25f, 0.55f, 0.85f, 1.0f);
                    ImGui.pushStyleColor(ImGuiCol.ButtonActive, 0.15f, 0.45f, 0.75f, 1.0f);
                } else {
                    ImGui.pushStyleColor(ImGuiCol.Button, 0.12f, 0.15f, 0.22f, 0.9f);
                    ImGui.pushStyleColor(ImGuiCol.ButtonHovered, 0.18f, 0.22f, 0.32f, 1.0f);
                    ImGui.pushStyleColor(ImGuiCol.ButtonActive, 0.08f, 0.12f, 0.18f, 1.0f);
                }
                
                if (ImGui.button(tabs[i], tabWidth - 5, 40)) {
                    selectedTab = i;
                }
                
                ImGui.popStyleColor(3);
                ImGui.sameLine();
                ImGui.popID();
            }
            
            ImGui.popStyleVar();
            ImGui.spacing();
            ImGui.spacing();
            
            // ==================== TAB CONTENT ====================
            ImGui.pushStyleColor(ImGuiCol.ChildBg, 0.06f, 0.07f, 0.12f, 0.95f);
            ImGui.pushStyleVar(ImGuiStyleVar.ChildRounding, 15.0f);
            ImGui.beginChild("content_area", ImGui.getWindowWidth() - 40, 250, true);
            
            switch (selectedTab) {
                case 0:
                    renderOverview();
                    break;
                case 1:
                    renderFeatures();
                    break;
                case 2:
                    renderImpact();
                    break;
                case 3:
                    renderAction();
                    break;
            }
            
            ImGui.endChild();
            ImGui.popStyleVar();
            ImGui.popStyleColor();
            
            ImGui.spacing();
            ImGui.separator();
            ImGui.spacing();
            
            // ==================== ACTION BUTTONS ====================
            float buttonWidth = 220;
            float buttonSpacing = 20;
            float totalWidth = buttonWidth * 2 + buttonSpacing;
            ImGui.setCursorPosX((ImGui.getWindowWidth() - totalWidth) * 0.5f);
            
            // Explore Button with pulse animation
            ImGui.pushStyleColor(ImGuiCol.Button, 0.2f, 0.7f, 0.3f, 0.9f * pulseScale);
            ImGui.pushStyleColor(ImGuiCol.ButtonHovered, 0.3f, 0.8f, 0.4f, 1.0f);
            ImGui.pushStyleColor(ImGuiCol.ButtonActive, 0.1f, 0.6f, 0.2f, 1.0f);
            ImGui.pushStyleVar(ImGuiStyleVar.FrameRounding, 25.0f);
            
            if (ImGui.button("🚀 EXPLORE CLIMATE DATA", buttonWidth, 50)) {
                stateManager.setState(AppState.MAIN_GLOBE);
            }
            
            ImGui.popStyleVar();
            ImGui.popStyleColor(3);
            
            ImGui.sameLine(0, buttonSpacing);
            
            // Settings Button
            ImGui.pushStyleColor(ImGuiCol.Button, 0.25f, 0.3f, 0.45f, 0.9f);
            ImGui.pushStyleColor(ImGuiCol.ButtonHovered, 0.35f, 0.4f, 0.55f, 1.0f);
            ImGui.pushStyleColor(ImGuiCol.ButtonActive, 0.15f, 0.2f, 0.35f, 1.0f);
            ImGui.pushStyleVar(ImGuiStyleVar.FrameRounding, 25.0f);
            
            if (ImGui.button("⚙️ SETTINGS", buttonWidth, 50)) {
                stateManager.setState(AppState.SETTINGS);
            }
            
            ImGui.popStyleVar();
            ImGui.popStyleColor(3);
            
            ImGui.spacing();
            ImGui.spacing();
            
            // Footer
            ImGui.textColored(0.5f, 0.5f, 0.6f, 1.0f, "Data Sources: NASA, NOAA, IPCC, Project Drawdown");
        }
        ImGui.end();
        
        ImGui.popStyleColor(2);
        ImGui.popStyleVar(2);
    }
    
    private void renderOverview() {
        ImGui.textColored(0.4f, 0.9f, 1.0f, 1.0f, "🌍 Welcome to ClimaSim");
        ImGui.separator();
        ImGui.spacing();
        
        ImGui.textWrapped("ClimaSim is an interactive 3D climate visualization platform that brings real climate data to life. "
            + "Explore how our planet is changing from 1980 to 2050 using actual NASA, NOAA, and IPCC data.");
        
        ImGui.spacing();
        ImGui.text("🎯 Mission:");
        ImGui.textWrapped("  • Educate about climate change through immersive visualization");
        ImGui.textWrapped("  • Show real data from authoritative scientific sources");
        ImGui.textWrapped("  • Inspire action through understanding and solutions");
        
        ImGui.spacing();
        ImGui.text("📅 Timeline: 1980 → 2024 → 2050");
        ImGui.progressBar(0.45f, 300, 20);
        ImGui.textColored(0.8f, 0.8f, 0.8f, 0.8f, "Historical │ Current │ Projected");
    }
    
    private void renderFeatures() {
        ImGui.textColored(0.4f, 0.9f, 1.0f, 1.0f, "✨ Key Features");
        ImGui.separator();
        ImGui.spacing();
        
        ImGui.text("🌡️ 3D Global Globe");
        ImGui.textWrapped("  Rotate, zoom, and explore Earth in real-time 3D with realistic textures.");
        
        ImGui.spacing();
        ImGui.text("🔥 Temperature Heat Map");
        ImGui.textWrapped("  See warming patterns across regions with color-coded particles.");
        
        ImGui.spacing();
        ImGui.text("🌊 Climate Indicators");
        ImGui.textWrapped("  Track CO₂, sea level rise, Arctic ice extent, and ocean pH over time.");
        
        ImGui.spacing();
        ImGui.text("🌳 Deforestation & Weather");
        ImGui.textWrapped("  Visualize forest loss and extreme weather events globally.");
        
        ImGui.spacing();
        ImGui.text("💡 Solutions Explorer");
        ImGui.textWrapped("  Discover 100+ real climate solutions from Project Drawdown.");
        
        ImGui.spacing();
        ImGui.text("💰 Micro-Donations");
        ImGui.textWrapped("  Support real climate initiatives directly from the app.");
    }
    
    private void renderImpact() {
        ImGui.textColored(0.4f, 0.9f, 1.0f, 1.0f, "🌱 Real-World Impact");
        ImGui.separator();
        ImGui.spacing();
        
        ImGui.textWrapped("Based on real data from authoritative sources, you'll experience:");
        
        ImGui.spacing();
        ImGui.text("📈 Since 1980:");
        ImGui.bulletText("Global temperature +1.2°C (NASA GISTEMP)");
        ImGui.bulletText("CO₂ levels from 339 → 426 ppm (NOAA Mauna Loa)");
        ImGui.bulletText("Arctic ice loss: 40% reduction (NSIDC)");
        ImGui.bulletText("Sea level rise: 100+ mm (NASA)");
        
        ImGui.spacing();
        ImGui.text("🔮 Projections to 2050:");
        ImGui.bulletText("Temperature: +1.5°C to +2.5°C (IPCC)");
        ImGui.bulletText("CO₂: 450-500 ppm");
        ImGui.bulletText("Ocean pH: Below 7.9");
        
        ImGui.spacing();
        ImGui.textColored(1.0f, 0.7f, 0.3f, 1.0f, "⚠️ Action is urgent, but solutions exist!");
    }
    
    private void renderAction() {
        ImGui.textColored(0.4f, 0.9f, 1.0f, 1.0f, "💡 Take Action");
        ImGui.separator();
        ImGui.spacing();
        
        ImGui.text("🌍 What You Can Do Today:");
        ImGui.spacing();
        
        ImGui.bulletText("🌱 Support reforestation projects");
        ImGui.bulletText("⚡ Switch to renewable energy");
        ImGui.bulletText("🚲 Use sustainable transportation");
        ImGui.bulletText("🥩 Reduce meat consumption");
        ImGui.bulletText("🗳️ Vote for climate-conscious policies");
        ImGui.bulletText("📢 Share climate knowledge");
        
        ImGui.spacing();
        ImGui.separator();
        ImGui.spacing();
        
        ImGui.text("💰 Donate to Verified Climate Projects:");
        ImGui.textColored(0.6f, 0.9f, 0.6f, 1.0f, "  • Amazon Rainforest Conservation");
        ImGui.textColored(0.6f, 0.9f, 0.6f, 1.0f, "  • Solar Energy Expansion");
        ImGui.textColored(0.6f, 0.9f, 0.6f, 1.0f, "  • Reforestation Initiatives");
        ImGui.textColored(0.6f, 0.9f, 0.6f, 1.0f, "  • Carbon Capture Technology");
        
        ImGui.spacing();
        ImGui.textColored(0.8f, 0.8f, 0.4f, 1.0f, "💡 Every action matters. Start today!");
    }
}