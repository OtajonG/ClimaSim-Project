package com.climasim.core;

import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

import com.climasim.core.input.MouseInput;

/**
 * ULTIMATE FREE CAMERA - Explore the entire solar system
 * NOW WITH FLY TO LOCATION + ANGLE CONTROL
 */
public class Camera {

    /** Immutable pose capture used when temporarily leaving the globe workspace. */
    public static final class ViewSnapshot {
        private final CameraMode mode;
        private final Vector3f position;
        private final Vector3f target;
        private final Vector3f panOffset;
        private final float distance, yaw, pitch, roll, flyYaw, flyPitch;

        private ViewSnapshot(Camera camera) {
            mode = camera.mode;
            position = new Vector3f(camera.position);
            target = new Vector3f(camera.target);
            panOffset = new Vector3f(camera.panOffset);
            distance = camera.distance;
            yaw = camera.yaw;
            pitch = camera.pitch;
            roll = camera.roll;
            flyYaw = camera.flyYaw;
            flyPitch = camera.flyPitch;
        }
    }

    public enum CameraMode {
        ORBIT,  // Rotate around target
        FLY     // Free spaceship movement
    }
    
    private CameraMode mode = CameraMode.ORBIT;

    // Shared
    private Vector3f position;
    private Vector3f up;
    private Matrix4f viewMatrix;
    private Matrix4f projectionMatrix;

    // ORBIT MODE
    private Vector3f target;
    private float distance = 25.0f;
    private float minDistance = 0.5f;
    private float maxDistance = 1500.0f;
    private float zoomSpeed = 0.15f;
    private float yaw = 0.0f;
    private float pitch = 20.0f;
    private float roll = 0.0f;
    private Vector3f panOffset;
    // FLY MODE
    private Vector3f frontVector;
    private Vector3f rightVector;
    private float flyYaw = 0.0f;
    private float flyPitch = 0.0f;
    private float moveSpeed = 50.0f;
    private float sprintMultiplier = 5.0f;
    private float mouseSensitivity = 0.15f;
    private boolean isSprinting = false;
    
    // Projection
    private float fov = 35.0f;
    private float nearPlane = 0.01f;
    private float farPlane = 3000.0f;

    // Controls
    private float rotationSpeed = 50.0f;
    private float keyboardZoomSpeed = 15.0f;
    private float panSpeed = 0.02f;

    // Black Hole Journey
    private boolean isJourneyingToBlackHole = false;
    private float journeyTime = 0.0f;
    private int journeyPhase = 0;
    // Add near the other Black Hole Journey fields:
    private float blackHoleVisualScale = 1.0f; // updated live from BlackHoleRenderer, see setter below

    public void setBlackHoleVisualScale(float scale) {
        this.blackHoleVisualScale = scale;
    }
    private Vector3f journeyStartPos = new Vector3f();
    private Vector3f journeyTargetPos = new Vector3f(0, 0, -26000);
    private float orbitAngle = 0.0f;
    
    private static final float PHASE_1_DURATION = 20.0f;
    private static final float PHASE_2_DURATION = 25.0f;
    private static final float PHASE_3_DURATION = 15.0f;
    private static final float TOTAL_DURATION = PHASE_1_DURATION + PHASE_2_DURATION + PHASE_3_DURATION;

    // Reset animation
    private boolean isResetting = false;
    private float resetProgress = 0.0f;
    private Vector3f resetStartPos = new Vector3f();
    private float resetStartYaw = 0.0f;
    private float resetStartPitch = 0.0f;
    private float resetStartRoll = 0.0f;
    private float resetStartDistance = 25.0f;

    // ✅ NEW: Fly to Location animation
    private boolean isFlyingToLocation = false;
    private Vector3f flyStartPosition;
    private Vector3f flyTargetPosition;
    private Vector3f flyStartTarget;
    private Vector3f flyTargetTarget;
    private float flyProgress = 0.0f;
    private float flyDuration = 3.0f;  // 3 seconds for smooth flight
    private float flyStartDistance;
    private float flyTargetDistance;
    private float flyStartYaw;
    private float flyTargetYaw;
    private float flyStartPitch;
    private float flyTargetPitch;
    private boolean restoreOrbitModeAfterFly = false;
    private int projectionWidth;
    private int projectionHeight;
    private int cameraDiagnosticFrames;

    public Camera() {
        target = new Vector3f(0, 0, 0);
        up = new Vector3f(0, 1, 0);
        panOffset = new Vector3f(0, 0, 0);
        
        position = new Vector3f();
        updatePosition();
        
        frontVector = new Vector3f(0, 0, -1);
        rightVector = new Vector3f(1, 0, 0);

        viewMatrix = new Matrix4f();
        projectionMatrix = new Matrix4f();

        updateViewMatrix();
        System.out.println(" Camera initialized (ORBIT MODE)");
    }
    // ============================================================
    // ✅ NEW: Fly to Location Methods
    // ============================================================

    /**
     * Fly camera to a specific geographic location.
     * @param lat Latitude in degrees
     * @param lon Longitude in degrees
     * @param distance Camera radius from the globe center (1.2 = surface, 5 = far)
     * @param angleDegrees Retained for compatibility; exact focus ignores it
     */
    public void flyToLocation(double lat, double lon, float distance, float angleDegrees) {
        flyToLocation(lat, lon, distance, (Matrix4f) null);
    }

    /** Legacy overload; the requested location is always kept under screen center. */
    public void flyToLocation(double lat, double lon, float distance, float angleDegrees, Matrix4f globeModel) {
        flyToLocation(lat, lon, distance, globeModel);
    }

    /** distance is the desired camera radius from the globe center. */
    public void flyToLocation(double lat, double lon, float distance, Matrix4f globeModel) {
        flyStartPosition  = new Vector3f(position);
        flyStartTarget    = new Vector3f(target);
        flyStartDistance  = this.distance;
        flyStartYaw       = yaw;
        flyStartPitch     = pitch;
        panOffset.set(0, 0, 0);

        Matrix4f model = globeModel == null ? new Matrix4f() : new Matrix4f(globeModel);
        Vector3f localNormal = com.climasim.globe.GeoMath.latLonToPosition(lat, lon, 1.0f);
        Vector3f localSurface = new Vector3f(localNormal)
            .mul(com.climasim.globe.GeoMath.EARTH_RADIUS);

        // Point transforms include translation; direction transforms do not.
        Vector3f globeCenter = model.transformPosition(new Vector3f(), new Vector3f());
        Vector3f worldSurfacePoint = model.transformPosition(localSurface, new Vector3f());
        Vector3f worldNormal = model.transformDirection(localNormal, new Vector3f()).normalize();
        float surfaceRadius = worldSurfacePoint.distance(globeCenter);
        float cameraRadius = Math.max(distance, surfaceRadius + minDistance);
        // Orbit around the globe center, preserving the camera's established
        // distance semantics. Looking through the center along this normal
        // intersects the selected geographic point on the near surface.
        flyTargetTarget = new Vector3f(globeCenter);
        flyTargetPosition = new Vector3f(globeCenter).fma(cameraRadius, worldNormal);
        flyTargetDistance = cameraRadius;

        // Keep ORBIT's yaw/pitch synchronized with the landed position so the
        // first mouse drag continues from this exact view without a snap.
        Vector3f camDir = new Vector3f(worldNormal);
        flyTargetPitch = (float) Math.toDegrees(
            Math.asin(Math.max(-1.0, Math.min(1.0, camDir.y))));
        flyTargetYaw = nearestEquivalentYaw(flyStartYaw,
            (float) Math.toDegrees(Math.atan2(camDir.x, camDir.z)));

        System.out.println("flyToLocation called — this=" + System.identityHashCode(this));
        isFlyingToLocation = true;
        flyProgress = 0.0f;
    }
    /** Fly to a globe-centered overview while allowing the globe to keep spinning. */
    public void flyToGlobeCenter(float distance, Matrix4f globeModel) {
        flyStartPosition = new Vector3f(position);
        flyStartTarget = new Vector3f(target);
        flyStartDistance = this.distance;
        flyStartYaw = yaw;
        flyStartPitch = pitch;
        panOffset.set(0, 0, 0);

        Matrix4f model = globeModel == null ? new Matrix4f() : new Matrix4f(globeModel);
        flyTargetTarget = model.transformPosition(new Vector3f(), new Vector3f());
        Vector3f viewDirection = model.transformDirection(new Vector3f(0, 0, 1), new Vector3f()).normalize();
        flyTargetPosition = new Vector3f(flyTargetTarget).fma(distance, viewDirection);
        flyTargetDistance = distance;

        flyTargetPitch = (float) Math.toDegrees(Math.asin(
            Math.max(-1.0, Math.min(1.0, viewDirection.y))));
        flyTargetYaw = nearestEquivalentYaw(flyStartYaw,
            (float) Math.toDegrees(Math.atan2(viewDirection.x, viewDirection.z)));
        isFlyingToLocation = true;
        flyProgress = 0.0f;
    }

    /**
     * Fly to location with default settings (distance=3.0, angle=45°)
     */
    public void flyToLocation(double lat, double lon) {
        flyToLocation(lat, lon, 3.0f, 45.0f);
    }
    
    /**
     * Update fly animation
     */
    private void updateFlyAnimation(float deltaTime) {
        if (!isFlyingToLocation) return;
        
        flyProgress += deltaTime / flyDuration;
        
        if (flyProgress >= 1.0f) {
            // Set yaw/pitch/distance FIRST
            yaw      = flyTargetYaw;
            pitch    = flyTargetPitch;
            distance = flyTargetDistance;
            target.set(flyTargetTarget);
            position.set(flyTargetPosition);

            // Let updatePosition() derive position mathematically from yaw/pitch/distance
            // This guarantees position matches exactly what ORBIT mode will calculate
            // on the very next frame — zero snap guaranteed.
            updateViewMatrix();

            isFlyingToLocation = false;
            System.out.println("Camera arrived — yaw=" + yaw + " pitch=" + pitch);
            System.out.println("  position: " + position);
            System.out.println("  panOffset: " + panOffset);
        } else {
            // Interpolate with ease in/out
            float t = easeInOutCubic(flyProgress);
            
            // Interpolate position
            position.x = flyStartPosition.x + (flyTargetPosition.x - flyStartPosition.x) * t;
            position.y = flyStartPosition.y + (flyTargetPosition.y - flyStartPosition.y) * t;
            position.z = flyStartPosition.z + (flyTargetPosition.z - flyStartPosition.z) * t;
            
            // Interpolate target
            target.x = flyStartTarget.x + (flyTargetTarget.x - flyStartTarget.x) * t;
            target.y = flyStartTarget.y + (flyTargetTarget.y - flyStartTarget.y) * t;
            target.z = flyStartTarget.z + (flyTargetTarget.z - flyStartTarget.z) * t;
            
            // Interpolate distance, yaw, pitch
            distance = flyStartDistance + (flyTargetDistance - flyStartDistance) * t;
            yaw = flyStartYaw + (flyTargetYaw - flyStartYaw) * t;
            pitch = flyStartPitch + (flyTargetPitch - flyStartPitch) * t;
            
            // Clamp pitch
            pitch = Math.max(-89.0f, Math.min(89.0f, pitch));
            
            // Update view
            updatePosition();
            updateViewMatrix();
        }
    }
    
    private float easeInOutCubic(float t) {
        return t < 0.5f ? 4 * t * t * t : 1 - (float)Math.pow(-2 * t + 2, 3) / 2;
    }

    static float shortestAngleDeltaDegrees(float fromDegrees, float toDegrees) {
        float delta = (toDegrees - fromDegrees) % 360.0f;
        if (delta > 180.0f) delta -= 360.0f;
        if (delta < -180.0f) delta += 360.0f;
        return delta;
    }

    private static float nearestEquivalentYaw(float startYaw, float targetYaw) {
        return startYaw + shortestAngleDeltaDegrees(startYaw, targetYaw);
    }
    
    /**
     * Reset to default Earth view
     */
    public void resetToEarthView() {
        flyToLocation(0, 0, 8.0f, 30.0f);
    }

    public void toggleMode() {
        if (mode == CameraMode.ORBIT) {
            mode = CameraMode.FLY;
            
            Vector3f direction = new Vector3f(target).sub(position).normalize();
            flyYaw = (float) Math.toDegrees(Math.atan2(direction.x, direction.z));
            flyPitch = (float) Math.toDegrees(Math.asin(direction.y));
            
            updateFlyVectors();
            System.out.println(" FLY MODE activated");
        } else {
            mode = CameraMode.ORBIT;
            
            Vector3f toTarget = new Vector3f(target).sub(position);
            distance = toTarget.length();
            distance = Math.max(minDistance, Math.min(maxDistance, distance));
            
            Vector3f dir = new Vector3f(position).sub(target).normalize();
            float horizDist = (float) Math.sqrt(dir.x * dir.x + dir.z * dir.z);
            
            yaw = (float) Math.toDegrees(Math.atan2(dir.x, dir.z));
            pitch = (float) Math.toDegrees(Math.atan2(dir.y, horizDist));
            
            updatePosition();
            System.out.println(" ORBIT MODE activated");
        }
    }

    public void startBlackHoleJourney() {
        isJourneyingToBlackHole = true;
        journeyTime = 0.0f;
        journeyPhase = 0;
        orbitAngle = 0.0f;
        journeyStartPos.set(position);
        mode = CameraMode.FLY;
        System.out.println(" Starting Black Hole Journey - 60 seconds!");
    }
    public boolean isFlyingToLocation() {
        return isFlyingToLocation;
    }
    public void returnToEarth() {
        isJourneyingToBlackHole = false;
        journeyTime = 0.0f;
        journeyPhase = 0;
        resetCamera();
        System.out.println(" Returning to Earth...");
    }

    public void update(MouseInput mouseInput, float deltaTime) {
        
        if (isFlyingToLocation) {
            updateFlyAnimation(deltaTime);
            return;
        }

        if (isResetting) {
            updateCameraReset(deltaTime);
            updateViewMatrix();
            return;
        }
        
        if (isJourneyingToBlackHole) {
            updateBlackHoleJourney(deltaTime);
            updateViewMatrix();
            return;
        }

        if (mode == CameraMode.ORBIT) {
            updateOrbitMode(mouseInput, deltaTime);
        } else {
            updateFlyMode(mouseInput, deltaTime);
        }

        updateViewMatrix();
    }

    private void updateBlackHoleJourney(float deltaTime) {
        journeyTime += deltaTime;

        if (journeyTime <= PHASE_1_DURATION) {
            journeyPhase = 1;
            float t = journeyTime / PHASE_1_DURATION;
            t = t * t * (3.0f - 2.0f * t);

            // Phase 1 — was flat 500.0f
            float arcY = (float) Math.sin(t * Math.PI) * 500.0f * blackHoleVisualScale;

            position.set(
                journeyStartPos.x + (journeyTargetPos.x - journeyStartPos.x) * t,
                journeyStartPos.y + arcY,
                journeyStartPos.z + (journeyTargetPos.z - journeyStartPos.z) * t
            );

            Vector3f dir = new Vector3f(journeyTargetPos).sub(position).normalize();
            flyYaw = (float) Math.toDegrees(Math.atan2(dir.x, dir.z));
            flyPitch = (float) Math.toDegrees(Math.asin(dir.y));
            updateFlyVectors();
        } else if (journeyTime <= PHASE_1_DURATION + PHASE_2_DURATION) {
            journeyPhase = 2;
            float phaseTime = journeyTime - PHASE_1_DURATION;
            float t = phaseTime / PHASE_2_DURATION;

            orbitAngle = t * 450.0f;
            float angleRad = (float) Math.toRadians(orbitAngle);

            // Phase 2 — was 300.0f / 100.0f / 80.0f
            float orbitRadius = (300.0f - t * 100.0f) * blackHoleVisualScale;
            float orbitHeight = 80.0f * blackHoleVisualScale * (float) Math.sin(t * Math.PI * 2.0f);

            position.set(
                journeyTargetPos.x + orbitRadius * (float) Math.cos(angleRad),
                journeyTargetPos.y + orbitHeight,
                journeyTargetPos.z + orbitRadius * (float) Math.sin(angleRad)
            );

            Vector3f dir = new Vector3f(journeyTargetPos).sub(position).normalize();
            flyYaw = (float) Math.toDegrees(Math.atan2(dir.x, dir.z));
            flyPitch = (float) Math.toDegrees(Math.asin(dir.y));
            updateFlyVectors();
        } else if (journeyTime <= TOTAL_DURATION) {
            journeyPhase = 3;
            float phaseTime = journeyTime - PHASE_1_DURATION - PHASE_2_DURATION;
            float t = phaseTime / PHASE_3_DURATION;
            t = t * t * t;

            // Phase 3 — was +200/+40/0 and +60/0/+20
            Vector3f phaseStart = new Vector3f(
                journeyTargetPos.x + 200.0f * blackHoleVisualScale,
                journeyTargetPos.y + 40.0f * blackHoleVisualScale,
                journeyTargetPos.z
            );
            Vector3f phaseEnd = new Vector3f(
                journeyTargetPos.x + 60.0f * blackHoleVisualScale,
                journeyTargetPos.y,
                journeyTargetPos.z + 20.0f * blackHoleVisualScale
            );

            position.set(
                phaseStart.x + (phaseEnd.x - phaseStart.x) * t,
                phaseStart.y + (phaseEnd.y - phaseStart.y) * t,
                phaseStart.z + (phaseEnd.z - phaseStart.z) * t
            );

            Vector3f dir = new Vector3f(journeyTargetPos).sub(position).normalize();
            flyYaw = (float) Math.toDegrees(Math.atan2(dir.x, dir.z));
            flyPitch = (float) Math.toDegrees(Math.asin(dir.y));
            updateFlyVectors();
        } else {
            isJourneyingToBlackHole = false;
            journeyPhase = 0;
            System.out.println(" Journey complete! Press R to return to Earth.");
        }
    }

    private void updateOrbitMode(MouseInput mouseInput, float deltaTime) {
        if (mouseInput.isLeftButtonPressed()) {
            float delta = mouseInput.getDisplVec().x * 0.18f;
            yaw += delta;

            float beforePitch = pitch;
            pitch -= mouseInput.getDisplVec().y * 0.18f;
            pitch = Math.max(-80.0f, Math.min(80.0f, pitch));

            
        }

        if (mouseInput.isRightButtonPressed()) {
            Vector3f right = new Vector3f();
            Vector3f actualUp = new Vector3f();
            getViewDirection().cross(up, right).normalize();
            right.cross(getViewDirection(), actualUp).normalize();

            panOffset.add(right.mul(-mouseInput.getDisplVec().x * panSpeed * distance * 0.01f));
            panOffset.add(actualUp.mul(mouseInput.getDisplVec().y * panSpeed * distance * 0.01f));
        }

        float scrollDelta = mouseInput.getScrollDelta();
        if (scrollDelta != 0) {
            distance *= (float) Math.pow(0.9f, scrollDelta);
            distance = Math.max(minDistance, Math.min(maxDistance, distance));
        }

        updatePosition();
    }

    private void updateFlyMode(MouseInput mouseInput, float deltaTime) {
        float mouseDeltaX = mouseInput.getDisplVec().x;
        float mouseDeltaY = mouseInput.getDisplVec().y;

        if (Math.abs(mouseDeltaX) > 0.01f || Math.abs(mouseDeltaY) > 0.01f) {
            flyYaw -= mouseDeltaX * mouseSensitivity;
            flyPitch -= mouseDeltaY * mouseSensitivity;
            flyPitch = Math.max(-80.0f, Math.min(80.0f, flyPitch));
            updateFlyVectors();
        }

        float scrollDelta = mouseInput.getScrollDelta();
        if (scrollDelta != 0) {
            moveSpeed += scrollDelta * 10.0f;
            moveSpeed = Math.max(1.0f, Math.min(500.0f, moveSpeed));
        }
    }

    public void processKeyboard(int key, float deltaTime, boolean isPressed) {
        if (mode == CameraMode.ORBIT) {
            if (isPressed) {
                processOrbitKeyboard(key, deltaTime);
            }
        } else {
            processFlyKeyboard(key, deltaTime, isPressed);
        }
    }

    private void processOrbitKeyboard(int key, float deltaTime) {
        float rotationAmount = rotationSpeed * deltaTime;
        float zoomAmount = keyboardZoomSpeed * deltaTime;

        // ✅ FIXED: Using expression switch (Java 14+)
        switch (key) {
            case 265 -> pitch = Math.max(-80.0f, Math.min(80.0f, pitch + rotationAmount));
            case 264 -> pitch = Math.max(-80.0f, Math.min(80.0f, pitch - rotationAmount));
            case 263 -> yaw -= rotationAmount;
            case 262 -> yaw += rotationAmount;
            case 87 -> {
                distance -= zoomAmount;
                distance = Math.max(minDistance, distance);
            }
            case 83 -> {
                distance += zoomAmount;
                distance = Math.min(maxDistance, distance);
            }
            case 81 -> roll -= rotationAmount;
            case 69 -> roll += rotationAmount;
            case 82 -> resetCamera();
            case 65 -> panLeft(deltaTime);
            case 68 -> panRight(deltaTime);
            default -> {}
        }
        updatePosition();
    }

    private void processFlyKeyboard(int key, float deltaTime, boolean isPressed) {
        if (key == 340) {
            isSprinting = isPressed;
            return;
        }

        if (!isPressed) {
            return;
        }

        float speed = moveSpeed * deltaTime * (isSprinting ? sprintMultiplier : 1.0f);

        // ✅ FIXED: Using expression switch
        switch (key) {
            case 87 -> position.add(new Vector3f(frontVector).mul(speed));
            case 83 -> position.sub(new Vector3f(frontVector).mul(speed));
            case 65 -> position.sub(new Vector3f(rightVector).mul(speed));
            case 68 -> position.add(new Vector3f(rightVector).mul(speed));
            case 32 -> position.add(new Vector3f(up).mul(speed));
            case 341 -> position.sub(new Vector3f(up).mul(speed));
            case 82 -> resetCamera();
            default -> {}
        }
    }

    public void resetCamera() {
        isResetting = true;
        resetProgress = 0.0f;
        resetStartPos.set(position);
        resetStartYaw = (mode == CameraMode.ORBIT) ? yaw : flyYaw;
        resetStartPitch = (mode == CameraMode.ORBIT) ? pitch : flyPitch;
        resetStartRoll = roll;
        resetStartDistance = distance;
        
        isJourneyingToBlackHole = false;
        journeyTime = 0.0f;
        
        System.out.println(" Resetting camera...");
    }

    // ✅ FIXED: Method is now used in update()
    private void updateCameraReset(float deltaTime) {
        final float RESET_DURATION = 1.0f;
        
        resetProgress += deltaTime / RESET_DURATION;
        
        if (resetProgress >= 1.0f) {
            resetProgress = 1.0f;
            isResetting = false;
            
            position.set(0.0f, 0.0f, 25.0f);
            distance = 25.0f;  // ✅ FIXED: Using 'distance' not 'orbitDistance'
            yaw = 0.0f;         // ✅ FIXED: Using 'yaw' not 'orbitYaw'
            pitch = 20.0f;      // ✅ FIXED: Using 'pitch' not 'orbitPitch'
            roll = 0.0f;
            flyYaw = 0.0f;
            flyPitch = 0.0f;
            panOffset.set(0, 0, 0);
            
            if (mode == CameraMode.FLY) {
                mode = CameraMode.ORBIT;
                System.out.println(" Camera mode: ORBIT");
            }
            
            updateFlyVectors();
            updatePosition();
            System.out.println(" Camera reset complete!");
            return;
        }
        
        float t = resetProgress;
        t = 1.0f - (1.0f - t) * (1.0f - t);
        
        Vector3f targetPos = new Vector3f(0.0f, 0.0f, 25.0f);
        position.set(
            resetStartPos.x + (targetPos.x - resetStartPos.x) * t,
            resetStartPos.y + (targetPos.y - resetStartPos.y) * t,
            resetStartPos.z + (targetPos.z - resetStartPos.z) * t
        );
        
        distance = resetStartDistance + (25.0f - resetStartDistance) * t;
        yaw = resetStartYaw + (0.0f - resetStartYaw) * t;
        pitch = resetStartPitch + (20.0f - resetStartPitch) * t;
        roll = resetStartRoll + (0.0f - resetStartRoll) * t;
        
        flyYaw = resetStartYaw + (0.0f - resetStartYaw) * t;
        flyPitch = resetStartPitch + (0.0f - resetStartPitch) * t;
        updateFlyVectors();
        
        panOffset.lerp(new Vector3f(0, 0, 0), t);
        updatePosition();
    }

    private void updateFlyVectors() {
        float yawRad = (float) Math.toRadians(flyYaw);
        float pitchRad = (float) Math.toRadians(flyPitch);

        frontVector.x = (float) (Math.cos(pitchRad) * Math.sin(yawRad));
        frontVector.y = (float) Math.sin(pitchRad);
        frontVector.z = (float) (Math.cos(pitchRad) * Math.cos(yawRad));
        frontVector.normalize();

        rightVector = new Vector3f(frontVector).cross(cameraUpFor(frontVector)).normalize();
    }

    private void updatePosition() {
        if (mode == CameraMode.FLY) {
            return;
        }

        float yawRad = (float) Math.toRadians(yaw);
        float pitchRad = (float) Math.toRadians(pitch);

        position.x = target.x + distance * (float) (Math.cos(pitchRad) * Math.sin(yawRad));
        position.y = target.y + distance * (float) Math.sin(pitchRad);
        position.z = target.z + distance * (float) (Math.cos(pitchRad) * Math.cos(yawRad));

        position.add(panOffset);
    }

    private void updateViewMatrix() {
        if (mode == CameraMode.ORBIT) {
            Vector3f lookTarget = new Vector3f(target).add(panOffset);
            Vector3f direction = new Vector3f(lookTarget).sub(position).normalize();
            viewMatrix.identity().lookAt(position, lookTarget, cameraUpFor(direction));
            if (roll != 0.0f) {
                viewMatrix.rotate((float) Math.toRadians(roll),
                        new Vector3f(target).sub(position).normalize());
            }
        } else {
            Vector3f lookTarget = new Vector3f(position).add(frontVector);
            viewMatrix.identity().lookAt(position, lookTarget, cameraUpFor(frontVector));
        }
    }

    private Vector3f cameraUpFor(Vector3f viewDirection) {
        Vector3f direction = new Vector3f(viewDirection).normalize();
        if (Math.abs(direction.dot(up)) > 0.999f) return new Vector3f(0.0f, 0.0f, 1.0f);
        return new Vector3f(up);
    }

    private Vector3f getViewDirection() {
        return new Vector3f(target).sub(position).normalize();
    }

    private void panLeft(float dt) {
        Vector3f right = new Vector3f();
        getViewDirection().cross(cameraUpFor(getViewDirection()), right).normalize();
        panOffset.add(right.mul(-panSpeed * 100.0f * dt));
    }

    private void panRight(float dt) {
        Vector3f right = new Vector3f();
        getViewDirection().cross(cameraUpFor(getViewDirection()), right).normalize();
        panOffset.add(right.mul(panSpeed * 100.0f * dt));
    }

    public void updateProjection(int w, int h) {
        projectionWidth = w;
        projectionHeight = h;
        projectionMatrix.identity().perspective(
                (float) Math.toRadians(fov),
                (float) w / h,
                nearPlane,
                farPlane);
    }

    void logCameraDiagnostic(MouseInput mouseInput) {
        if (!Boolean.getBoolean("climasim.debug.camera") || cameraDiagnosticFrames >= 10) return;
        cameraDiagnosticFrames++;
        float[] viewValues = new float[16];
        viewMatrix.get(viewValues);
        float aspect = projectionHeight == 0 ? Float.NaN : (float) projectionWidth / projectionHeight;
        System.out.printf(
            "[CAMERA-TRANSFORM] sample=%d position=(%.5f, %.5f, %.5f) target=(%.5f, %.5f, %.5f) pan=(%.5f, %.5f, %.5f) distance=%.5f yaw=%.5f pitch=%.5f viewport=%dx%d aspect=%.6f mouse=(left:%s right:%s delta:%.3f,%.3f scroll:%.3f) view=%s%n",
            cameraDiagnosticFrames,
            position.x, position.y, position.z,
            target.x, target.y, target.z,
            panOffset.x, panOffset.y, panOffset.z,
            distance, getYaw(), getPitch(), projectionWidth, projectionHeight, aspect,
            mouseInput.isLeftButtonPressed(), mouseInput.isRightButtonPressed(),
            mouseInput.getDisplVec().x, mouseInput.getDisplVec().y, mouseInput.getScrollDelta(),
            java.util.Arrays.toString(viewValues));
    }

    public Matrix4f getViewMatrix() {
        return viewMatrix;
    }
    
    public Matrix4f getProjectionMatrix() {
        return projectionMatrix;
    }

    public ViewSnapshot captureViewSnapshot() { return new ViewSnapshot(this); }

    public void restoreViewSnapshot(ViewSnapshot snapshot) {
        if (snapshot == null) return;
        mode = snapshot.mode;
        position.set(snapshot.position);
        target.set(snapshot.target);
        panOffset.set(snapshot.panOffset);
        distance = snapshot.distance;
        yaw = snapshot.yaw;
        pitch = snapshot.pitch;
        roll = snapshot.roll;
        flyYaw = snapshot.flyYaw;
        flyPitch = snapshot.flyPitch;
        isFlyingToLocation = false;
        isResetting = false;
        isJourneyingToBlackHole = false;
        isSprinting = false;
        if (mode == CameraMode.FLY) updateFlyVectors();
        updateViewMatrix();
    }
    
    public Vector3f getPosition() {
        return position;
    }

    /** Re-centres orbit mode on a world-space point, preserving the approach side. */
    public void focusAtWorldPoint(Vector3f worldPoint, float orbitDistance) {
        if (worldPoint == null || !Float.isFinite(worldPoint.x)
                || !Float.isFinite(worldPoint.y) || !Float.isFinite(worldPoint.z)) return;

        Vector3f outward = new Vector3f(position).sub(worldPoint);
        if (outward.lengthSquared() < 1.0e-6f) outward.set(worldPoint);
        if (outward.lengthSquared() < 1.0e-6f || !Float.isFinite(outward.lengthSquared()))
            outward.set(0.0f, 0.0f, 1.0f);
        outward.normalize();

        isFlyingToLocation = false;
        isJourneyingToBlackHole = false;
        isResetting = false;
        mode = CameraMode.ORBIT;
        target.set(worldPoint);
        panOffset.zero();
        distance = Math.max(minDistance, Math.min(maxDistance, orbitDistance));
        yaw = (float) Math.toDegrees(Math.atan2(outward.x, outward.z));
        pitch = (float) Math.toDegrees(Math.asin(Math.max(-1.0f, Math.min(1.0f, outward.y))));
        roll = 0.0f;
        updatePosition();
        updateViewMatrix();
    }

    /** World-space camera axes, derived from the inverted view matrix —
     *  same technique already used in getRayDirection() and Globe's shader
     *  setup. Used to build a plane facing the camera for particle formations. */
    public Vector3f getRightVector() {
        Matrix4f invView = new Matrix4f(viewMatrix).invert();
        return new Vector3f(invView.m00(), invView.m01(), invView.m02()).normalize();
    }

    public Vector3f getUpVector() {
        Matrix4f invView = new Matrix4f(viewMatrix).invert();
        return new Vector3f(invView.m10(), invView.m11(), invView.m12()).normalize();
    }

    public Vector3f getForwardVector() {
        Matrix4f invView = new Matrix4f(viewMatrix).invert();
        // JOML stores matrix columns as mX0/mX1/mX2; local -Z is world -column 2.
        return new Vector3f(-invView.m20(), -invView.m21(), -invView.m22()).normalize();
    }
    
    public CameraMode getMode() {
        return mode;
    }
    
    public float getMoveSpeed() {
        return moveSpeed;
    }
    
    public boolean isSprinting() {
        return isSprinting;
    }

    public float getYaw() {
        return mode == CameraMode.ORBIT ? yaw : flyYaw;
    }

    public float getPitch() {
        return mode == CameraMode.ORBIT ? pitch : flyPitch;
    }

    public void setYaw(float newYaw) {
        if (mode == CameraMode.ORBIT) {
            this.yaw = newYaw;
        } else {
            this.flyYaw = newYaw;
        }
    }

    public void setPitch(float newPitch) {
        // Exact pole views are safe because updateViewMatrix selects a fallback
        // up vector when the view direction is parallel to world up.
        newPitch = Math.max(-90.0f, Math.min(90.0f, newPitch));
        
        if (mode == CameraMode.ORBIT) {
            this.pitch = newPitch;
        } else {
            this.flyPitch = newPitch;
        }
        updateFlyVectors();  // Update direction vectors
    }

    public void updateCameraMatrices() {
        updatePosition();
        updateViewMatrix();
    }

    public void setPosition(float x, float y, float z) {
        position.set(x, y, z);
        updateViewMatrix();
    }
    public float getDistance() {
        return distance;
    }
    
    public void setDistance(float newDistance) {
        this.distance = Math.max(minDistance, Math.min(maxDistance, newDistance));
        if (mode == CameraMode.ORBIT) {
            updatePosition();
        }
    }

    public Vector3f getPanOffset() {
        return new Vector3f(panOffset);
    }
/**
 * Get ray direction from screen coordinates (for particle picking)
 * Add this method to your Camera class
 */
    public Vector3f getRayDirection(double mouseX, double mouseY, int screenWidth, int screenHeight) {
        // Convert screen coordinates to normalized device coordinates (-1 to 1)
        float x = (float) ((2.0 * mouseX) / screenWidth - 1.0);
        float y = (float) (1.0 - (2.0 * mouseY) / screenHeight);
        
        // Create ray in clip space
        Vector4f rayClip = new Vector4f(x, y, -1.0f, 1.0f);
        
        // Convert to eye space
        Matrix4f invProj = new Matrix4f(projectionMatrix).invert();
        Vector4f rayEye = invProj.transform(rayClip);
        rayEye.z = -1.0f;
        rayEye.w = 0.0f;
        
        // Convert to world space
        Matrix4f invView = new Matrix4f(viewMatrix).invert();
        Vector4f rayWorld = invView.transform(rayEye);
        
        // Normalize
        Vector3f rayDir = new Vector3f(rayWorld.x, rayWorld.y, rayWorld.z);
        rayDir.normalize();
        
        return rayDir;
    }

    public void setPanOffset(Vector3f offset) {
        this.panOffset.set(offset);
        if (mode == CameraMode.ORBIT) {
            updatePosition();
        }
    }

    public void setPanOffset(float x, float y, float z) {
        this.panOffset.set(x, y, z);
        if (mode == CameraMode.ORBIT) {
            updatePosition();
        }
    }
    public void setMode(Camera.CameraMode newMode) {
        this.mode = newMode;
        updatePosition();
        updateViewMatrix();
    }
}
