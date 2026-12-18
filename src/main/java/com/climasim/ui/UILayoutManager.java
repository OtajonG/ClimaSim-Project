package com.climasim.ui;

/** Pure responsive geometry for the ImGui navigation bar and three-zone workspace. */
public final class UILayoutManager {
    public static final float TOP_BAR_HEIGHT = 48.0f;
    public static final float RESET_BUTTON_WIDTH = 154.0f;
    public static final float WELCOME_BUTTON_WIDTH = 92.0f;
    public static final float EXIT_BUTTON_WIDTH = 62.0f;
    public static final float TOP_BAR_BUTTON_GAP = 8.0f;
    public static final float TOP_BAR_EDGE_PADDING = 12.0f;
    public static final float TOP_BAR_RIGHT_GROUP_WIDTH = RESET_BUTTON_WIDTH + WELCOME_BUTTON_WIDTH
        + EXIT_BUTTON_WIDTH + 2.0f * TOP_BAR_BUTTON_GAP + 2.0f * TOP_BAR_EDGE_PADDING;
    public static final float TOP_GAP = 12.0f;
    public static final float OUTER_MARGIN = 14.0f;
    public static final float CENTER_GAP = 16.0f;
    public static final float RAIL_GAP = 10.0f;

    public static final class Rect {
        public final float x;
        public final float y;
        public final float width;
        public final float height;

        public Rect(float x, float y, float width, float height) {
            this.x = x;
            this.y = y;
            this.width = Math.max(0.0f, width);
            this.height = Math.max(0.0f, height);
        }

        public float right() { return x + width; }
        public float bottom() { return y + height; }

        public boolean intersects(Rect other) {
            return x < other.right() && right() > other.x
                && y < other.bottom() && bottom() > other.y;
        }

        public boolean contains(Rect other) {
            return other.x >= x && other.y >= y
                && other.right() <= right() && other.bottom() <= bottom();
        }
    }

    public static final class Layout {
        public final float viewportX;
        public final float viewportY;
        public final float viewportWidth;
        public final float viewportHeight;
        public final float topSafeY;
        public final Rect leftPrimary;
        public final Rect leftInsight;
        public final Rect centerViewport;
        public final Rect rightRail;
        public final Rect dockHeader;
        public final Rect rightContent;

        private Layout(float viewportX, float viewportY, float viewportWidth, float viewportHeight,
                       float topSafeY, Rect leftPrimary, Rect leftInsight, Rect centerViewport,
                       Rect rightRail, Rect dockHeader, Rect rightContent) {
            this.viewportX = viewportX;
            this.viewportY = viewportY;
            this.viewportWidth = viewportWidth;
            this.viewportHeight = viewportHeight;
            this.topSafeY = topSafeY;
            this.leftPrimary = leftPrimary;
            this.leftInsight = leftInsight;
            this.centerViewport = centerViewport;
            this.rightRail = rightRail;
            this.dockHeader = dockHeader;
            this.rightContent = rightContent;
        }
    }

    private Layout current = compute(0.0f, 0.0f, 1280.0f, 720.0f);

    public void update(float viewportX, float viewportY, float viewportWidth, float viewportHeight) {
        current = compute(viewportX, viewportY, viewportWidth, viewportHeight);
    }

    public Layout get() { return current; }

    public static Layout compute(float viewportWidth, float viewportHeight) {
        return compute(0.0f, 0.0f, viewportWidth, viewportHeight);
    }

    public static Layout compute(float viewportX, float viewportY,
                                 float viewportWidth, float viewportHeight) {
        float w = Math.max(1.0f, viewportWidth);
        float h = Math.max(TOP_BAR_HEIGHT + TOP_GAP + 1.0f, viewportHeight);
        float topSafeY = viewportY + TOP_BAR_HEIGHT + TOP_GAP;
        float bottom = viewportY + h - OUTER_MARGIN;

        float leftWidth = clamp(w * 0.23f, 320.0f, 380.0f);
        float rightWidth = clamp(w * 0.25f, 340.0f, 420.0f);
        float minimumCenterWidth = 240.0f;
        float maximumRails = w - 2.0f * (OUTER_MARGIN + CENTER_GAP) - minimumCenterWidth;
        if (leftWidth + rightWidth > maximumRails) {
            float available = Math.max(1.0f, maximumRails);
            float ratio = leftWidth / (leftWidth + rightWidth);
            leftWidth = available * ratio;
            rightWidth = available - leftWidth;
        }

        float leftX = viewportX + OUTER_MARGIN;
        float rightX = viewportX + w - OUTER_MARGIN - rightWidth;
        float centerX = leftX + leftWidth + CENTER_GAP;
        float centerRight = rightX - CENTER_GAP;
        float railHeight = Math.max(1.0f, bottom - topSafeY);
        float primaryHeight = Math.min(400.0f, Math.max(250.0f, railHeight * 0.56f));
        primaryHeight = Math.min(primaryHeight, railHeight);

        Rect leftPrimary = new Rect(leftX, topSafeY, leftWidth, primaryHeight);
        float insightY = leftPrimary.bottom() + RAIL_GAP;
        Rect leftInsight = new Rect(leftX, insightY, leftWidth, Math.max(0.0f, bottom - insightY));
        Rect center = new Rect(centerX, topSafeY, Math.max(0.0f, centerRight - centerX), railHeight);
        Rect rightRail = new Rect(rightX, topSafeY, rightWidth, railHeight);
        Rect header = new Rect(rightX, topSafeY, rightWidth, 48.0f);
        Rect content = new Rect(rightX, header.bottom() + 6.0f,
            rightWidth, Math.max(0.0f, bottom - header.bottom() - 6.0f));

        return new Layout(viewportX, viewportY, w, h, topSafeY,
            leftPrimary, leftInsight, center, rightRail, header, content);
    }

    public static float buttonWidth(float availableWidth, int buttonCount, float itemSpacing) {
        if (buttonCount <= 0) return 0.0f;
        return Math.max(0.0f,
            (availableWidth - Math.max(0, buttonCount - 1) * Math.max(0.0f, itemSpacing))
                / buttonCount);
    }

    /** Conservative top-bar width from measured glyph width, font scale, and ImGui frame padding. */
    public static float measuredNavButtonWidth(float textWidth, float fontScale) {
        if (!Float.isFinite(textWidth) || !Float.isFinite(fontScale)) return 64.0f;
        return Math.max(64.0f, (float) Math.ceil(Math.max(0.0f, textWidth)
            * Math.max(1.0f, fontScale) + 24.0f));
    }

    public static float exitButtonLeft(float viewportWidth) {
        return Math.max(0.0f, viewportWidth - TOP_BAR_EDGE_PADDING - EXIT_BUTTON_WIDTH);
    }

    public static float topBarRightGroupStart(float viewportWidth) {
        return Math.max(0.0f, viewportWidth - TOP_BAR_RIGHT_GROUP_WIDTH + TOP_BAR_EDGE_PADDING);
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
