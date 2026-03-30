package com.climasim.state;

import java.util.ArrayList;
import java.util.List;

import com.climasim.data.models.ClimateIssue;
import com.climasim.data.models.Solution;
import com.climasim.data.models.SubIssue;
/**
 * Manages the application's current state and context (e.g., selected year).
 * Uses a simple and robust Singleton pattern.
 */
public class StateManager {

    private static StateManager instance;

    private AppState currentState;

    // --- Application Context Data ---
    private int selectedYear = 2024;
    private ClimateIssue selectedIssue;
    private SubIssue selectedSubIssue;
    private Solution selectedSolution;
    
    // Visualization flags
    private boolean temperatureVisualizationActive = false;
    private boolean celestialObjectsActive = false;
    private boolean satellitePollutionActive = false;
    private boolean cloudsVisualizationActive = false;
    private boolean polarIceActive = false;
// Add this field with other fields
    private List<YearChangeListener> yearChangeListeners = new ArrayList<>();
    private StateManager() {}

    public static StateManager getInstance() {
        if (instance == null) {
            instance = new StateManager();
        }
        return instance;
    }

    public void initialize() {
        this.currentState = AppState.WELCOME;
        System.out.println("✅ StateManager initialized, starting in WELCOME state.");
    }

    // --- State Management ---

    public AppState getCurrentState() {
        return currentState;
    }

    public void setState(AppState newState) {
        if (this.currentState != newState) {
            AppState oldState = this.currentState;
            this.currentState = newState;
            System.out.println("State transition: " + oldState + " -> " + newState);

            if (newState == AppState.MAIN_GLOBE || newState == AppState.MAIN_VIEW) {
                this.selectedIssue = null;
            }
        }
    }

    // --- Convenience State Transition Methods ---

    public void startMainGlobe() {
        setState(AppState.MAIN_GLOBE);
    }

    public void startMainView() {
        setState(AppState.MAIN_VIEW);
    }

    public void showIssueSelection() {
        setState(AppState.ISSUE_SELECTION);
    }

    public void showIssueDeepDive() {
        setState(AppState.ISSUE_DEEP_DIVE);
    }

    public void showTimelineView() {
        setState(AppState.TIMELINE_VIEW);
    }

    public void showTimelineSimulation() {
        setState(AppState.TIMELINE_SIMULATION);
    }

    public void showSolutionsView() {
        setState(AppState.SOLUTIONS_VIEW);
    }

    public void showDataVisualization() {
        setState(AppState.DATA_VISUALIZATION);
    }

    public void showImpactVisualization() {
        setState(AppState.IMPACT_VISUALIZATION);
    }

    public void showDonationView() {
        setState(AppState.DONATION_VIEW);
    }

    public void showDonations() {
        setState(AppState.DONATION_VIEW);
    }

    public void showSettings() {
        setState(AppState.SETTINGS);
    }

    public void returnToWelcome() {
        this.selectedIssue = null;
        this.selectedSubIssue = null;
        this.selectedSolution = null;
        setState(AppState.WELCOME);
    }

    // --- Getters ---

    public int getSelectedYear() {
        return selectedYear;
    }

    public ClimateIssue getSelectedIssue() {
        return selectedIssue;
    }

    public SubIssue getSelectedSubIssue() {
        return selectedSubIssue;
    }

    public Solution getSelectedSolution() {
        return selectedSolution;
    }

    public boolean hasYearSelected() {
        return this.selectedYear != 0;
    }

    public boolean hasIssueSelected() {
        return this.selectedIssue != null;
    }

    public boolean hasSubIssueSelected() {
        return this.selectedSubIssue != null;
    }

    public boolean hasSolutionSelected() {
        return this.selectedSolution != null;
    }

    // --- Setters ---

    public void setSelectedYear(int year) {
        if (year >= 1980 && year <= 2100) {
            if (this.selectedYear != year) {
                this.selectedYear = year;
                System.out.println("Selected year: " + year);
                
                // ✅ NOTIFY ALL LISTENERS
                for (YearChangeListener listener : yearChangeListeners) {
                    listener.onYearChanged(year);
                }
            }
        }
    }

    public void setSelectedIssue(ClimateIssue issue) {
        this.selectedIssue = issue;
        if (issue != null) {
            System.out.println("Selected issue: " + issue.getTitle());
        }
    }

    public void setSelectedSubIssue(SubIssue subIssue) {
        this.selectedSubIssue = subIssue;
        if (subIssue != null) {
            System.out.println("Selected sub-issue: " + subIssue.getName());
        }
    }

    public void setSelectedSolution(Solution solution) {
        this.selectedSolution = solution;
        if (solution != null) {
            System.out.println("Selected solution: " + solution.getName());
        }
    }

    public void selectSubIssue(SubIssue subIssue) {
        setSelectedSubIssue(subIssue);
    }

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

    public boolean isCelestialObjectsActive() {
        return celestialObjectsActive;
    }

    public boolean isSatellitePollutionActive() {
        return satellitePollutionActive;
    }

    public boolean isCloudsVisualizationActive() {
        return cloudsVisualizationActive;
    }

    public boolean isPolarIceActive() {
        return polarIceActive;
    }

    public void setPolarIceActive(boolean active) {
        this.polarIceActive = active;
    }
    
    // Add this interface inside StateManager class
    public interface YearChangeListener {
        void onYearChanged(int newYear);
    }

    // Add these methods
    public void addYearChangeListener(YearChangeListener listener) {
        yearChangeListeners.add(listener);
    }

    public void removeYearChangeListener(YearChangeListener listener) {
        yearChangeListeners.remove(listener);
    }

    // --- Utility Methods ---

    public boolean isGlobeInteractive() {
        switch (currentState) {
            case MAIN_GLOBE:
            case MAIN_VIEW:
            case ISSUE_SELECTION:
            case ISSUE_DEEP_DIVE:
            case TIMELINE_VIEW:
            case TIMELINE_SIMULATION:
            case TEMPERATURE_VISUALIZATION:
                return true;
            default:
                return false;
        }
    }

    public boolean needsClimateData() {
        switch (currentState) {
            case MAIN_GLOBE:
            case MAIN_VIEW:
            case ISSUE_SELECTION:
            case ISSUE_DEEP_DIVE:
            case TIMELINE_VIEW:
            case TIMELINE_SIMULATION:
            case SOLUTIONS_VIEW:
            case DATA_VISUALIZATION:
            case TEMPERATURE_VISUALIZATION:
            case IMPACT_VISUALIZATION:
                return true;
            default:
                return false;
        }
    }

    public String getCurrentStateDisplayName() {
        return currentState.getDisplayName();
    }

    public void printCurrentContext() {
        System.out.println("=== StateManager Context ===");
        System.out.println("Current State: " + currentState);
        System.out.println("Display Name: " + getCurrentStateDisplayName());
        System.out.println("Selected Year: " + selectedYear);
        System.out.println("Selected Issue: " + (selectedIssue != null ? selectedIssue.getTitle() : "None"));
        System.out.println("Globe Interactive: " + isGlobeInteractive());
        System.out.println("============================");
    }
}