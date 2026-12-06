package exiledsector.ui.refit;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.loading.VariantSource;
import exiledsector.MockShips;
import exiledsector.effects.ModuleVariants;
import exiledsector.persistence.ShipRecords;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShipEditSessionTest {

    private static final String MODULE_RECORD_ID = ShipRecords.moduleRecordId("parent", "WS0001");

    @Test
    void onlyAModuleRecordShownOnAnUntaggedModuleSharesItsParentsTree() {
        ShipVariantAPI sharingModule = ModuleVariants.variant(VariantSource.REFIT);
        ShipVariantAPI moduleWithOwnTree = ModuleVariants.variant(VariantSource.REFIT);
        moduleWithOwnTree.addTag(ShipRecords.SHIP_TAG_PREFIX + MODULE_RECORD_ID);
        ShipVariantAPI dockedShip = ModuleVariants.variant(VariantSource.REFIT);
        dockedShip.addTag(ShipRecords.SHIP_TAG_PREFIX + "docked");

        assertTrue(ShipEditSession.sharesParentTree(MockShips.member(MODULE_RECORD_ID).build(), sharingModule));
        assertFalse(ShipEditSession.sharesParentTree(MockShips.member(MODULE_RECORD_ID).build(), moduleWithOwnTree));
        assertFalse(ShipEditSession.sharesParentTree(MockShips.member("docked").build(), dockedShip));
    }
}
