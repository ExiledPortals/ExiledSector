package exiledsector.skills.skilleffect.special;

import com.fs.starfarer.api.combat.ArmorGridAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SacrificeListenerTest {

    private static ShipAPI ship(int owner, boolean automated) {
        ShipAPI ship = mock(ShipAPI.class);
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        when(variant.hasHullMod(HullMods.AUTOMATED)).thenReturn(automated);
        when(ship.getVariant()).thenReturn(variant);
        when(ship.getOwner()).thenReturn(owner);
        when(ship.isAlive()).thenReturn(true);
        return ship;
    }

    private static ArmorGridAPI grid(ShipAPI ship, float maxArmorInCell, float... cellArmor) {
        ArmorGridAPI grid = mock(ArmorGridAPI.class);
        when(grid.getGrid()).thenReturn(new float[cellArmor.length][1]);
        when(grid.getMaxArmorInCell()).thenReturn(maxArmorInCell);
        for (int x = 0; x < cellArmor.length; x++) {
            when(grid.getArmorValue(x, 0)).thenReturn(cellArmor[x]);
        }
        when(ship.getArmorGrid()).thenReturn(grid);
        return grid;
    }

    @Test
    void onlyLivingCrewedAlliedWarshipsReceiveTheSacrifice() {
        ShipAPI fallen = ship(0, false);
        ShipAPI fighter = ship(0, false);
        when(fighter.isFighter()).thenReturn(true);
        ShipAPI hulk = ship(0, false);
        when(hulk.isHulk()).thenReturn(true);

        assertTrue(SacrificeListener.isCrewedAlly(fallen, ship(0, false)));
        assertFalse(SacrificeListener.isCrewedAlly(fallen, ship(1, false)));
        assertFalse(SacrificeListener.isCrewedAlly(fallen, ship(0, true)));
        assertFalse(SacrificeListener.isCrewedAlly(fallen, fallen));
        assertFalse(SacrificeListener.isCrewedAlly(fallen, fighter));
        assertFalse(SacrificeListener.isCrewedAlly(fallen, hulk));
    }

    @Test
    void restoreAddsAShareOfMaxHullAndArmorWithoutPassingTheMaximum() {
        ShipAPI ally = ship(0, false);
        when(ally.getMaxHitpoints()).thenReturn(1000f);
        when(ally.getHitpoints()).thenReturn(400f);
        ArmorGridAPI grid = grid(ally, 100f, 20f, 95f);

        SacrificeListener.restore(ally, 15f);

        verify(ally).setHitpoints(550f);
        verify(grid).setArmorValue(0, 0, 35f);
        verify(grid).setArmorValue(1, 0, 100f);
        verify(ally).syncWithArmorGridState();
    }

    @Test
    void fullHealthAlliesStayAtTheirMaximum() {
        ShipAPI ally = ship(0, false);
        when(ally.getMaxHitpoints()).thenReturn(1000f);
        when(ally.getHitpoints()).thenReturn(1000f);
        ArmorGridAPI grid = grid(ally, 100f, 100f);

        SacrificeListener.restore(ally, 15f);

        verify(ally).setHitpoints(1000f);
        verify(grid).setArmorValue(0, 0, 100f);
    }

    @Test
    void nothingIsRestoredWithoutARestorePercent() {
        ShipAPI ally = ship(0, false);

        SacrificeListener.restore(ally, 0f);

        verify(ally, never()).setHitpoints(anyFloat());
        verify(ally, never()).getArmorGrid();
    }
}
