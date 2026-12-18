package com.climasim.ui;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class UiLayoutBoundsTest {
    @Test
    void railsAndPanelsStayInsideViewportAtSupportedSizes() {
        for (float[] size : new float[][] {{1280.0f, 720.0f}, {1920.0f, 1080.0f}}) {
            UILayoutManager.Layout layout = UILayoutManager.compute(size[0], size[1]);
            UILayoutManager.Rect topBar = new UILayoutManager.Rect(
                0.0f, 0.0f, size[0], UILayoutManager.TOP_BAR_HEIGHT);

            assertTrue(layout.leftPrimary.y >= layout.topSafeY);
            assertTrue(layout.leftInsight.y >= layout.leftPrimary.bottom());
            assertTrue(layout.leftPrimary.bottom() <= size[1] - UILayoutManager.OUTER_MARGIN);
            assertTrue(layout.leftInsight.bottom() <= size[1] - UILayoutManager.OUTER_MARGIN);
            assertTrue(layout.rightRail.y >= layout.topSafeY);
            assertFalse(layout.leftPrimary.intersects(topBar));
            assertFalse(layout.leftInsight.intersects(layout.leftPrimary));
            assertFalse(layout.leftPrimary.intersects(layout.centerViewport));
            assertFalse(layout.leftInsight.intersects(layout.centerViewport));

            for (UILayoutManager.Rect docked : new UILayoutManager.Rect[] {
                    layout.rightRail, layout.dockHeader, layout.rightContent}) {
                assertTrue(layout.rightRail.contains(docked), "docked panel must fit in right rail");
                assertFalse(docked.intersects(layout.centerViewport),
                    "docked panel must leave center globe viewport clear");
                assertTrue(docked.y >= layout.topSafeY);
            }

            for (int count = 2; count <= 3; count++) {
                float avail = layout.leftPrimary.width - 32.0f;
                float gap = 8.0f;
                float button = UILayoutManager.buttonWidth(avail, count, gap);
                assertTrue(button > 0.0f);
                assertTrue(button * count + gap * (count - 1) <= avail + 1e-4f);
            }

            assertTrue(UILayoutManager.EXIT_BUTTON_WIDTH > 0.0f,
                "top navigation must reserve width for its Exit button");
            assertTrue(UILayoutManager.TOP_BAR_RIGHT_GROUP_WIDTH
                    == UILayoutManager.RESET_BUTTON_WIDTH + UILayoutManager.WELCOME_BUTTON_WIDTH
                        + UILayoutManager.EXIT_BUTTON_WIDTH + 2.0f * UILayoutManager.TOP_BAR_BUTTON_GAP
                        + 2.0f * UILayoutManager.TOP_BAR_EDGE_PADDING,
                "Reset, Welcome, and Exit must all fit in the reserved right navigation group");
            assertTrue(UILayoutManager.TOP_BAR_RIGHT_GROUP_WIDTH < size[0],
                "right navigation controls must fit at supported viewport widths");
            float exitLeft = UILayoutManager.exitButtonLeft(size[0]);
            assertTrue(exitLeft >= 0.0f && exitLeft + UILayoutManager.EXIT_BUTTON_WIDTH
                    <= size[0] - UILayoutManager.TOP_BAR_EDGE_PADDING + 1.0e-4f,
                "Exit stays inside the top bar at every application mode");
            assertTrue(UILayoutManager.topBarRightGroupStart(size[0]) >= 0.0f);

            float backToGlobeWidth = UILayoutManager.measuredNavButtonWidth(92.0f, 1.18f);
            float spaceJourneyWidth = UILayoutManager.measuredNavButtonWidth(96.0f, 1.18f);
            float leftModeGroup = backToGlobeWidth + spaceJourneyWidth
                + UILayoutManager.TOP_BAR_BUTTON_GAP;
            assertTrue(leftModeGroup < UILayoutManager.topBarRightGroupStart(size[0]),
                "measured Space/Kessler navigation labels must not overlap the reserved Exit group");
            assertTrue(backToGlobeWidth >= 92.0f && spaceJourneyWidth >= 96.0f,
                "long mode labels receive width based on measured text rather than fixed clipping widths");
        }
    }
}
