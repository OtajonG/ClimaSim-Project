package com.climasim.visualization;

/** UI-owned visibility controls shared with the satellite render pass. */
public final class SatelliteRenderOptions {
    private boolean satellites = true;
    private boolean debris = true;
    private boolean trails = true;
    private boolean impactFlashes = true;
    private boolean shellRings = true;
    private boolean leo = true;
    private boolean meo = true;
    private boolean geo = true;

    public boolean showSatellites() { return satellites; }
    public void setShowSatellites(boolean value) { satellites = value; }
    public boolean showDebris() { return debris; }
    public void setShowDebris(boolean value) { debris = value; }
    public boolean showTrails() { return trails; }
    public void setShowTrails(boolean value) { trails = value; }
    public boolean showImpactFlashes() { return impactFlashes; }
    public void setShowImpactFlashes(boolean value) { impactFlashes = value; }
    public boolean showShellRings() { return shellRings; }
    public void setShowShellRings(boolean value) { shellRings = value; }
    public boolean showShell(int shellIndex) {
        if (shellIndex < 6) return leo;
        if (shellIndex < 9) return meo;
        return geo;
    }
    public boolean showLeo() { return leo; }
    public void setShowLeo(boolean value) { leo = value; }
    public boolean showMeo() { return meo; }
    public void setShowMeo(boolean value) { meo = value; }
    public boolean showGeo() { return geo; }
    public void setShowGeo(boolean value) { geo = value; }
}
