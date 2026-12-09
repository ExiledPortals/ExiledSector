package exiledsector.ui.node;

import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BeamStrokeTest {

    @Test
    void piecesCoverTheWholeStrokeWithTextureCoordinatesInsideOneTile() {
        float[][] cases = {{100f, 40f, 0f, 0f}, {100f, 40f, 13.5f, 0f}, {250f, 33f, 32.9995f, 9f}, {3f, 40f, 39f, 0f}};
        for (float[] stroke : cases) {
            float length = stroke[0];
            float tile = stroke[1];
            float scroll = stroke[2];
            float maxPiece = stroke[3];
            float start = 0f;
            int pieces = 0;
            while (start < length) {
                float tileStart = BeamStroke.tileStart(start, tile, scroll);
                float end = BeamStroke.pieceEnd(start, tileStart, length, tile, maxPiece);
                float startU = (start - tileStart) / tile;
                float endU = (end - tileStart) / tile;

                assertTrue(end > start, "every piece advances");
                assertTrue(startU >= 0f && endU <= 1.0001f, "texture stays within one tile: " + startU + ".." + endU);
                if (maxPiece > 0f) {
                    assertTrue(end - start <= maxPiece + 0.0001f);
                }
                start = end;
                pieces++;
            }
            assertEquals(length, start, 0.0001f);
            assertTrue(pieces <= length / tile + 2 + (maxPiece > 0f ? length / maxPiece : 0f));
        }
    }

    @Test
    void longStrokesKeepAdvancingDespiteFloatRounding() {
        float tile = 11.2f;
        for (float scroll = 0f; scroll < tile; scroll += 0.37f) {
            float length = 60000f;
            float start = 0f;
            while (start < length) {
                float tileStart = BeamStroke.tileStart(start, tile, scroll);
                float end = BeamStroke.pieceEnd(start, tileStart, length, tile, 0f);
                assertTrue(end > start, "stalled at " + start + " with scroll " + scroll);
                assertTrue(start >= tileStart && end - tileStart <= tile + 4f * Math.ulp(end), "texture stays within one tile at " + start);
                start = end;
            }
        }
    }

    @Test
    void scrollingShiftsWhereTheTilesBreak() {
        assertEquals(0f, BeamStroke.tileStart(0f, 40f, 0f));
        assertEquals(-10f, BeamStroke.tileStart(0f, 40f, 10f));
        assertEquals(30f, BeamStroke.tileStart(30f, 40f, 10f));
        assertEquals(5f, BeamStroke.positiveModulo(-35f, 40f));
    }

    @Test
    void outlinedRingsFollowTheirShapeAndCloseOnThemselves() {
        float[] square = new float[32];
        Arrays.fill(square, 1f);
        for (int i = 0; i < square.length; i += 2) {
            square[i] = 2f;
        }
        BeamStroke.RingPath path = new BeamStroke.RingPath();
        path.set(10f, 20f, 5f, square);
        float[] start = new float[4];
        float[] end = new float[4];
        path.at(0f, start);
        path.at(path.length(), end);

        assertEquals(20f, start[0], 0.001f);
        assertEquals(20f, start[1], 0.001f);
        assertEquals(start[0], end[0], 0.001f);
        assertEquals(start[1], end[1], 0.001f);
        assertTrue(path.length() > 2f * Math.PI * 5f);
    }

    @Test
    void plainRingsAreCircles() {
        BeamStroke.RingPath path = new BeamStroke.RingPath();
        path.set(0f, 0f, 10f, null);
        float[] quarter = new float[4];
        path.at(path.length() / 4f, quarter);

        assertEquals(2f * Math.PI * 10f, path.length(), 0.001f);
        assertEquals(0f, quarter[0], 0.001f);
        assertEquals(10f, quarter[1], 0.001f);
    }

    @Test
    void curvesPassThroughTheirApexAndTrimByLengthAlongTheCurve() {
        BeamStroke.CurvePath curve = new BeamStroke.CurvePath();
        curve.set(0f, 0f, 50f, 40f, 100f, 0f, 0f, 0f);
        float halfway = curve.length() / 2f;
        float[] apex = new float[4];
        curve.at(halfway, apex);

        assertEquals(50f, apex[0], 0.5f);
        assertEquals(20f, apex[1], 0.5f);
        assertEquals(0f, apex[2], 0.02f);
        assertEquals(1f, apex[3], 0.02f);
        assertTrue(curve.length() > 100f);

        BeamStroke.CurvePath trimmed = new BeamStroke.CurvePath();
        trimmed.set(0f, 0f, 50f, 40f, 100f, 0f, 10f, 20f);
        float[] start = new float[4];
        float[] end = new float[4];
        trimmed.at(0f, start);
        trimmed.at(trimmed.length(), end);
        curve.at(10f, apex);

        assertEquals(curve.length() - 30f, trimmed.length(), 0.01f);
        assertEquals(apex[0], start[0], 0.01f);
        assertEquals(apex[1], start[1], 0.01f);
        curve.at(curve.length() - 20f, apex);
        assertEquals(apex[0], end[0], 0.01f);
        assertEquals(apex[1], end[1], 0.01f);
    }

    @Test
    void helixStrandsWindAroundTheLineAtAnEvenWidth() {
        BeamStroke.LinePath line = new BeamStroke.LinePath();
        line.set(0f, 0f, 100f, 0f);
        BeamStroke.Helix helix = new BeamStroke.Helix(5f, 20f, 0f, 0.3f, 1f);
        BeamStroke.HelixPath path = new BeamStroke.HelixPath();
        path.set(line, helix, 10f);
        float[] crest = new float[4];
        float[] crossing = new float[4];
        path.at(-5f, crest);
        path.at(0f, crossing);

        assertEquals(-5f, crest[0], 0.001f);
        assertEquals(5f, crest[1], 0.001f);
        assertEquals(0f, crest[2], 0.001f);
        assertEquals(1f, crest[3], 0.001f);
        assertEquals(0f, crossing[1], 0.001f);
        assertEquals(1f, (float) Math.hypot(crossing[2], crossing[3]), 0.001f);
        assertTrue(crossing[2] > 0f, "the strand leans along its own slope");
        assertEquals(0.3f, path.shade(0f), 0.001f);
        assertEquals(1f, path.shade(10f), 0.001f);
    }

    @Test
    void envelopedHelixLeavesTheMuzzleOnTheLineAndLandsAtItsImpactShare() {
        BeamStroke.LinePath line = new BeamStroke.LinePath();
        line.set(0f, 0f, 300f, 0f);
        BeamStroke.Helix helix = new BeamStroke.Helix(15f, 120f, 0.7f, 0.45f, 0.6f, new BeamStroke.Envelope(45f, 30f, 0.5f));
        BeamStroke.HelixPath path = new BeamStroke.HelixPath();
        path.set(line, helix, 0f);
        float[] muzzle = new float[4];
        float[] middle = new float[4];
        float[] impact = new float[4];
        path.at(0f, muzzle);
        path.at(150f, middle);
        path.at(300f, impact);

        assertEquals(0f, muzzle[1], 0.001f);
        assertEquals(helix.offset(150f), middle[1], 0.001f);
        assertEquals(0.5f * helix.offset(300f), impact[1], 0.001f);
    }

    @Test
    void helixWithoutAnEnvelopeKeepsItsFullAmplitudeEverywhere() {
        BeamStroke.Envelope none = BeamStroke.Envelope.NONE;

        assertEquals(1f, none.share(0f, 100f), 0.0001f);
        assertEquals(1f, none.share(100f, 100f), 0.0001f);
        assertEquals(0f, none.slope(50f, 100f), 0.0001f);
        assertEquals(none, new BeamStroke.Helix(5f, 20f, 0f, 0.3f, 1f).envelope());
    }

    @Test
    void envelopeSlopeMatchesHowFastItsShareChanges() {
        BeamStroke.Envelope envelope = new BeamStroke.Envelope(40f, 40f, 0.25f);
        float step = 0.01f;

        for (float distance : new float[]{10f, 20f, 30f, 170f, 180f, 190f}) {
            float measured = (envelope.share(distance + step, 200f) - envelope.share(distance - step, 200f)) / (2f * step);
            assertEquals(measured, envelope.slope(distance, 200f), 0.001f);
        }
    }

    @Test
    void endShiftMovesOnlyTheImpactEndOntoTheGivenOffset() {
        BeamStroke.Envelope envelope = new BeamStroke.Envelope(40f, 40f, 0.25f).withEndShift(12f);
        float step = 0.01f;

        assertEquals(0f, envelope.shift(100f, 200f), 0.0001f);
        assertEquals(12f, envelope.shift(200f, 200f), 0.0001f);
        for (float distance : new float[]{165f, 180f, 195f}) {
            float measured = (envelope.shift(distance + step, 200f) - envelope.shift(distance - step, 200f)) / (2f * step);
            assertEquals(measured, envelope.shiftSlope(distance, 200f), 0.001f);
        }
    }

    @Test
    void ringPiecesTrackScreenSizeWithinBounds() {
        assertEquals(1f, BeamStroke.ringPiece(12f), 0.0001f);
        assertEquals(8f, BeamStroke.ringPiece(200f), 0.0001f);
        assertEquals(2000f / 45f, BeamStroke.ringPiece(2000f), 0.0001f);
    }
}
