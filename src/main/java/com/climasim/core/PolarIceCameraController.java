package com.climasim.core;

public class PolarIceCameraController {
    private Camera camera;
    private boolean isFlying = false;
    private float flyProgress = 0.0f;
    private static final float FLY_DURATION = 2.0f;
    
    private float sourceDistance;
    private float sourceYaw;
    private float sourcePitch;
    
    private float targetDistance;
    private float targetYaw;
    private float targetPitch;
    
    private static final float POLE_VIEW_DISTANCE = 1.5f;
    
    public PolarIceCameraController(Camera camera) {
        this.camera = camera;
    }
    
    public void flyToNorthPole() {
        System.out.println(" Flying to NORTH POLE...");
        
        sourceDistance = camera.getDistance();
        sourceYaw = camera.getYaw();
        sourcePitch = camera.getPitch();
        
        targetDistance = POLE_VIEW_DISTANCE;
        targetYaw = 0.0f;
        // Camera orbit pitch is positive above the equator (+Y), negative below (-Y).
        targetPitch = 90.0f;
        
        isFlying = true;
        flyProgress = 0.0f;
        
        System.out.println("   Source: distance=" + sourceDistance + ", yaw=" + sourceYaw + ", pitch=" + sourcePitch);
        System.out.println("   Target: distance=" + targetDistance + ", yaw=" + targetYaw + ", pitch=" + targetPitch);
    }
    
    public void flyToSouthPole() {
        System.out.println(" Flying to SOUTH POLE...");
        
        sourceDistance = camera.getDistance();
        sourceYaw = camera.getYaw();
        sourcePitch = camera.getPitch();
        
        targetDistance = POLE_VIEW_DISTANCE;
        targetYaw = 0.0f;
        targetPitch = -90.0f;
        
        isFlying = true;
        flyProgress = 0.0f;
        
        System.out.println("   Source: distance=" + sourceDistance + ", yaw=" + sourceYaw + ", pitch=" + sourcePitch);
        System.out.println("   Target: distance=" + targetDistance + ", yaw=" + targetYaw + ", pitch=" + targetPitch);
    }
    
    // ✅ FIXED: Stop updating camera after animation completes
    public void update(float deltaTime) {
        if (!isFlying) return;  // Don't do ANYTHING if not flying
        
        flyProgress = Math.min(1.0f, flyProgress + deltaTime / FLY_DURATION);
        float t = smoothStep(flyProgress);
        
        float distance = lerp(sourceDistance, targetDistance, t);
        float yaw = lerpAngle(sourceYaw, targetYaw, t);
        float pitch = lerpAngle(sourcePitch, targetPitch, t);
        
        // Only update if still flying
        camera.setDistance(distance);
        camera.setYaw(yaw);
        camera.setPitch(pitch);
        camera.updateCameraMatrices();

        if (flyProgress >= 1.0f) {
            isFlying = false;
            System.out.println(" Arrived at pole!");
        }
    }
    
    public boolean isFlying() {
        return isFlying;
    }
    
    public void stop() {
        isFlying = false;
    }
    
    private float smoothStep(float t) {
        return t * t * (3.0f - 2.0f * t);
    }
    
    private float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }
    
    private float lerpAngle(float a, float b, float t) {
        float diff = b - a;
        while (diff > 180.0f) diff -= 360.0f;
        while (diff < -180.0f) diff += 360.0f;
        return a + diff * t;
    }
}
