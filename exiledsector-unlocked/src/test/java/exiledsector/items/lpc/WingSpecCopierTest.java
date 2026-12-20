package exiledsector.items.lpc;

import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import com.fs.starfarer.api.loading.WingRole;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WingSpecCopierTest {

    @Test
    void aCopyTakesEveryFieldUnderItsOwnIdWithItsOwnTagsAndNoAutofitCaches() throws Throwable {
        FakeWingSpec base = FakeWingSpec.wing("broadsword_wing", WingRole.FIGHTER).tagged("leader_no_swarm").costing(8f).cachingAutofit("fighter");

        FighterWingSpecAPI copy = WingSpecCopier.copy(base, "exiledSector_wing_aaa");

        assertEquals("exiledSector_wing_aaa", copy.getId());
        assertEquals("broadsword_wing", base.getId());
        assertEquals(WingRole.FIGHTER, copy.getRole());
        assertEquals(3, copy.getNumFighters());
        assertEquals(8f, copy.getOpCost(null));
        assertEquals(base.getVariantId(), copy.getVariantId());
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
}
