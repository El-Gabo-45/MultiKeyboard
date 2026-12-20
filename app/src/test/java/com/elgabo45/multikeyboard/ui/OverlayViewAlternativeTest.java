package com.elgabo45.multikeyboard.ui;

import static org.junit.Assert.*;

import java.util.Arrays;
import java.util.HashSet;
import org.junit.Test;

public class OverlayViewAlternativeTest {

    @Test
    public void defaultAlternativeSitsDirectlyAboveKey() {
        // 5 columns x 2 rows centered over the key: bottom row, center column.
        assertEquals(7, OverlayView.defaultAlternativeIndex(140f, true, 10f, 5f, 50f, 5, 2, 9));
        assertEquals(7, OverlayView.defaultAlternativeIndex(140f, true, 10f, 5f, 50f, 5, 2, 10));
        // Single-row popup: nearest column to key center.
        assertEquals(1, OverlayView.defaultAlternativeIndex(140f, true, 60f, 5f, 50f, 3, 1, 3));
        assertEquals(4, OverlayView.defaultAlternativeIndex(140f, true, -65f, 5f, 50f, 8, 1, 8));
        // Partial last row clamps to the last existing cell in that row.
        assertEquals(8, OverlayView.defaultAlternativeIndex(240f, true, 10f, 5f, 50f, 5, 2, 9));
        // Popup below key: top row.
        assertEquals(2, OverlayView.defaultAlternativeIndex(140f, false, 10f, 5f, 50f, 5, 2, 9));
    }

    @Test
    public void primaryAlternativeIsPlacedInDefaultCell() {
        String[] comma = {"!", "…", "¿", "¡", ";", ":", "'", "\"", "?"};
        String[] period = {"?", "\"", "¿", "¡", ",", ";", ":", "'", "!", "…"};

        String[] commaGrid = OverlayView.orderWithPrimaryAt(comma, 7);
        assertEquals("…", commaGrid[0]);
        assertEquals("!", commaGrid[7]);
        assertEquals("?", commaGrid[8]);
        assertEquals(
                new HashSet<String>(Arrays.asList(comma)),
                new HashSet<String>(Arrays.asList(commaGrid)));

        String[] periodGrid = OverlayView.orderWithPrimaryAt(period, 7);
        assertEquals("\"", periodGrid[0]);
        assertEquals("?", periodGrid[7]);
        assertEquals("!", periodGrid[8]);
        assertEquals("…", periodGrid[9]);
        assertEquals(
                new HashSet<String>(Arrays.asList(period)),
                new HashSet<String>(Arrays.asList(periodGrid)));
    }

    private static final float LEFT = 10f;
    private static final float TOP = 100f;
    private static final float RIGHT = 270f;
    private static final float BOTTOM = 198f;

    private static int indexAt(float x, float y) {
        return OverlayView.alternativeIndexAt(
                x, y, LEFT, TOP, RIGHT, BOTTOM, 5f, 50f, 44f, 5, 2, 9);
    }

    @Test
    public void touchBelowPopupDoesNotSelectCells() {
        assertEquals(-1, indexAt(140f, 240f));
        assertEquals(-1, indexAt(140f, 198f));
        assertEquals(-1, indexAt(140f, 99f));
        assertEquals(-1, indexAt(12f, 102f));
        assertEquals(-1, indexAt(240f, 171f));
    }

    @Test
    public void touchInsidePopupMapsToDisplayedCell() {
        assertEquals(0, indexAt(40f, 127f));
        assertEquals(2, indexAt(140f, 127f));
        assertEquals(7, indexAt(140f, 171f));
        assertEquals(8, indexAt(190f, 171f));
    }

    @Test
    public void alternativesPopupAlwaysPlacedAboveEvenWithoutRoom() {
        assertEquals(95f, OverlayView.alternativesTop(200f, 98f, 7f, 4f), 0.001f);
        // Clamped to the top instead of flipping below the key.
        assertEquals(4f, OverlayView.alternativesTop(50f, 98f, 7f, 4f), 0.001f);
    }

    @Test
    public void topHeadroomFitsMultiRowPopupAboveTopRowKey() {
        float density = 2f;
        float barHeight = 42f * density;
        float headroom = OverlayView.requiredTopHeadroom(barHeight, density);
        float keyTop = headroom + barHeight + 5f * density;
        float popupHeight = 98f * density;
        float top = OverlayView.alternativesTop(keyTop, popupHeight, 7f * density, 4f * density);
        assertEquals(4f * density, top, 0.001f);
        assertTrue("popup must stay above key", top + popupHeight <= keyTop);

        float hiddenBarHeadroom = OverlayView.requiredTopHeadroom(0f, density);
        float hiddenBarKeyTop = hiddenBarHeadroom + 5f * density;
        float hiddenTop =
                OverlayView.alternativesTop(
                        hiddenBarKeyTop, popupHeight, 7f * density, 4f * density);
        assertEquals(4f * density, hiddenTop, 0.001f);
        assertTrue(
                "popup must stay above key without suggestion bar",
                hiddenTop + popupHeight <= hiddenBarKeyTop);
    }

    @Test
    public void directionalDragMovesRowsAndColumnsFromDefaultCell() {
        // 5 columns x 2 rows, count 9, default bottom row center (index 7).
        assertEquals(7, OverlayView.directionalAlternativeIndex(0, 0, 50, 44, 5, 2, 9, 7));
        assertEquals(6, OverlayView.directionalAlternativeIndex(-50, 0, 50, 44, 5, 2, 9, 7));
        assertEquals(8, OverlayView.directionalAlternativeIndex(50, 0, 50, 44, 5, 2, 9, 7));
        // Moving up selects the row above; moving back down returns to the bottom row.
        assertEquals(2, OverlayView.directionalAlternativeIndex(0, -44, 50, 44, 5, 2, 9, 7));
        assertEquals(1, OverlayView.directionalAlternativeIndex(-50, -44, 50, 44, 5, 2, 9, 7));
        assertEquals(7, OverlayView.directionalAlternativeIndex(0, 0, 50, 44, 5, 2, 9, 7));
        assertEquals(7, OverlayView.directionalAlternativeIndex(0, 44, 50, 44, 5, 2, 9, 7));
        // Clamped to the valid cells in each row.
        assertEquals(5, OverlayView.directionalAlternativeIndex(-500, 0, 50, 44, 5, 2, 9, 7));
        assertEquals(8, OverlayView.directionalAlternativeIndex(500, 0, 50, 44, 5, 2, 9, 7));
        assertEquals(0, OverlayView.directionalAlternativeIndex(-500, -500, 50, 44, 5, 2, 9, 7));
    }

    @Test
    public void upwardMovementStaysOnUpperRowWhileHolding() {
        // Slight jitter while still clearly above the threshold keeps the upper row.
        assertEquals(2, OverlayView.directionalAlternativeIndex(0, -40, 50, 44, 5, 2, 9, 7));
        assertEquals(2, OverlayView.directionalAlternativeIndex(0, -23, 50, 44, 5, 2, 9, 7));
        // It only returns down when the finger itself moves back down.
        assertEquals(7, OverlayView.directionalAlternativeIndex(0, 0, 50, 44, 5, 2, 9, 7));
    }
}
