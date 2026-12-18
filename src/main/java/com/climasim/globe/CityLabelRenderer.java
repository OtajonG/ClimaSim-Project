package com.climasim.globe;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

import com.climasim.visualization.ClimateParticleVisualizer;

import imgui.ImDrawList;
import imgui.ImGui;

/**
 * CityLabelRenderer — Billboard approach.
 *
 * City 3D positions are computed ONCE at load time using the EXACT same
 * formula as Globe.generateTextureBasedSphere():
 *
 *   x = cos(latitude) * sin(longitude)
 *   y = sin(latitude)
 *   z = cos(latitude) * cos(longitude)
 *
 * Since u = s/sectors and the texture left edge is lon=-180°:
 *   longitude = 2*PI*u - PI
 *
 * And since v = r/rings and the top of texture is lat=+90°:
 *   latitude = PI/2 - PI*v
 *
 * These positions are stored as unit-sphere vectors.
 * Each frame we multiply by globe.getModelMatrix() to get world position,
 * then project normally.  No runtime trig, no offsets, no guessing.
 */
public class CityLabelRenderer {

    // -------------------------------------------------------------------------
    // City record
    // -------------------------------------------------------------------------
    public static class City {
        public final String  name;
        public final float   lat;
        public final float   lon;
        public final int     type;       // 0=capital, 1=major, 2=station
        public final Vector3f localPos;  // precomputed unit-sphere position

        public City(String name, float lat, float lon, int type) {
            this.name = name;
            this.lat  = lat;
            this.lon  = lon;
            this.type = type;
            this.localPos = computeLocalPos(lat, lon);
        }

        /**
         * Convert lat/lon to the same local-sphere XYZ that
         * Globe.generateTextureBasedSphere() uses.
         *
         * Sphere positions use GeoMath's right-handed geographic convention;
         * texture coordinates use u=(lon+180)/360 and v=(90-lat)/180.
         */
        private static Vector3f computeLocalPos(float lat, float lon) {
            return GeoMath.latLonToPosition(lat, lon, 1.0f);
        }
    }
    private final Vector4f scratch4D = new Vector4f();
    private final Vector4f clip4D = new Vector4f();
    private final Vector3f worldPos3D = new Vector3f();
    private final Vector3f normal3D = new Vector3f();
    private final Vector3f toCam3D = new Vector3f();

    // Shared across render() and renderParticleLabels() within the SAME frame,
    // so city labels and particle labels collide-check against each other too,
    // not just against their own kind. render() clears it at the start of each
    // frame; renderParticleLabels() (called right after, per UIManager) appends
    // to it without clearing.
    private final List<float[]> placedLabelRects = new ArrayList<>();
   

    // -------------------------------------------------------------------------
    // Fields
    // -------------------------------------------------------------------------
    private final List<City> cities = new ArrayList<>();
    private int cityTransformDiagnosticFrames;
    private boolean displayScaleDiagnosticLogged;

    private static final float GLOBE_RADIUS  = GeoMath.EARTH_RADIUS;

    private static final float DIST_CAPITAL = 14.0f;
    private static final float DIST_MAJOR   =  7.0f;
    private static final float DIST_STATION =  3.5f;

    // ImGui ABGR colors
    private static final int COL_DOT     = 0xFFFFCC44;
    private static final int COL_STATION = 0xFFFFDD88;

    // -------------------------------------------------------------------------
    // Constructor
    // -------------------------------------------------------------------------
    public CityLabelRenderer() {
        loadCitiesCSV();
        System.out.println("[CityLabelRenderer] Loaded " + cities.size() + " cities");
    }

    // -------------------------------------------------------------------------
    // CSV loader
    // -------------------------------------------------------------------------
    private void loadCitiesCSV() {
        
        String path = "/data/country_coordinates/cities.csv";
        try (InputStream is = getClass().getResourceAsStream(path)) {
            if (is == null) {
                System.err.println("[CityLabelRenderer] cities.csv not found at " + path);
                return;
            }
            BufferedReader reader = new BufferedReader(new InputStreamReader(is));
            reader.readLine(); // skip header
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;
                String[] parts = line.split(",");
                if (parts.length < 4) continue;
                try {
                    // Treat the LAST 3 fields as lat/lon/type and rejoin everything
                    // before them as the name, so names containing a comma survive.
                    int n = parts.length;
                    String name = String.join(",",
                        java.util.Arrays.copyOfRange(parts, 0, n - 3)).trim();
                    float  lat  = Float.parseFloat(parts[n - 3].trim());
                    float  lon  = Float.parseFloat(parts[n - 2].trim());
                    String type = parts[n - 1].trim().toLowerCase();
                    int typeInt;
                    switch (type) {
                        case "capital": typeInt = 0; break;
                        case "station": typeInt = 2; break;
                        default:        typeInt = 1; break;
                    }
                    cities.add(new City(name, lat, lon, typeInt));
                } catch (NumberFormatException ignored) {}
            }
        } catch (Exception e) {
            System.err.println("[CityLabelRenderer] Failed: " + e.getMessage());
        }
    }

    
    // Main render — NOW WITH LABEL COLLISION DETECTION
    // -------------------------------------------------------------------------
    public void render(Matrix4f globeModel,
                    Matrix4f view,
                    Matrix4f projection,
                    Vector3f cameraPos,
                    int screenW,
                    int screenH,
                    float cameraDistance
                    ) {

        
        placedLabelRects.clear(); // start of frame — see field comment above

        // Globe labels belong behind all ImGui windows, including centered modals.
        ImDrawList dl = ImGui.getBackgroundDrawList();
        Matrix4f vp = new Matrix4f(projection).mul(view);
        float displayW = ImGui.getIO().getDisplaySizeX();
        float displayH = ImGui.getIO().getDisplaySizeY();
        if (Boolean.getBoolean("climasim.debug.matrixTrace") && !displayScaleDiagnosticLogged) {
            System.out.printf("[MATRIX-TRACE] label projection framebuffer=%dx%d ImGuiDisplay=%.1fx%.1f DisplayFramebufferScale=%.3fx%.3f viewportAspect=%.6f displayAspect=%.6f%n",
                screenW, screenH, displayW, displayH,
                ImGui.getIO().getDisplayFramebufferScaleX(), ImGui.getIO().getDisplayFramebufferScaleY(),
                (float) screenW / Math.max(1, screenH), displayW / Math.max(1f, displayH));
            displayScaleDiagnosticLogged = true;
        }
        if (displayW <= 0f) displayW = screenW;
        if (displayH <= 0f) displayH = screenH;
        boolean landmarkTest = Boolean.getBoolean("climasim.debug.landmarkTest");
        float landmarkScreenX = Float.NaN;
        float landmarkScreenY = Float.NaN;
        Vector3f globeCenter = new Vector3f(
            globeModel.m30(), globeModel.m31(), globeModel.m32());
            
        if (cities.isEmpty()) return;
        List<LabelCandidate> candidates = new ArrayList<>();

        for (City city : cities) {
            float threshold = distThreshold(city.type);
            boolean isLosAngeles = city.name.equalsIgnoreCase("Los Angeles");
            boolean forceCityLabel = (landmarkTest || Boolean.getBoolean("climasim.debug.forceCityLabels"))
                && cameraDistance <= 30.0f
                && isLosAngeles;
            boolean logTransform = isLosAngeles && (landmarkTest
                ? cityTransformDiagnosticFrames < 1
                : Boolean.getBoolean("climasim.debug.cityTransform")
                    && cityTransformDiagnosticFrames < 10);
            if (cameraDistance > threshold && !logTransform && !forceCityLabel) continue;

            float localX = city.localPos.x * GLOBE_RADIUS;
            float localY = city.localPos.y * GLOBE_RADIUS;
            float localZ = city.localPos.z * GLOBE_RADIUS;

            Vector4f world4 = new Vector4f(localX, localY, localZ, 1.0f);
            globeModel.transform(world4);
            Vector3f world = new Vector3f(world4.x, world4.y, world4.z);

            if (logTransform) {
                Vector4f diagnosticClip = new Vector4f(world.x, world.y, world.z, 1.0f);
                vp.transform(diagnosticClip);
                cityTransformDiagnosticFrames++;
                if (diagnosticClip.w > 0f) {
                    float diagnosticNdcX = diagnosticClip.x / diagnosticClip.w;
                    float diagnosticNdcY = diagnosticClip.y / diagnosticClip.w;
                    float diagnosticNdcZ = diagnosticClip.z / diagnosticClip.w;
                    float diagnosticSx = (diagnosticNdcX * 0.5f + 0.5f) * displayW;
                    float diagnosticSy = (1.0f - (diagnosticNdcY * 0.5f + 0.5f)) * displayH;
                    System.out.printf("[LANDMARK-TEST] sample=%d paused=%s city=\"%s\" lat=%.7f lon=%.7f uv=(%.8f, %.8f) world=(%.8f, %.8f, %.8f) ndc=(%.8f, %.8f, %.8f) screen=(%.2f, %.2f) display=%.0fx%.0f%n",
                        cityTransformDiagnosticFrames, landmarkTest, city.name, city.lat, city.lon,
                        (city.lon + 180.0f) / 360.0f, (90.0f - city.lat) / 180.0f,
                        world.x, world.y, world.z, diagnosticNdcX, diagnosticNdcY, diagnosticNdcZ,
                        diagnosticSx, diagnosticSy, displayW, displayH);
                } else {
                    System.out.printf("[LANDMARK-TEST] sample=%d city=\"%s\" world=(%.8f, %.8f, %.8f) clip.w=%.8f (behind camera)%n",
                        cityTransformDiagnosticFrames, city.name, world.x, world.y, world.z,
                        diagnosticClip.w);
                }
            }
            if (cameraDistance > threshold && !forceCityLabel) continue;

            Vector3f normal = new Vector3f(world).sub(globeCenter).normalize();
            Vector3f toCam   = new Vector3f(cameraPos).sub(world).normalize();
            float facing = normal.dot(toCam);
            if (facing < 0.25f) continue;

            Vector3f screen = GeoMath.projectToScreen(world, view, projection, displayW, displayH);
            if (!Float.isFinite(screen.x) || !Float.isFinite(screen.y)) continue;
            float sx = screen.x;
            float sy = screen.y;
            Vector4f clip = new Vector4f(world.x, world.y, world.z, 1.0f);
            vp.transform(clip);
            if (clip.w <= 0.0f) continue;
            float ndcX = clip.x / clip.w;
            float ndcY = clip.y / clip.w;
            if (landmarkTest && isLosAngeles) {
                landmarkScreenX = sx;
                landmarkScreenY = sy;
            }

            if (Math.abs(ndcX) > 0.98f || Math.abs(ndcY) > 0.98f) continue;

            float lodAlpha    = fadeAlpha(city.type, cameraDistance);
            float facingAlpha = Math.min(1.0f, (facing - 0.2f) / 0.3f);
            float alpha       = forceCityLabel ? 1.0f : lodAlpha * facingAlpha;
            if (alpha < 0.05f) continue;

            candidates.add(new LabelCandidate(city, sx, sy, alpha, facing));
        }

        // Priority: capitals (type 0) first, then major (1), then station (2).
        // Within same type, closer-to-camera-facing (more "centered") wins ties.
        candidates.sort((a, b) -> {
            int typeCompare = Integer.compare(a.city.type, b.city.type);
            if (typeCompare != 0) return typeCompare;
            return Float.compare(b.facing, a.facing);
        });

        for (LabelCandidate cand : candidates) {
            City city = cand.city;
            float sx = cand.sx, sy = cand.sy, alpha = cand.alpha;

            float tx = sx + 4.0f;
            float ty = sy - 4.0f;

            // Estimate label bounding box (add small padding so labels don't touch)
            imgui.ImVec2 textSize = ImGui.calcTextSize(city.name);
            float pad = 3.0f;
            float x0 = tx - pad, y0 = ty - pad;
            float x1 = tx + textSize.x + pad, y1 = ty + textSize.y + pad;

            // Skip this label if it overlaps any already-placed label
            boolean collides = false;
            for (float[] r : placedLabelRects) {
                if (x0 < r[2] && x1 > r[0] && y0 < r[3] && y1 > r[1]) {
                    collides = true;
                    break;
                }
            }

            int dotCol = applyAlpha(city.type == 2 ? COL_STATION : COL_DOT, alpha);
            dl.addCircleFilled(sx, sy, 2.5f, dotCol);

            if (collides) continue; // dot stays visible, only the text is skipped

            placedLabelRects.add(new float[]{x0, y0, x1, y1});

            int outline = applyAlpha(0xDD000000, alpha);
            int textCol = applyAlpha(city.type == 2 ? 0xFFFFDD88 : 0xFFFFFFFF, alpha);

            dl.addText(tx - 1, ty,     outline, city.name);
            dl.addText(tx + 1, ty,     outline, city.name);
            dl.addText(tx,     ty - 1, outline, city.name);
            dl.addText(tx,     ty + 1, outline, city.name);
            dl.addText(tx,     ty,     textCol, city.name);
        }

        if (landmarkTest && Float.isFinite(landmarkScreenX) && Float.isFinite(landmarkScreenY)) {
            dl.addCircleFilled(landmarkScreenX, landmarkScreenY, 6.0f, 0xFF0000FF);
            dl.addCircleFilled(landmarkScreenX, landmarkScreenY, 2.0f, 0xFFFFFFFF);
        }
    }

    // NEW: small holder class for the two-pass approach
    private static class LabelCandidate {
        final City city;
        final float sx, sy, alpha, facing;
        LabelCandidate(City city, float sx, float sy, float alpha, float facing) {
            this.city = city; this.sx = sx; this.sy = sy;
            this.alpha = alpha; this.facing = facing;
        }
    }
    // Small holder used only inside renderParticleLabels() for its two-pass
    // collision-checked layout (candidates first, then place with checks).
    private static class ParticleLabelCandidate {
        final ClimateParticleVisualizer.DataParticle p;
        final float sx, sy, alpha, facing;
        ParticleLabelCandidate(ClimateParticleVisualizer.DataParticle p,
                                float sx, float sy, float alpha, float facing) {
            this.p = p; this.sx = sx; this.sy = sy;
            this.alpha = alpha; this.facing = facing;
        }
    }

    public void renderParticleLabels(
            List<ClimateParticleVisualizer.DataParticle> particles,
            Matrix4f globeModel,
            Matrix4f view,
            Matrix4f projection,
            Vector3f cameraPos,
            int screenW, int screenH,
            float cameraDistance
            ) {

        if (particles == null || particles.isEmpty()) return;
        ImDrawList dl = ImGui.getBackgroundDrawList();
        Matrix4f vp  = new Matrix4f(projection).mul(view);
        float displayW = ImGui.getIO().getDisplaySizeX();
        float displayH = ImGui.getIO().getDisplaySizeY();
        if (displayW <= 0f) displayW = screenW;
        if (displayH <= 0f) displayH = screenH;
        Vector3f globeCenter = new Vector3f(
            globeModel.m30(), globeModel.m31(), globeModel.m32());

        // Deduplicate by location name — one label per unique location
        Map<String, ClimateParticleVisualizer.DataParticle> seen = new java.util.LinkedHashMap<>();
        for (ClimateParticleVisualizer.DataParticle p : particles) {
            seen.putIfAbsent(p.location, p);
        }

        // ── Pass 1: collect on-screen candidates (same filtering as before) ──
        List<ParticleLabelCandidate> candidates = new ArrayList<>();

        for (ClimateParticleVisualizer.DataParticle p : seen.values()) {
            if (cameraDistance > 6.0f) continue;

            worldPos3D.set(p.basePosition);
            float lx = worldPos3D.x;
            float ly = worldPos3D.y;
            float lz = worldPos3D.z;

            scratch4D.set(lx, ly, lz, 1.0f);
            globeModel.transform(scratch4D, scratch4D);
            worldPos3D.set(scratch4D.x, scratch4D.y, scratch4D.z);

            worldPos3D.sub(globeCenter, normal3D).normalize();
            cameraPos.sub(worldPos3D, toCam3D).normalize();
            float facing = normal3D.dot(toCam3D);
            if (facing < 0.2f) continue;

            vp.transform(scratch4D.set(worldPos3D.x, worldPos3D.y, worldPos3D.z, 1.0f), clip4D);
            if (clip4D.w <= 0f) continue;
            float ndcX = clip4D.x / clip4D.w;
            float ndcY = clip4D.y / clip4D.w;
            if (Math.abs(ndcX) > 0.98f || Math.abs(ndcY) > 0.98f) continue;

            float sx = ( ndcX * 0.5f + 0.5f) * displayW;
            float sy = (1f - (ndcY * 0.5f + 0.5f)) * displayH;

            float alpha = Math.min(1.0f, (facing - 0.15f) / 0.25f);
            if (alpha < 0.05f) continue;

            candidates.add(new ParticleLabelCandidate(p, sx, sy, alpha, facing));
        }

        // Most-facing-camera first — same tie-break rule render() uses
        candidates.sort((a, b) -> Float.compare(b.facing, a.facing));

        // ── Pass 2: place, checking against placedLabelRects (which may already
        // contain city-label rects from render(), plus other particle labels
        // placed earlier in this same loop) ──────────────────────────────────
        for (ParticleLabelCandidate cand : candidates) {
            ClimateParticleVisualizer.DataParticle p = cand.p;
            float sx = cand.sx, sy = cand.sy, alpha = cand.alpha;

            int r = (int)(p.color.x * 255);
            int g = (int)(p.color.y * 255);
            int b = (int)(p.color.z * 255);
            int a = (int)(alpha * 220);
            int textCol = (a << 24) | (b << 16) | (g << 8) | r;
            int outline = applyAlpha(0xDD000000, alpha * 0.8f);

            // Dot is always drawn, regardless of label collision
            dl.addCircleFilled(sx, sy, 3.0f, textCol);

            float tx = sx + 5f, ty = sy - 5f;
            imgui.ImVec2 textSize = ImGui.calcTextSize(p.location);
            float pad = 3.0f;
            float x0 = tx - pad, y0 = ty - pad;
            float x1 = tx + textSize.x + pad, y1 = ty + textSize.y + pad;

            boolean collides = false;
            for (float[] rect : placedLabelRects) {
                if (x0 < rect[2] && x1 > rect[0] && y0 < rect[3] && y1 > rect[1]) {
                    collides = true;
                    break;
                }
            }
            if (collides) continue; // skip just the text, dot already drawn

            placedLabelRects.add(new float[]{x0, y0, x1, y1});

            dl.addText(tx-1, ty,   outline, p.location);
            dl.addText(tx+1, ty,   outline, p.location);
            dl.addText(tx,   ty-1, outline, p.location);
            dl.addText(tx,   ty+1, outline, p.location);
            dl.addText(tx,   ty,   textCol, p.location);
        }
    }
    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------
    private float distThreshold(int type) {
        switch (type) {
            case 0:  return DIST_CAPITAL;
            case 1:  return DIST_MAJOR;
            case 2:  return DIST_STATION;
            default: return DIST_MAJOR;
        }
    }

    private float fadeAlpha(int type, float dist) {
        float max      = distThreshold(type);
        float fadeFrom = max * 0.6f;
        if (dist <= fadeFrom) return 1.0f;
        float t = (dist - fadeFrom) / (max - fadeFrom);
        return Math.max(0f, 1.0f - t);
    }

    private int applyAlpha(int abgr, float alpha) {
        int a = Math.max(0, Math.min(255, (int)(alpha * 255)));
        return (abgr & 0x00FFFFFF) | (a << 24);
    }

    public List<City> getCities() { return cities; }
    public int getCityCount()     { return cities.size(); }
    // =========================================================================
    // FORMATION ICONS — small person silhouette + issue badge, drawn only on
    // particles currently part of an active/dissolving formation shape.
    // =========================================================================
    public void renderFormationIcons(
            List<ClimateParticleVisualizer.DataParticle> formationParticles,
            Matrix4f globeModel, Matrix4f view, Matrix4f projection,
            Vector3f cameraPos,                      // NEW — same value render()/renderParticleLabels() already get
            int screenW, int screenH) {

        if (formationParticles == null || formationParticles.isEmpty()) return;
        ImDrawList dl = ImGui.getBackgroundDrawList();
        Matrix4f vp = new Matrix4f(projection).mul(view);
        float displayW = ImGui.getIO().getDisplaySizeX();
        float displayH = ImGui.getIO().getDisplaySizeY();
        if (displayW <= 0f) displayW = screenW;
        if (displayH <= 0f) displayH = screenH;

        Vector3f globeCenter = new Vector3f(              // NEW
            globeModel.m30(), globeModel.m31(), globeModel.m32());

        for (ClimateParticleVisualizer.DataParticle p : formationParticles) {
            Vector4f world4 = new Vector4f(p.position.x, p.position.y, p.position.z, 1.0f);
            globeModel.transform(world4);
            Vector3f world = new Vector3f(world4.x, world4.y, world4.z);   // NEW

            // Same hemisphere/occlusion check render() and renderParticleLabels() already use —
            // this is what was missing, and it's why the shape kept showing through the globe.
            Vector3f normal = new Vector3f(world).sub(globeCenter).normalize();   // NEW
            Vector3f toCam  = new Vector3f(cameraPos).sub(world).normalize();     // NEW
            float facing = normal.dot(toCam);                                     // NEW
            if (facing < 0.15f) continue;   // NEW — behind the horizon, skip entirely

            Vector4f clip = new Vector4f(world.x, world.y, world.z, 1.0f);
            vp.transform(clip);
            if (clip.w <= 0f) continue;
            float ndcX = clip.x / clip.w;
            float ndcY = clip.y / clip.w;
            if (Math.abs(ndcX) > 1.05f || Math.abs(ndcY) > 1.05f) continue;

            float sx = (ndcX * 0.5f + 0.5f) * displayW;
            float sy = (1f - (ndcY * 0.5f + 0.5f)) * displayH;

            // Fade near the horizon instead of a hard pop, same pattern as the other two methods
            float facingAlpha = Math.min(1.0f, (facing - 0.1f) / 0.25f);          // NEW
            float alpha    = Math.min(1.0f, p.formationBlend * 1.4f) * facingAlpha; // CHANGED
            float iconSize = 22.0f;

            drawPersonSilhouette(dl, sx, sy, iconSize, p.color, alpha);
            drawIssueBadge(dl, sx + iconSize * 0.7f, sy - iconSize * 0.7f, iconSize * 0.45f, p.dataType, alpha);
        }
    }

    private void drawPersonSilhouette(ImDrawList dl, float cx, float cy, float size,
                                       Vector3f color, float alpha) {
        int col = applyAlpha(rgbToAbgr(color), alpha);
        dl.addCircleFilled(cx, cy - size * 0.55f, size * 0.28f, col);
        dl.addTriangleFilled(
            cx - size * 0.4f, cy + size * 0.6f,
            cx + size * 0.4f, cy + size * 0.6f,
            cx,               cy - size * 0.15f,
            col);
    }

    private int rgbToAbgr(Vector3f color) {
        int r = (int) Math.max(0, Math.min(255, color.x * 255));
        int g = (int) Math.max(0, Math.min(255, color.y * 255));
        int b = (int) Math.max(0, Math.min(255, color.z * 255));
        return (255 << 24) | (b << 16) | (g << 8) | r;
    }

    /** Small badge glyph indicating which issue this "person" represents —
     *  reuses the same visual language as the WelcomePanel icons. */
    private void drawIssueBadge(ImDrawList dl, float cx, float cy, float size,
                                 String dataType, float alpha) {
        int col = applyAlpha(0xFFFFFFFF, alpha);
        if (dataType == null) return;
        String t = dataType.toLowerCase();

        if (t.contains("temperature")) {
            dl.addRectFilled(cx - size * 0.15f, cy - size * 0.7f, cx + size * 0.15f, cy + size * 0.3f, col, size * 0.1f);
            dl.addCircleFilled(cx, cy + size * 0.3f, size * 0.3f, col);
        } else if (t.contains("forest") || t.contains("deforestation")) {
            dl.addTriangleFilled(cx, cy - size * 0.7f, cx - size * 0.5f, cy + size * 0.3f, cx + size * 0.5f, cy + size * 0.3f, col);
        } else if (t.contains("sea level")) {
            for (int i = 0; i < 2; i++) {
                float wy = cy - size * 0.2f + i * size * 0.4f;
                dl.addLine(cx - size * 0.6f, wy, cx + size * 0.6f, wy - size * 0.15f, col, 1.5f);
            }
        } else if (t.contains("extreme weather") || t.contains("storm") || t.contains("flood")
                || t.contains("drought") || t.contains("fire") || t.contains("earthquake")) {
            dl.addTriangleFilled(cx - size * 0.1f, cy - size * 0.7f, cx + size * 0.3f, cy - size * 0.7f, cx - size * 0.05f, cy, col);
            dl.addTriangleFilled(cx - size * 0.05f, cy, cx + size * 0.35f, cy, cx - size * 0.15f, cy + size * 0.7f, col);
        } else if (t.contains("co2") || t.contains("emissions")) {
            dl.addRectFilled(cx - size * 0.5f, cy - size * 0.5f, cx + size * 0.5f, cy + size * 0.5f, col, size * 0.1f);
        } else if (t.contains("ocean") || t.contains("ph")) {
            dl.addCircle(cx, cy, size * 0.5f, col, 12, 1.5f);
        } else {
            dl.addCircleFilled(cx, cy, size * 0.4f, col);
        }
    }
}
