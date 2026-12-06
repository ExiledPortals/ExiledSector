package exiledsector.skills.skilleffect.special;

import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.testkit.TestShip;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;

class SacrificeWardTest {

    private static ShipAPI ally(List<Object> listeners) {
        ShipAPI ally = TestShip.ship().build();
        when(ally.getListeners(SacrificeWard.class)).thenAnswer(invocation -> listeners.stream()
                .filter(SacrificeWard.class::isInstance).map(SacrificeWard.class::cast).toList());
        doAnswer(invocation -> listeners.add(invocation.getArgument(0))).when(ally).addListener(any());
        doAnswer(invocation -> listeners.remove(invocation.getArgument(0))).when(ally).removeListener(any());
        return ally;
    }

    private static float appliedPercent(ShipAPI ally) {
        return (ally.getMutableStats().getHullDamageTakenMult().getMultStatMod(SacrificeWard.MOD_ID).getValue() - 1f) * 100f;
    }

    @Test
    void overlappingSacrificesApplyTheStrongestReductionForOnlyItsOwnDuration() {
        List<Object> listeners = new ArrayList<>();
        ShipAPI ally = ally(listeners);

        SacrificeWard first = SacrificeWard.refresh(ally, -15f, 20f);
        first.advance(15f);
        SacrificeWard second = SacrificeWard.refresh(ally, -10f, 20f);

        assertSame(first, second);
        assertEquals(-15f, appliedPercent(ally), 1e-4f);
        second.advance(10f);
        assertEquals(-10f, appliedPercent(ally), 1e-4f);
        assertEquals(1, listeners.size());

        SacrificeWard.refresh(ally, -20f, 20f);
        assertEquals(-20f, appliedPercent(ally), 1e-4f);
    }

    @Test
    void aPositiveGrantStillAppliesAsTheOneFurthestFromZero() {
        List<Object> listeners = new ArrayList<>();
        ShipAPI ally = ally(listeners);

        SacrificeWard ward = SacrificeWard.refresh(ally, 10f, 20f);
        assertEquals(10f, appliedPercent(ally), 1e-4f);

        SacrificeWard.refresh(ally, 25f, 5f);
        assertEquals(25f, appliedPercent(ally), 1e-4f);
        ward.advance(5f);
        assertEquals(10f, appliedPercent(ally), 1e-4f);
    }

    @Test
    void theWardEndsAfterItsDurationAndRemovesItself() {
        List<Object> listeners = new ArrayList<>();
        ShipAPI ally = ally(listeners);

        SacrificeWard ward = SacrificeWard.refresh(ally, -15f, 20f);
        ward.advance(20f);

        assertEquals(0, listeners.size());
        assertNull(ally.getMutableStats().getHullDamageTakenMult().getMultStatMod(SacrificeWard.MOD_ID));
    }
}
