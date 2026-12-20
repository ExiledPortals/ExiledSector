package exiledsector.items;

import exiledsector.skills.SkillTier;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ItemTypeHoldingTierTest {

    @Test
    void hullItemsSitInSocketsAnchorsInStableLocationsAndStarChartsNowhere() {
        assertEquals(SkillTier.SOCKET, ItemType.HULL_ITEM.holdingTier());
        assertEquals(SkillTier.STABLE_LOCATION, ItemType.WORMHOLE_ANCHOR.holdingTier());
        assertNull(ItemType.STAR_CHART.holdingTier());
        assertFalse(ItemType.STAR_CHART.socketable());
        assertTrue(ItemType.HULL_ITEM.heldBy(SkillTier.SOCKET));
        assertFalse(ItemType.HULL_ITEM.heldBy(SkillTier.STABLE_LOCATION));
        assertFalse(ItemType.STAR_CHART.heldBy(null));
    }

    @Test
    void onlyTheTiersAnItemTypeNamesHoldItems() {
        List<SkillTier> holding = Arrays.stream(SkillTier.values()).filter(SkillTier::holdsItem).toList();

        assertEquals(List.of(SkillTier.SOCKET, SkillTier.STABLE_LOCATION), holding);
    }
}
