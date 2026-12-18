package com.climasim.state;

/** High-level render mode, separate from the nested climate-panel AppState. */
public enum AppViewMode {
    WELCOME,
    GLOBE,
    POLAR_ICE,
    SPACE_JOURNEY,
    BLACK_HOLE,
    SATELLITE_KESSLER;

    public boolean allowsClimateOverlays() {
        return this == GLOBE || this == POLAR_ICE;
    }

    public boolean isSpaceMode() {
        return this == SPACE_JOURNEY || this == BLACK_HOLE || this == SATELLITE_KESSLER;
    }
}
