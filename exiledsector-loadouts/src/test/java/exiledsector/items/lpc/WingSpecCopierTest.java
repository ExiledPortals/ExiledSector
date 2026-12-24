package exiledsector.items.lpc;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI.ShipTypeHints;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import com.fs.starfarer.api.loading.WingRole;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WingSpecCopierTest {

    @Test
    void aCopyTakesEveryFieldUnderItsOwnIdWithItsOwnTagsAndNoAutofitCaches() throws Throwable {
        FakeWingSpec base = FakeWingSpec.wing("broadsword_wing", WingRole.FIGHTER).tagged("leader_no_swarm").costing(8f).cachingAutofit("fighter");
        UnlockedLpcFixtures.install(base);

        FighterWingSpecAPI copy = WingSpecCopier.copy(base, "exiledSector_wing_aaa");

        assertEquals("exiledSector_wing_aaa", copy.getId());
        assertEquals("broadsword_wing", base.getId());
        assertEquals(WingRole.FIGHTER, copy.getRole());
        assertEquals(3, copy.getNumFighters());
        assertEquals(8f, copy.getOpCost(null));
        assertEquals(base.getBaseValue(), copy.getBaseValue());
        assertNotSame(base.getTags(), copy.getTags());
        assertEquals(base.getTags(), copy.getTags());
        assertNull(copy.getAutofitCategory());
        assertNull(copy.getAutofitCategoriesInPriorityOrder());

        copy.addTag("no_drop");
        copy.setRange(100f);

        assertFalse(base.hasTag("no_drop"));
        assertTrue(copy.hasTag("no_drop"));
        assertEquals(4000f, base.getRange());
    }

    @Test
    void aCopyFliesItsOwnHiddenFighterOnACopyOfTheBaseHull() throws Throwable {
        ShipHullSpecAPI broadswordHull = TestHullSpec.hullSpec("broadsword").hullName("Broadsword").hullSize(HullSize.FIGHTER).tags("fighter_tag").build();
        FakeWingSpec base = FakeWingSpec.wing("broadsword_wing", WingRole.FIGHTER)
                .withVariant(TestVariant.variant().hullVariantId("broadsword_Fighter").hullSpec(broadswordHull).tags("variant_tag").build());
        UnlockedLpcFixtures.InstalledTables tables = UnlockedLpcFixtures.install(base);

        FighterWingSpecAPI copy = WingSpecCopier.copy(base, "exiledSector_wing_aaa");

        ShipVariantAPI fighter = copy.getVariant();
        assertEquals("exiledSector_fighter_aaa", copy.getVariantId());
        assertSame(fighter, tables.fighters().find("exiledSector_fighter_aaa"));
        assertEquals("exiledSector_fighter_aaa", fighter.getHullVariantId());
        assertEquals("broadsword_wing_variant", base.getVariantId());
        assertSame(broadswordHull, base.getVariant().getHullSpec());
        assertNotSame(broadswordHull, fighter.getHullSpec());
        assertEquals("broadsword", fighter.getHullSpec().getHullId());
        assertEquals("broadsword", fighter.getHullSpec().getBaseHullId());
        assertEquals("Broadsword Wing", copy.getWingName());
        assertTrue(fighter.hasTag("variant_tag"));
        assertTrue(fighter.getHullSpec().hasTag("fighter_tag"));
        PrivateFighters.HIDING_TAGS.forEach(tag -> {
            assertTrue(fighter.hasTag(tag), tag);
            assertTrue(fighter.getHullSpec().hasTag(tag), tag);
            assertFalse(base.getVariant().hasTag(tag), tag);
            assertFalse(broadswordHull.hasTag(tag), tag);
        });
        assertTrue(fighter.getHullSpec().getHints().contains(ShipTypeHints.HIDE_IN_CODEX));
        assertFalse(broadswordHull.getHints().contains(ShipTypeHints.HIDE_IN_CODEX));
    }

    @Test
    void aWingWhoseHullCannotBeCopiedFliesItsBaseFighterAndLaterCopiesDoNotRetry() throws Throwable {
        FakeWingSpec base = FakeWingSpec.wing("broadsword_wing", WingRole.FIGHTER);
        UnlockedLpcFixtures.InstalledTables tables = UnlockedLpcFixtures.install(base);
        int[] copyAttempts = {0};
        PrivateFighters.useHullCopier(baseHull -> {
            copyAttempts[0]++;
            return baseHull;
        });

        FighterWingSpecAPI firstCopy = WingSpecCopier.copy(base, "exiledSector_wing_aaa");
        FighterWingSpecAPI secondCopy = WingSpecCopier.copy(base, "exiledSector_wing_bbb");

        assertEquals(base.getVariantId(), firstCopy.getVariantId());
        assertEquals(base.getVariantId(), secondCopy.getVariantId());
        assertEquals("exiledSector_wing_aaa", firstCopy.getId());
        assertNull(tables.fighters().find("exiledSector_fighter_aaa"));
        assertEquals(1, copyAttempts[0]);
    }
}