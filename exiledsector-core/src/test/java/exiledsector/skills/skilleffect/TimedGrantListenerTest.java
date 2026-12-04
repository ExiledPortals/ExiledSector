package exiledsector.skills.skilleffect;

import com.fs.starfarer.api.combat.ShipAPI;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class TimedGrantListenerTest {

    private static final class RecordingGrants extends TimedGrantListener<String> {
        private final List<String> expired = new ArrayList<>();
        private int changes;

        private RecordingGrants(ShipAPI grantedShip) {
            super(grantedShip);
        }

        @Override
        protected void grantsChanged() {
            changes++;
        }

        @Override
        protected void expired(String grant) {
            expired.add(grant);
        }
    }

    @Test
    void eachGrantExpiresOnItsOwnTimerAndTheChangeIsReported() {
        ShipAPI ship = mock(ShipAPI.class);
        RecordingGrants listener = new RecordingGrants(ship);
        listener.grant("short", 2f);
        listener.grant("long", 5f);

        listener.advance(3f);

        assertEquals(List.of("long"), listener.grants());
        assertEquals(List.of("short"), listener.expired);
        assertEquals(3, listener.changes);
        verify(ship, never()).removeListener(listener);
    }

    @Test
    void advancingWithoutAnExpiryReportsNoChange() {
        RecordingGrants listener = new RecordingGrants(mock(ShipAPI.class));
        listener.grant("grant", 5f);

        listener.advance(1f);

        assertEquals(1, listener.changes);
    }

    @Test
    void renewingAGrantRestartsItsTimer() {
        RecordingGrants listener = new RecordingGrants(mock(ShipAPI.class));
        String grant = "grant";
        listener.grant(grant, 2f);
        listener.advance(1.5f);

        listener.renew(grant, 2f);
        listener.advance(1.5f);

        assertEquals(List.of(grant), listener.grants());
    }

    @Test
    void droppingTheOldestGrantKeepsTheNewer() {
        RecordingGrants listener = new RecordingGrants(mock(ShipAPI.class));
        listener.grant("old", 5f);
        listener.grant("new", 5f);

        listener.dropOldestGrant();

        assertEquals(List.of("new"), listener.grants());
    }

    @Test
    void theListenerRemovesItselfOnceNoGrantIsLeft() {
        ShipAPI ship = mock(ShipAPI.class);
        RecordingGrants listener = new RecordingGrants(ship);
        listener.grant("grant", 1f);

        listener.advance(1f);

        verify(ship).removeListener(listener);
    }
}
