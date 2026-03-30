package com.climasim.state;

/**
 * Comprehensive application states for ClimaSim flow
 */
public enum AppState {
    // Initial welcome screen
    WELCOME("Welcome to ClimaSim"),

    // Main 3D globe view (primary)
    MAIN_GLOBE("Interactive Climate Globe"),
    MAIN_VIEW("Main View"),

    // Climate issues
    ISSUE_SELECTION("Climate Issues Overview"),
    ISSUE_DEEP_DIVE("Issue Analysis"),

    // Timeline
    TIMELINE_VIEW("Timeline View"),
    TIMELINE_SIMULATION("Climate Timeline"),

    // Data and solutions
    DATA_VISUALIZATION("Climate Data Analysis"),
    SOLUTIONS_VIEW("Climate Solutions"),
    IMPACT_VISUALIZATION("Solution Impact"),

    // Donations
    DONATION_VIEW("Support Climate Action"),

    // Settings
    SETTINGS("Application Settings"),

    // Special visualizations
    TEMPERATURE_VISUALIZATION("Temperature Visualization"),

    // System states
    LOADING("Loading Climate Data..."),
    ERROR("Application Error");

    private final String displayName;

    AppState(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public boolean isGlobeState() {
        return this == MAIN_GLOBE || this == MAIN_VIEW;
    }

    public boolean isIssueState() {
        return this == ISSUE_SELECTION || this == ISSUE_DEEP_DIVE;
    }

    public boolean isTimelineState() {
        return this == TIMELINE_VIEW || this == TIMELINE_SIMULATION;
    }

    public boolean isSolutionState() {
        return this == SOLUTIONS_VIEW || this == IMPACT_VISUALIZATION;
    }
}