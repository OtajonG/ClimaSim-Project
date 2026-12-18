package com.climasim.visualization;

/** CPU reference for the finite, aspect-correct screen-space lensing shader math. */
public final class BlackHoleLensingMath {
    private static final float MIN_RADIUS = 1.0e-6f;

    private BlackHoleLensingMath() {}

    public record Weights(float photonRing, float lensedArch) {}

    public static Weights evaluate(float ndcX, float ndcY, float centerX, float centerY,
                                   float aspect, float shadowRadius) {
        if (!Float.isFinite(ndcX) || !Float.isFinite(ndcY)
                || !Float.isFinite(centerX) || !Float.isFinite(centerY)
                || !Float.isFinite(aspect) || !Float.isFinite(shadowRadius)
                || aspect <= 0.0f || shadowRadius <= 0.0f) {
            return new Weights(0.0f, 0.0f);
        }

        float px = (ndcX - centerX) * aspect;
        float py = ndcY - centerY;
        float radius = (float) Math.hypot(px, py);
        float safeShadow = Math.max(shadowRadius, MIN_RADIUS);
        float ringWidth = Math.max(safeShadow * 0.014f, MIN_RADIUS);
        float ringDelta = (radius - safeShadow * 1.055f) / ringWidth;
        float photon = (float) Math.exp(-0.5f * ringDelta * ringDelta);

        float archWidth = Math.max(safeShadow * 0.046f, MIN_RADIUS);
        float archDelta = (radius - safeShadow * 1.72f) / archWidth;
        float verticalFraction = Math.abs(py) / Math.max(radius, MIN_RADIUS);
        float endpointBlend = 0.42f + 0.58f * smoothstep(0.0f, 0.8f, verticalFraction);
        float arch = (float) Math.exp(-0.5f * archDelta * archDelta) * endpointBlend;
        return new Weights(photon, arch);
    }

    private static float smoothstep(float edge0, float edge1, float value) {
        float t = Math.max(0.0f, Math.min(1.0f, (value - edge0) / (edge1 - edge0)));
        return t * t * (3.0f - 2.0f * t);
    }
}
