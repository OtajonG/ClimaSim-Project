package com.climasim.ui.panels;

import com.climasim.data.DataManager;
import com.climasim.data.models.ClimateTopic;
import com.climasim.data.models.CountryCoordinates;
import com.climasim.data.models.CountryEmissions;
import com.climasim.data.models.CountryClimateProfile;
import com.climasim.data.models.SolutionType;
import com.climasim.state.AppState;
import com.climasim.state.StateManager;
import com.climasim.ui.UIManager;
import com.climasim.ui.UILayoutManager;
import com.climasim.ui.ClimateIssueOption;
import com.climasim.visualization.ClimateParticleVisualizer;
import com.climasim.visualization.ClimateParticleVisualizer.DataParticle;

import imgui.ImGui;
import imgui.ImGuiViewport;
import imgui.flag.ImGuiCol;
import imgui.flag.ImGuiStyleVar;
import imgui.flag.ImGuiWindowFlags;

/**
 * LOCATION INSIGHT PANEL
 *
 * Docks beside the 3D globe view (falling back to a floating top-right card
 * if the globe view spans close to the full width) so it stays visible
 * without ever overlapping the globe's own rectangle. Shows whatever
 * particle is currently selected (via ClimateParticleVisualizer.selectParticle,
 * called by both the 3D click handler and ThreeViewPanel's sidebar lists) and
 * connects it to real country context: population (World Bank data, or an
 * extrapolated estimate for future years), country emissions rating if
 * applicable, a "View Solutions" handoff, and a "Support This Cause" handoff
 * that carries context into DonationsPanel.
 *
 * Only genuinely-sourced numbers are shown. Population comes straight from
 * DataManager, CAT rating from CountryEmissions, and "severity" is displayed
 * as the raw value the data pipeline already computed for this particle —
 * there's no invented "people affected" estimate here, because there's no
 * dataset anywhere in this app for exact exposure counts, and a number that
 * merely *looks* precise isn't the same thing as a real one.
 */
public class LocationInsightPanel {

    private final DataManager dataManager;
    private final ClimateParticleVisualizer visualizer;
    private DataParticle pinnedParticle;
    private String cachedProfileKey;
    private CountryClimateProfile cachedProfile;

    public LocationInsightPanel(ClimateParticleVisualizer visualizer) {
        this.dataManager = DataManager.getInstance();
        this.visualizer  = visualizer;
    }

    public void pinParticle(DataParticle particle) { pinnedParticle = particle; }
    public void clearPinnedParticle() { pinnedParticle = null; }
    public boolean hasPinnedParticle() { return pinnedParticle != null; }

    public void render(float threeViewX, float threeViewY, float threeViewW, float threeViewH) {
        if (visualizer == null || threeViewW <= 0.0f || threeViewH < 80.0f) return;
        DataParticle p = pinnedParticle != null ? pinnedParticle : visualizer.getSelectedParticle();

        ImGuiViewport vp = ImGui.getMainViewport();
        float vpY = vp.getWorkPosY();
        float vpH = vp.getWorkSizeY();
        float margin = 16f;

        // Stack below the fixed Climate Issue card (always 50,80,440,265) instead
        // of floating beside ThreeViewPanel — that landed in open space in the
        // middle of the screen, directly over the globe.
        float x = 50f;
        float panelW = 440f;
        float y = 80f + 265f + margin;

        float desiredH = (p == null) ? 130f : 440f;
        float h = Math.min(desiredH, vpY + vpH - y - margin - 60f); // leave room for the Controls bar
        if (h < 100f) return;
        x = threeViewX;
        y = threeViewY;
        panelW = threeViewW;
        h = threeViewH;

        org.joml.Vector3f accent = getCategoryColor(p != null ? p.dataType : null);
        float pulse = 0.85f + 0.15f * (float) Math.sin(ImGui.getTime() * 2.0);

        UIManager.applyPanelBounds(new UILayoutManager.Rect(x, y, panelW, h));
        // everything below this line (style pushes, begin/end, try/finally) is unchanged

        ImGui.pushStyleColor(ImGuiCol.Border, accent.x * pulse, accent.y * pulse, accent.z * pulse, 0.9f);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowRounding, 8f);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowBorderSize, 1.5f);
        ImGui.pushStyleVar(ImGuiStyleVar.WindowPadding, 18f, 16f);
        ImGui.pushStyleVar(ImGuiStyleVar.FrameRounding, 8f);
        ImGui.pushStyleVar(ImGuiStyleVar.ItemSpacing, 8f, 10f);

        // try/finally so every push above is guaranteed exactly one matching
        // pop no matter which path we leave through (Begin() returning
        // false still requires a matching End(), per Dear ImGui's contract).
        try {
            int flags = ImGuiWindowFlags.NoResize | ImGuiWindowFlags.NoCollapse | ImGuiWindowFlags.NoTitleBar;
            if (!ImGui.begin("Location Insight", flags)) {
                return;
            }

            if (ImGui.button("[X] Close Insight")) {
                clearPinnedParticle();
                if (visualizer != null) visualizer.clearSelection();
                return;
            }

            if (p == null) {
                renderEmptyState(accent);
            } else {
                renderParticleDetails(p, accent, panelW);
            }
        } finally {
            ImGui.end();
            ImGui.popStyleVar(5);
            ImGui.popStyleColor(1);
        }
    }

    private void renderEmptyState(org.joml.Vector3f accent) {
        ImGui.pushStyleColor(ImGuiCol.Text, accent.x, accent.y, accent.z, 1f);
        ImGui.text("Location Insight");
        ImGui.popStyleColor();
        ImGui.separator();
        ImGui.spacing();
        ImGui.textColored(0.6f, 0.6f, 0.6f, 1f, "Click a particle or location");
        ImGui.textColored(0.6f, 0.6f, 0.6f, 1f, "to see who and what it represents.");
    }

    private void renderParticleDetails(DataParticle p, org.joml.Vector3f accent, float panelWidth) {
        int year = StateManager.getInstance().getSelectedYear();

        ImGui.pushStyleColor(ImGuiCol.Text, accent.x, accent.y, accent.z, 1f);
        ImGui.text(p.location);
        ImGui.popStyleColor();
        ImGui.textDisabled(formatDataType(p.dataType) + " — " + p.value);
        ImGui.separator();
        ImGui.spacing();

        // Severity — shown exactly as the data pipeline computed it, not
        // multiplied into a population estimate we have no way to back up.
        float severity = Math.max(0f, Math.min(1f, p.severity));
        ImGui.text("Severity");
        ImGui.pushStyleColor(ImGuiCol.PlotHistogram, accent.x, accent.y, accent.z, 1f);
        ImGui.progressBar(severity, -1, 16f, String.format("%.0f%%", severity * 100f));
        ImGui.popStyleColor();
        ImGui.spacing();

        // ── Country + population context (real World Bank-derived data) ───
        CountryClimateProfile profile = profileFor(p, year);
        String iso3 = profile.countryCode();
        String countryName = profile.countryName();

        if (iso3 != null && countryName != null) {
            boolean exact = "Country Emissions".equals(p.dataType);
            ImGui.bulletText((exact ? "Country: " : "Nearest country (approx.): ") + countryName);

            double population = dataManager.getPopulationForYear(iso3, year);
            if (!Double.isNaN(population)) {
                ImGui.bulletText(String.format("Population (%d): %,.0f", year, population));
            }
        } else {
            ImGui.textDisabled("Country context unavailable for this location.");
        }

        // ── Country emissions rating, if this particle IS a country ───────
        if ("Country Emissions".equals(p.dataType) && iso3 != null) {
            CountryEmissions ce = dataManager.getCountryEmissions().values().stream()
                .filter(c -> c.getCountryCode().equalsIgnoreCase(iso3))
                .findFirst().orElse(null);
            if (ce != null) {
                org.joml.Vector3f col = ce.getRatingColor();
                ImGui.pushStyleColor(ImGuiCol.Text, col.x, col.y, col.z, 1.0f);
                ImGui.bulletText("CAT Rating: " + ce.getRating());
                ImGui.popStyleColor();
            }
        }

        ImGui.spacing();
        ImGui.separator();
        ImGui.spacing();
        renderCountryClimateProfile(profile, p);
        ImGui.textWrapped(p.description);

        ImGui.spacing();
        ImGui.pushStyleColor(ImGuiCol.Button, 0.1f, 0.55f, 0.3f, 1.0f);
        ImGui.pushStyleColor(ImGuiCol.ButtonHovered, 0.15f, 0.68f, 0.38f, 1.0f);
        if (ImGui.button("View Solutions", -1, 30)) {
            UIManager.getInstance().showSolutionsForIssue(p.dataType, p.location, resolveIso3(p));
        }
        ImGui.popStyleColor(2);

        ImGui.pushStyleColor(ImGuiCol.Button, 0.6f, 0.35f, 0.05f, 1.0f);
        ImGui.pushStyleColor(ImGuiCol.ButtonHovered, 0.72f, 0.44f, 0.10f, 1.0f);
        if (ImGui.button("Support This Cause", -1, 30)) {
            String context = p.location + " — " + formatDataType(p.dataType);
            SolutionType preferred = mapDataTypeToSolutionType(p.dataType);
            StateManager.getInstance().setDonationContext(context, preferred);
            StateManager.getInstance().setState(AppState.DONATION_VIEW);
        }
        ImGui.popStyleColor(2);
    }

    private String resolveIso3(DataParticle p) {
        if (p == null) return null;
        if ("Country Emissions".equals(p.dataType)) {
            for (CountryEmissions ce : dataManager.getCountryEmissions().values()) {
                if (ce.getCountryName().equalsIgnoreCase(p.location)) return ce.getCountryCode();
            }
        }
        return CountryCoordinates.getInstance().findNearestCountry(p.lat, p.lon);
    }

    private CountryClimateProfile profileFor(DataParticle particle, int year) {
        String key = particle.location + "|" + particle.lat + "|" + particle.lon + "|" + year;
        if (!key.equals(cachedProfileKey)) {
            cachedProfile = dataManager.getCountryClimateProfile(
                particle.location, particle.lat, particle.lon, year);
            cachedProfileKey = key;
        }
        return cachedProfile;
    }

    private void renderCountryClimateProfile(CountryClimateProfile profile, DataParticle particle) {
        ImGui.spacing();
        ImGui.separator();
        if (!ImGui.collapsingHeader("Connected Country & Issue Profile",
                imgui.flag.ImGuiTreeNodeFlags.DefaultOpen)) return;

        ImGui.text(profile.countryName() + (profile.countryCode() == null ? "" : " (" + profile.countryCode() + ")"));
        if (Double.isFinite(profile.emissionsMtCo2e()))
            ImGui.bulletText(String.format(java.util.Locale.ROOT, "CO2e: %.1f Mt (%d)",
                profile.emissionsMtCo2e(), profile.emissionsYear()));
        if (Double.isFinite(profile.perCapitaTonnesCo2e()))
            ImGui.bulletText(String.format(java.util.Locale.ROOT, "Per capita: %.2f tonnes CO2e",
                profile.perCapitaTonnesCo2e()));
        if (Double.isFinite(profile.globalSharePercent()))
            ImGui.bulletText(String.format(java.util.Locale.ROOT,
                "Global share: %.2f%% (CAT country totals)", profile.globalSharePercent()));
        ImGui.bulletText("Emissions trend: " + profile.emissionsTrend());
        ImGui.textDisabled(profile.yearNote());

        for (CountryClimateProfile.ClimateIndicator indicator : profile.indicators()) {
            ImGui.separator();
            ImGui.textWrapped(indicator.issueName() + ": " + indicator.value());
            String dateAndScope = (indicator.dataYear() == null ? "" : "Data year " + indicator.dataYear() + " | ")
                + indicator.scope();
            ImGui.textDisabled(dateAndScope);
            ClimateIssueOption option = ClimateIssueOption.forPanel(indicator.issueKey());
            if (option != null && ImGui.button("View on Globe: " + option.label(),
                    ImGui.getContentRegionAvailX(), 24.0f)) {
                UIManager.getInstance().activateClimateIssue(option.panelName(), option.particleLayer(), particle);
            }
        }
    }

    public static SolutionType mapDataTypeToSolutionType(String dataType) {
        if (dataType == null) return SolutionType.TECHNOLOGY;
        String t = dataType.toLowerCase();
        if (t.contains("temperature") || t.contains("country emissions")) return SolutionType.RENEWABLE_ENERGY;
        // Forest content lives under the combined FALO sector in this dataset,
        // not a standalone "Reforestation" sector — REFORESTATION has 0 solutions
        // (confirmed by the type-count log), CONSERVATION is where it really is.
        if (t.contains("forest") || t.contains("deforestation"))          return SolutionType.CONSERVATION;
        if (t.contains("sea level"))                                     return SolutionType.CONSERVATION;
        if (t.contains("co2"))                                           return SolutionType.CARBON_CAPTURE;
        if (t.contains("ocean"))                                         return SolutionType.CONSERVATION;
        // No dedicated "policy" sector exists in the loaded CAT/Drawdown data —
        // POLICY_CHANGE has 0 solutions. TECHNOLOGY is the largest real bucket
        // and the closest existing match for extreme weather / anything else.
        return SolutionType.TECHNOLOGY;
    }
    public static ClimateTopic mapDataTypeToClimateTopic(String dataType) {
        return DataManager.getInstance().resolveClimateTopic(dataType);
    }

    /** Maps a data type to an accent color used for the title, the border
     *  glow, and the severity bar fill — purely a styling hook, not a new
     *  data source. */
    private org.joml.Vector3f getCategoryColor(String dataType) {
        if (dataType == null) return new org.joml.Vector3f(0.4f, 0.9f, 1.0f); // default cyan
        String t = dataType.toLowerCase();
        if (t.contains("temperature"))       return new org.joml.Vector3f(0.95f, 0.40f, 0.25f); // warm red-orange
        if (t.contains("extreme weather"))   return new org.joml.Vector3f(0.70f, 0.45f, 0.95f); // violet
        if (t.contains("forest") || t.contains("deforestation"))
                                              return new org.joml.Vector3f(0.30f, 0.80f, 0.35f); // green
        if (t.contains("sea level"))         return new org.joml.Vector3f(0.30f, 0.60f, 0.95f); // blue
        if (t.contains("ocean"))             return new org.joml.Vector3f(0.20f, 0.80f, 0.75f); // teal
        if (t.contains("co2"))               return new org.joml.Vector3f(0.65f, 0.68f, 0.75f); // grey-blue
        if (t.contains("country emissions")) return new org.joml.Vector3f(0.95f, 0.72f, 0.20f); // amber
        return new org.joml.Vector3f(0.4f, 0.9f, 1.0f); // default cyan
    }

    private String formatDataType(String dataType) {
        if (dataType == null) return "Unknown";
        if (dataType.startsWith("Extreme Weather")) return "Extreme Weather";
        return dataType;
    }
}
