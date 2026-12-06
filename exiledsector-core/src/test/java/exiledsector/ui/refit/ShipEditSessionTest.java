package exiledsector.ui.refit;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import exiledsector.persistence.ShipRecords;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShipEditSessionTest {

    private static final String MODULE_RECORD_ID = ShipRecords.moduleRecordId("parent", "WS0001");

    @Test
    void onlyAModuleRecordShownOnAnUntaggedModuleSharesItsParentsTree() {
        ShipVariantAPI sharingModule = TestVariant.create();
        ShipVariantAPI moduleWithOwnTree = TestVariant.variant().tags(ShipRecords.SHIP_TAG_PREFIX + MODULE_RECORD_ID).build();
        ShipVariantAPI dockedShip = TestVariant.variant().tags(ShipRecords.SHIP_TAG_PREFIX + "docked").build();

        assertTrue(ShipEditSession.sharesParentTree(TestMember.member(MODULE_RECORD_ID).build(), sharingModule));
        assertFalse(ShipEditSession.sharesParentTree(TestMember.member(MODULE_RECORD_ID).build(), moduleWithOwnTree));
        assertFalse(ShipEditSession.sharesParentTree(TestMember.member("docked").build(), dockedShip));
    }
}
