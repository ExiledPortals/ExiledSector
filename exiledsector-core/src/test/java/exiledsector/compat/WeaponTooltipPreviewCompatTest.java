package exiledsector.compat;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.persistence.ShipRecords;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestPerson;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class WeaponTooltipPreviewCompatTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private final PersonAPI refitCaptain = TestPerson.officer().build();
    private FleetMemberAPI refitMember;
    private CampaignFleetAPI playerFleet;
    private ShipSkillData refitRecord;

    @BeforeEach
    void setUp() {
        refitMember = TestMember.member("refit_ship").hullId("eagle").captain(refitCaptain).build();
        playerFleet = TestFleet.fleet().player().members(refitMember).build();
        refitRecord = new ShipSkillData();
        refitRecord.getAllocatedNodeIds().add("eagle_flux_node");
        ShipSkillDataManager.put("refit_ship", refitRecord);
    }

    @Test
    void previewCopyOfTheRefitShipRunsACopyOfItsTree() {
        FleetMemberAPI previewMember = previewCopy("eagle", refitCaptain);

        ShipSkillData previewRecord = WeaponTooltipPreviewCompat.refitRecordFor(previewMember, refitMember);

        assertNotSame(refitRecord, previewRecord);
        assertEquals(refitRecord.getAllocatedNodeIds(), previewRecord.getAllocatedNodeIds());
    }

    @Test
    void previewCopyKeepsItsRecordUntilTheRefitTreeChanges() {
        FleetMemberAPI previewMember = previewCopy("eagle", refitCaptain);
        ShipSkillData firstRecord = WeaponTooltipPreviewCompat.refitRecordFor(previewMember, refitMember);

        assertSame(firstRecord, WeaponTooltipPreviewCompat.refitRecordFor(previewMember, refitMember));
        refitRecord.markChanged();
        assertNotSame(firstRecord, WeaponTooltipPreviewCompat.refitRecordFor(previewMember, refitMember));
    }

    @Test
    void shipInTheFleetIsNoPreviewCopy() {
        FleetMemberAPI fleetMember = previewCopy("eagle", refitCaptain);
        playerFleet.getFleetData().addFleetMember(fleetMember);

        assertNull(WeaponTooltipPreviewCompat.refitRecordFor(fleetMember, refitMember));
    }

    @Test
    void shipWithAnotherCaptainOrHullIsNoPreviewCopy() {
        assertNull(WeaponTooltipPreviewCompat.refitRecordFor(previewCopy("eagle", TestPerson.officer().build()), refitMember));
        assertNull(WeaponTooltipPreviewCompat.refitRecordFor(previewCopy("falcon", refitCaptain), refitMember));
    }

    @Test
    void previewCopyOutsideTheRefitScreenRunsNoTree() {
        FleetMemberAPI previewMember = previewCopy("eagle", refitCaptain);

        assertNull(WeaponTooltipPreviewCompat.refitRecordFor(previewMember));
        game.enableMods(WeaponTooltipPreviewCompat.MOD_ID);
        assertEquals(0, ShipRecords.resolve(previewMember, previewMember.getVariant()).getAllocatedNodeIds().size());
    }

    private FleetMemberAPI previewCopy(String hullId, PersonAPI captain) {
        return TestMember.member("preview_copy_" + hullId).hullId(hullId).captain(captain).fleetData(playerFleet.getFleetData()).build();
    }
}
