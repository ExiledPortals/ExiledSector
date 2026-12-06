package exiledsector.ui.exoship;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExoshipVoyageTest {

    private static final float FRAME = 1f / 60f;
    private static final List<ExoshipVoyage.Anchor> FAR_APART = List.of(new ExoshipVoyage.Anchor(0f, 0f, false),
            new ExoshipVoyage.Anchor(6000f, 0f, false), new ExoshipVoyage.Anchor(0f, 8000f, false));

    private static final class RecordedEvents implements ExoshipVoyage.Events {
        final List<String> names = new ArrayList<>();
        boolean launchedAtChargeUp = true;
        ExoshipVoyage voyage;
        float departedX;
        float departedY;
        float arrivedX;
        float arrivedY;

        @Override
        public void chargingUp(float shipX, float shipY) {
            names.add("chargingUp");
            launchedAtChargeUp = voyage != null && voyage.escortsLaunched();
        }

        @Override
        public void departed(float shipX, float shipY, float headingX, float headingY) {
            names.add("departed");
            departedX = shipX;
            departedY = shipY;
        }

        @Override
        public void arrived(float shipX, float shipY, float headingX, float headingY) {
            names.add("arrived");
            arrivedX = shipX;
            arrivedY = shipY;
        }

        int count(String name) {
            return (int) names.stream().filter(name::equals).count();
        }
    }

    private static ExoshipVoyage.Anchor nearestAnchor(List<ExoshipVoyage.Anchor> anchors, ExoshipVoyage voyage) {
        ExoshipVoyage.Anchor nearest = anchors.get(0);
        for (ExoshipVoyage.Anchor anchor : anchors) {
            if (distanceTo(anchor, voyage) < distanceTo(nearest, voyage)) {
                nearest = anchor;
            }
        }
        return nearest;
    }

    private static float distanceTo(ExoshipVoyage.Anchor anchor, ExoshipVoyage voyage) {
        return (float) Math.hypot(voyage.shipX() - anchor.x(), voyage.shipY() - anchor.y());
    }

    private static float distanceToAnchor(List<ExoshipVoyage.Anchor> anchors, ExoshipVoyage voyage) {
        return distanceTo(nearestAnchor(anchors, voyage), voyage);
    }

    private static void runUntil(ExoshipVoyage voyage, BooleanSupplier condition, float maxSeconds) {
        for (float elapsed = 0f; elapsed < maxSeconds; elapsed += FRAME) {
            voyage.advance(FRAME);
            if (condition.getAsBoolean()) {
                return;
            }
        }
    }

    private static void flyOneJump(ExoshipVoyage voyage, RecordedEvents events) {
        int arrivals = events.count("arrived");
        runUntil(voyage, () -> events.count("arrived") > arrivals, ExoshipVoyage.JUMP_INTERVAL_SECONDS + 10f);
        runUntil(voyage, () -> voyage.speedLevel() == 0f, 10f);
    }

    @Test
    void theShipStartsInOrbitAroundOneOfTheNotables() {
        ExoshipVoyage voyage = new ExoshipVoyage(FAR_APART, new Random(1), new RecordedEvents());

        assertTrue(voyage.hasRoute());
        assertTrue(voyage.escortsLaunched());
        assertEquals(0f, voyage.speedLevel());
        assertEquals(ExoshipVoyage.ORBIT_RADIUS, distanceToAnchor(FAR_APART, voyage), 0.01f);
        assertTrue(voyage.isVisible());
    }

    @Test
    void withinThirtySecondsTheShipTurnsBurnsWarpsAndSettlesIntoOrbitAroundAnotherNotable() {
        RecordedEvents events = new RecordedEvents();
        ExoshipVoyage voyage = new ExoshipVoyage(FAR_APART, new Random(2), events);
        ExoshipVoyage.Anchor start = nearestAnchor(FAR_APART, voyage);

        runUntil(voyage, () -> !voyage.escortsLaunched(), ExoshipVoyage.JUMP_INTERVAL_SECONDS + 1f);
        assertFalse(voyage.escortsLaunched());
        assertTrue(events.names.isEmpty());
        runUntil(voyage, () -> events.count("arrived") > 0 && voyage.speedLevel() == 0f, 20f);

        assertEquals(List.of("chargingUp", "departed", "arrived"), events.names);
        assertNotEquals(start, nearestAnchor(FAR_APART, voyage));
        assertEquals(ExoshipVoyage.ORBIT_RADIUS, distanceToAnchor(FAR_APART, voyage), 1f);
    }

    @Test
    void theShipIsOnlyHiddenWhileWarping() {
        RecordedEvents events = new RecordedEvents();
        ExoshipVoyage voyage = new ExoshipVoyage(FAR_APART, new Random(3), events);

        runUntil(voyage, () -> events.count("departed") > 0, ExoshipVoyage.JUMP_INTERVAL_SECONDS + 10f);
        assertFalse(voyage.isVisible());
        assertEquals(1f, voyage.warpLevel());
        runUntil(voyage, () -> events.count("arrived") > 0, 5f);
        assertTrue(voyage.isVisible());
    }

    @Test
    void escortsAreAllAboardWhenTheShipWarpsAndFlyOutAgainAfterItArrives() {
        RecordedEvents events = new RecordedEvents();
        ExoshipVoyage voyage = new ExoshipVoyage(FAR_APART, new Random(5), events);
        events.voyage = voyage;
        ExoshipEscorts escorts = new ExoshipEscorts();
        float launchLevelAtDeparture = -1f;
        float launchLevelAtArrival = -1f;
        float settleSeconds = ExoshipEscorts.DEPART_GAP_SECONDS * (ExoshipEscorts.MAX_ESCORTS - 1)
                + ExoshipEscorts.departSeconds(null);
        boolean recalled = false;
        boolean relaunchedBeforeArrival = false;
        for (float elapsed = 0f; elapsed < ExoshipVoyage.JUMP_INTERVAL_SECONDS * 2f; elapsed += FRAME) {
            int eventsBefore = events.names.size();
            voyage.advance(FRAME);
            escorts.advance(FRAME, voyage.escortsLaunched());
            recalled |= !voyage.escortsLaunched();
            relaunchedBeforeArrival |= recalled && voyage.escortsLaunched() && events.count("arrived") == 0;
            if (events.names.size() > eventsBefore && events.names.get(events.names.size() - 1).equals("departed")) {
                launchLevelAtDeparture = highestEscortLevel(escorts);
            }
            if (events.names.size() > eventsBefore && events.names.get(events.names.size() - 1).equals("arrived")) {
                launchLevelAtArrival = highestEscortLevel(escorts);
            }
            if (launchLevelAtArrival >= 0f && voyage.speedLevel() == 0f) {
                break;
            }
        }
        for (float settle = 0f; settle < settleSeconds; settle += FRAME) {
            voyage.advance(FRAME);
            escorts.advance(FRAME, voyage.escortsLaunched());
        }

        assertEquals(0f, launchLevelAtDeparture);
        assertEquals(0f, launchLevelAtArrival);
        assertFalse(events.launchedAtChargeUp);
        assertFalse(relaunchedBeforeArrival);
        for (int escortIndex = 0; escortIndex < ExoshipEscorts.MAX_ESCORTS; escortIndex++) {
            assertEquals(1f, escorts.escortLevel(escortIndex));
        }
    }

    private static float highestEscortLevel(ExoshipEscorts escorts) {
        float highest = 0f;
        for (int escortIndex = 0; escortIndex < ExoshipEscorts.MAX_ESCORTS; escortIndex++) {
            highest = Math.max(highest, escorts.escortLevel(escortIndex));
        }
        return highest;
    }

    @Test
    void outsideTheWarpTheShipNeverJumpsMoreThanItsTopSpeedInOneFrame() {
        ExoshipVoyage voyage = new ExoshipVoyage(FAR_APART, new Random(4), new RecordedEvents());
        float previousX = voyage.shipX();
        float previousY = voyage.shipY();
        float topSpeed = ExoshipVoyage.ORBIT_SPEED + ExoshipVoyage.BURN_ACCELERATION * ExoshipVoyage.BURN_SECONDS
                + 2f * ExoshipVoyage.APPROACH_DISTANCE / ExoshipVoyage.ARRIVAL_SECONDS;
        for (float elapsed = 0f; elapsed < 80f; elapsed += FRAME) {
            boolean visibleBefore = voyage.isVisible();
            voyage.advance(FRAME);
            boolean warpInvolved = !visibleBefore || !voyage.isVisible();
            float step = (float) Math.hypot(voyage.shipX() - previousX, voyage.shipY() - previousY);
            assertTrue(warpInvolved || step <= topSpeed * FRAME * 1.05f, "jumped " + step + " after " + elapsed + " seconds");
            previousX = voyage.shipX();
            previousY = voyage.shipY();
        }
    }

    @Test
    void theWarpCarriesTheShipAcrossTheTreeFasterThanItCouldFly() {
        RecordedEvents events = new RecordedEvents();
        ExoshipVoyage voyage = new ExoshipVoyage(FAR_APART, new Random(5), events);

        runUntil(voyage, () -> events.count("arrived") > 0, ExoshipVoyage.JUMP_INTERVAL_SECONDS + 10f);

        float warpDistance = (float) Math.hypot(events.arrivedX - events.departedX, events.arrivedY - events.departedY);
        assertTrue(warpDistance > ExoshipVoyage.MIN_JUMP_DISTANCE - ExoshipVoyage.APPROACH_DISTANCE * 3f, "warped " + warpDistance);
    }

    @Test
    void destinationsAtLeastTheMinimumJumpAwayAreChosenWhenThereAreAny() {
        List<ExoshipVoyage.Anchor> anchors = List.of(new ExoshipVoyage.Anchor(0f, 0f, false), new ExoshipVoyage.Anchor(300f, 0f, false),
                new ExoshipVoyage.Anchor(9000f, 0f, false));
        for (int seed = 0; seed < 20; seed++) {
            RecordedEvents events = new RecordedEvents();
            ExoshipVoyage voyage = new ExoshipVoyage(anchors, new Random(seed), events);
            ExoshipVoyage.Anchor start = nearestAnchor(anchors, voyage);
            flyOneJump(voyage, events);
            ExoshipVoyage.Anchor end = nearestAnchor(anchors, voyage);
            float jump = (float) Math.hypot(end.x() - start.x(), end.y() - start.y());
            assertTrue(jump >= ExoshipVoyage.MIN_JUMP_DISTANCE, "seed " + seed + " jumped only " + jump);
        }
    }

    @Test
    void theShipAlternatesBetweenCoreAndNonCoreNotables() {
        List<ExoshipVoyage.Anchor> anchors = List.of(new ExoshipVoyage.Anchor(0f, 0f, true), new ExoshipVoyage.Anchor(3000f, 0f, true),
                new ExoshipVoyage.Anchor(9000f, 0f, false), new ExoshipVoyage.Anchor(0f, 9000f, false));
        for (int seed = 0; seed < 20; seed++) {
            RecordedEvents events = new RecordedEvents();
            ExoshipVoyage voyage = new ExoshipVoyage(anchors, new Random(seed), events);
            for (int jump = 0; jump < 4; jump++) {
                boolean startedAtCore = nearestAnchor(anchors, voyage).core();
                flyOneJump(voyage, events);
                assertNotEquals(startedAtCore, nearestAnchor(anchors, voyage).core(), "seed " + seed + " jump " + jump);
            }
        }
    }

    @Test
    void aLoneNotableKeepsTheShipInOrbitForever() {
        RecordedEvents events = new RecordedEvents();
        List<ExoshipVoyage.Anchor> lone = List.of(new ExoshipVoyage.Anchor(50f, 50f, false));
        ExoshipVoyage voyage = new ExoshipVoyage(lone, new Random(6), events);

        for (int frame = 0; frame < 60 * 90; frame++) {
            voyage.advance(FRAME);
        }

        assertTrue(voyage.escortsLaunched());
        assertEquals(ExoshipVoyage.ORBIT_RADIUS, distanceToAnchor(lone, voyage), 0.01f);
        assertTrue(events.names.isEmpty());
    }

    @Test
    void withoutNotablesThereIsNoRoute() {
        ExoshipVoyage voyage = new ExoshipVoyage(List.of(), new Random(7), new RecordedEvents());

        voyage.advance(1f);

        assertFalse(voyage.hasRoute());
    }

    @Test
    void anglesWrapTheShortWayRound() {
        assertEquals(20f, ExoshipVoyage.angleBetween(350f, 10f), 1e-4f);
        assertEquals(-20f, ExoshipVoyage.angleBetween(10f, 350f), 1e-4f);
    }
}
