package exiledsector.ui.decoration;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import exiledsector.effects.SkillTreeHullMod;
import exiledsector.persistence.ShipRecords;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ShipPartViewsTest {

    @Test
    void theDisplayCopyDropsModulesTheShipRecordAndTheTreeHullModWithoutTouchingTheShip() {
        ShipVariantAPI ship = mock(ShipVariantAPI.class);
        ShipVariantAPI copy = mock(ShipVariantAPI.class);
        when(ship.clone()).thenReturn(copy);
        Map<String, String> stationModules = new LinkedHashMap<>(Map.of("MS0001", "module_variant"));
        when(copy.getStationModules()).thenReturn(stationModules);
        when(copy.getModuleSlots()).thenReturn(List.of("MS0001"));
        Set<String> tags = new LinkedHashSet<>(List.of(ShipRecords.SHIP_TAG_PREFIX + "ship-1", "other_tag"));
        when(copy.getTags()).thenReturn(tags);
        doAnswer(invocation -> tags.remove(invocation.<String>getArgument(0))).when(copy).removeTag(org.mockito.ArgumentMatchers.anyString());

        assertSame(copy, ShipPartViews.displayCopy(ship));

        verify(copy).setModuleVariant("MS0001", null);
        assertTrue(stationModules.isEmpty());
        assertEquals(Set.of("other_tag"), tags);
        verify(copy).removePermaMod(SkillTreeHullMod.ID);
        verify(ship, never()).removePermaMod(SkillTreeHullMod.ID);
    }
}
