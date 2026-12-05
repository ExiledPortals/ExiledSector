package exiledsector.skills.skilleffect.special;

import com.fs.starfarer.api.combat.ShipAPI;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class FighterOverrideTest {

    private static ShipAPI enemyFighter(boolean wisp) {
        ShipAPI fighter = mock(ShipAPI.class, RETURNS_DEEP_STUBS);
        when(fighter.isAlive()).thenReturn(true);
        when(fighter.getOwner()).thenReturn(1);
        when(fighter.isFighter()).thenReturn(true);
        when(fighter.getHullStyleId()).thenReturn("MIDLINE");
        when(fighter.getVariant().hasHullMod(FighterOverride.WISP_HULL_MOD)).thenReturn(wisp);
        return fighter;
    }

    @Test
    void wispsCannotBeOverriddenLikeInSotf() {
        ShipAPI attacker = mock(ShipAPI.class);
        when(attacker.getOwner()).thenReturn(0);

        assertTrue(FighterOverride.isValidTarget(attacker, enemyFighter(false)));
        assertFalse(FighterOverride.isValidTarget(attacker, enemyFighter(true)));
    }
}
