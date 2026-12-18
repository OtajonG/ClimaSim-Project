package com.climasim.state;

import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashSet;
import java.util.Collection;
import java.util.Set;

import com.climasim.data.models.ClimateIssue;
import com.climasim.data.models.ClimateTopic;
import com.climasim.data.models.Solution;
import com.climasim.data.models.SolutionType;
import com.climasim.data.models.SubIssue;
import com.climasim.ml.ClimateForecastEngine;

/**
 * Manages the application's current state and context (e.g., selected year).
 *
 * FIX (Bug 2): Added blackHoleActive flag + enableBlackHole() / isBlackHoleActive()
 * so Application.syncRendererStates() can distinguish "black hole journey active"
 * from "celestial objects disabled", and therefore NOT reset Earth to origin when
 * the user opens the Black Hole panel.
 */
public class StateManager {

    private static StateManager instance;

    private AppState currentState;
    private AppViewMode activeViewMode = AppViewMode.WELCOME;

    // --- Application Context Data ---
    private int selectedYear = 2024;
    private ClimateIssue selectedIssue;
    private SubIssue selectedSubIssue;
    private Solution selectedSolution;
    private ClimateForecastEngine.Scenario forecastScenario = ClimateForecastEngine.Scenario.SSP245;
    private final Set<String> activeMitigationSolutions = new LinkedHashSet<>();
    private long forecastConfigurationRevision;

    // Visualization flags
    private boolean temperatureVisualizationActive = false;
    private boolean celestialObjectsActive         = false;
    private boolean satellitePollutionActive        = false;
    private boolean cloudsVisualizationActive       = false;
    private boolean polarIceActive                  = false;
    // Bug 2: black hole flag — independent of celestialObjectsActive
    private boolean blackHoleActive                 = false;

    // Bug 5: double-init guard
    // Bug 5: double-init guard
    private boolean initialized = false;
    public void setDonationContext(String context, com.climasim.data.models.SolutionType preferredType) {
        this.selectedDonationContext = context;
        this.preferredDonationType   = preferredType;
    }
    public String getSelectedDonationContext() { return selectedDonationContext; }
    public com.climasim.data.models.SolutionType getPreferredDonationType() { return preferredDonationType; }
    // Donation-context handoff — set by LocationInsightPanel's "Support This
    // Cause" button, read once by DonationsPanel to preselect a matching
    // project and show what the person is actually supporting.
    private String selectedDonationContext = null;
    private com.climasim.data.models.SolutionType preferredDonationType = null;

    private List<YearChangeListener> yearChangeListeners = new ArrayList<>();

    private StateManager() {}

    public static StateManager getInstance() {
        if (instance == null) instance = new StateManager();
        return instance;
    }

    public void initialize() {
        // Bug 5 guard — prevent double-initialization from ClimaSimApp + Application
        if (initialized) {
            System.out.println(" StateManager already initialized — skipping");
            return;
        }
        initialized = true;
        this.currentState = AppState.WELCOME;
        System.out.println(" StateManager initialized, starting in WELCOME state.");
    }

    // --- State Management ---

    public AppState getCurrentState() { return currentState; }

    public AppViewMode getActiveViewMode() { return activeViewMode; }

    public void setActiveViewMode(AppViewMode mode) {
        if (mode != null) activeViewMode = mode;
    }

    public void setState(AppState newState) {
        if (this.currentState != newState) {
            AppState oldState = this.currentState;
            this.currentState = newState;
            if (newState == AppState.WELCOME) activeViewMode = AppViewMode.WELCOME;
            else if (activeViewMode == AppViewMode.WELCOME
                    && newState != AppState.LOADING && newState != AppState.ERROR)
                activeViewMode = AppViewMode.GLOBE;
            System.out.println("State transition: " + oldState + " -> " + newState);
            if (newState == AppState.MAIN_GLOBE || newState == AppState.MAIN_VIEW)
                this.selectedIssue = null;
        }
    }

    // --- Convenience State Transition Methods ---

    public void startMainGlobe()         { setState(AppState.MAIN_GLOBE); }
    public void startMainView()          { setState(AppState.MAIN_VIEW); }
    public void showIssueSelection()     { setState(AppState.ISSUE_SELECTION); }
    public void showIssueDeepDive()      { setState(AppState.ISSUE_DEEP_DIVE); }
    public void showTimelineView()       { setState(AppState.TIMELINE_VIEW); }
    public void showTimelineSimulation() { setState(AppState.TIMELINE_SIMULATION); }
    public void showSolutionsView()      { setState(AppState.SOLUTIONS_VIEW); }
    public void showDataVisualization()  { setState(AppState.DATA_VISUALIZATION); }
    public void showImpactVisualization(){ setState(AppState.IMPACT_VISUALIZATION); }
    public void showDonationView()       { setState(AppState.DONATION_VIEW); }
    public void showDonations()          { setState(AppState.DONATION_VIEW); }
    public void showSettings()           { setState(AppState.SETTINGS); }

    public void returnToWelcome() {
        activeViewMode = AppViewMode.WELCOME;
        this.selectedIssue    = null;
        this.selectedSubIssue = null;
        this.selectedSolution = null;
        setState(AppState.WELCOME);
    }

    // --- Getters ---

    public int          getSelectedYear()     { return selectedYear; }
    public ClimateIssue getSelectedIssue()    { return selectedIssue; }
    public SubIssue     getSelectedSubIssue() { return selectedSubIssue; }
    public Solution     getSelectedSolution() { return selectedSolution; }
    public ClimateForecastEngine.Scenario getForecastScenario() { return forecastScenario; }
    public void setForecastScenario(ClimateForecastEngine.Scenario scenario) {
        if (scenario != null && scenario != this.forecastScenario) {
            this.forecastScenario = scenario;
            forecastConfigurationRevision++;
        }
    }
    public long getForecastConfigurationRevision() { return forecastConfigurationRevision; }
    public Set<String> getActiveMitigationSolutions() { return Set.copyOf(activeMitigationSolutions); }
    public boolean isMitigationSolutionActive(String name) { return activeMitigationSolutions.contains(name); }
    public void toggleMitigationSolution(String name) {
        if (name == null || name.isBlank()) return;
        if (!activeMitigationSolutions.remove(name)) activeMitigationSolutions.add(name);
        forecastConfigurationRevision++;
    }
    public void setActiveMitigationSolutions(Collection<String> names) {
        activeMitigationSolutions.clear();
        if (names != null) names.stream().filter(n -> n != null && !n.isBlank()).forEach(activeMitigationSolutions::add);
        forecastConfigurationRevision++;
    }
    public void resetMitigationSolutions() {
        if (!activeMitigationSolutions.isEmpty()) {
            activeMitigationSolutions.clear();
            forecastConfigurationRevision++;
        }
    }
    public boolean      hasYearSelected()     { return this.selectedYear != 0; }
    public boolean      hasIssueSelected()    { return this.selectedIssue != null; }
    public boolean      hasSubIssueSelected() { return this.selectedSubIssue != null; }
    public boolean      hasSolutionSelected() { return this.selectedSolution != null; }
    private SolutionType solutionsFilterType = null;
    private String solutionsFilterLocation = null;
    private boolean solutionsBrowseAll = false;

    private ClimateTopic solutionsFilterTopic = null;

    public void setSolutionsContext(String location, String countryCode,
                                    ClimateTopic topic, SolutionType type) {
        this.solutionsFilterLocation = location;
        this.solutionsFilterCountryCode = countryCode;
        this.solutionsFilterTopic = topic;
        this.solutionsFilterType = type;
        this.solutionsBrowseAll = false;
    }
    public ClimateTopic getSolutionsFilterTopic() { return solutionsFilterTopic; }

    public void clearSolutionsFilter() {
        solutionsFilterType = null;
        solutionsFilterLocation = null;
        solutionsFilterCountryCode = null;
        solutionsFilterTopic = null;
        solutionsBrowseAll = false;
    }
    public void setSolutionsBrowseAll(boolean v) { this.solutionsBrowseAll = v; }
    public boolean isSolutionsBrowseAll()        { return solutionsBrowseAll; }

    private String solutionsFilterCountryCode = null;

    public void setSolutionsContext(String location, String countryCode, SolutionType type) {
        this.solutionsFilterLocation = location;
        this.solutionsFilterCountryCode = countryCode;
        this.solutionsFilterType = type;
        this.solutionsBrowseAll = false;
    }
    public String getSolutionsFilterCountryCode() { return solutionsFilterCountryCode; }
    public SolutionType getSolutionsFilterType()    { return solutionsFilterType; }
    public String getSolutionsFilterLocation()      { return solutionsFilterLocation; }

    // --- Setters ---

    public void setSelectedYear(int year) {
        if (year < 1980 || year > 2100) return;
        this.selectedYear = year;
        System.out.println("Selected year: " + year);
        for (YearChangeListener l : yearChangeListeners) l.onYearChanged(year);
    }

    public void setSelectedIssue(ClimateIssue issue) {
        this.selectedIssue = issue;
        if (issue != null) System.out.println("Selected issue: " + issue.getTitle());
    }

    public void setSelectedSubIssue(SubIssue subIssue) {
        this.selectedSubIssue = subIssue;
        if (subIssue != null) System.out.println("Selected sub-issue: " + subIssue.getName());
    }

    public void setSelectedSolution(Solution solution) {
        this.selectedSolution = solution;
        if (solution != null) System.out.println("Selected solution: " + solution.getName());
    }

    public void selectSubIssue(SubIssue subIssue) { setSelectedSubIssue(subIssue); }

    // --- Temperature Visualization ---

    public void enterTemperatureVisualization() {
        temperatureVisualizationActive = true;
        setState(AppState.TEMPERATURE_VISUALIZATION);
    }

    public void exitTemperatureVisualization() {
        temperatureVisualizationActive = false;
        setState(AppState.MAIN_GLOBE);
    }

    public boolean isTemperatureVisualizationEnabled() {
        return temperatureVisualizationActive || currentState == AppState.TEMPERATURE_VISUALIZATION;
    }

    public boolean shouldShowHeatMap() {
        return currentState == AppState.TEMPERATURE_VISUALIZATION && temperatureVisualizationActive;
    }

    // --- Visualization Controls ---

    public void enableCelestialObjects(boolean enable) {
        this.celestialObjectsActive = enable;
        System.out.println("Celestial objects " + (enable ? "enabled" : "disabled"));
    }

    public void enableSatellitePollution(boolean enable) {
        this.satellitePollutionActive = enable;
        System.out.println("Satellite pollution " + (enable ? "enabled" : "disabled"));
    }

    public void enableCloudsVisualization(boolean enable) {
        this.cloudsVisualizationActive = enable;
        System.out.println("Temperature clouds " + (enable ? "enabled" : "disabled"));
    }

    /**
     * Bug 2 fix — sets the black hole journey active flag.
     * Kept separate from celestialObjectsActive so syncRendererStates() can
     * distinguish "going to black hole" from "turning off the solar system view"
     * and not reset Earth's position/rotation during a black hole journey.
     */
    public void enableBlackHole(boolean enable) {
        this.blackHoleActive = enable;
        System.out.println("Black hole " + (enable ? "enabled" : "disabled"));
    }

    public boolean isCelestialObjectsActive()  { return celestialObjectsActive; }
    public boolean isSatellitePollutionActive() { return satellitePollutionActive; }
    public boolean isCloudsVisualizationActive(){ return cloudsVisualizationActive; }
    public boolean isPolarIceActive()           { return polarIceActive; }
    /** Bug 2: returns whether a black hole journey is currently active. */
    public boolean isBlackHoleActive()          { return blackHoleActive; }

    public void setPolarIceActive(boolean active) { this.polarIceActive = active; }

    // --- Year change listeners ---

    public interface YearChangeListener { void onYearChanged(int newYear); }

    public void addYearChangeListener(YearChangeListener listener) {
        yearChangeListeners.add(listener);
    }

    public void removeYearChangeListener(YearChangeListener listener) {
        yearChangeListeners.remove(listener);
    }

    // --- Utility Methods ---

    public boolean isGlobeInteractive() {
        switch (currentState) {
            case MAIN_GLOBE: case MAIN_VIEW: case ISSUE_SELECTION:
            case ISSUE_DEEP_DIVE: case TIMELINE_VIEW:
            case TIMELINE_SIMULATION: case TEMPERATURE_VISUALIZATION:
                return true;
            default: return false;
        }
    }

    public boolean needsClimateData() {
        switch (currentState) {
            case MAIN_GLOBE: case MAIN_VIEW: case ISSUE_SELECTION:
            case ISSUE_DEEP_DIVE: case TIMELINE_VIEW: case TIMELINE_SIMULATION:
            case SOLUTIONS_VIEW: case DATA_VISUALIZATION:
            case TEMPERATURE_VISUALIZATION: case IMPACT_VISUALIZATION:
                return true;
            default: return false;
        }
    }

    public String getCurrentStateDisplayName() { return currentState.getDisplayName(); }

    public void printCurrentContext() {
        System.out.println("=== StateManager Context ===");
        System.out.println("Current State: "    + currentState);
        System.out.println("Display Name: "     + getCurrentStateDisplayName());
        System.out.println("Selected Year: "    + selectedYear);
        System.out.println("Selected Issue: "   + (selectedIssue != null ? selectedIssue.getTitle() : "None"));
        System.out.println("Black Hole Active: "+ blackHoleActive);
        System.out.println("Globe Interactive: "+ isGlobeInteractive());
        System.out.println("============================");
    }
}
