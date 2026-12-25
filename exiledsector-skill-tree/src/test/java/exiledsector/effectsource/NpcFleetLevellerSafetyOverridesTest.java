package exiledsector.effectsource;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;
import exiledsector.skills.npc.grant.NpcGrants;
import exiledsector.skills.SkillNode;
import exiledsector.skills.TestTrees;
import exiledsector.skills.npc.elite.NpcEliteShips;
import exiledsector.skills.npc.elite.TestEliteAuras;
import exiledsector.skills.npc.identity.NpcSafetyOverrides;
import exiledsector.skills.npc.record.NpcTreeTag;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcFleetLevellerSafetyOverridesTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private FleetMemberAPI auraShip;
    private FleetMemberAPI plainShip;
    private CampaignFleetAPI fleet;

    @BeforeEach
    void setUp() throws Exception {
        TestEliteAuras.register();
        auraShip = cruiserWithSafetyOverrides("aura");
        plainShip = cruiserWithSafetyOverrides("plain");
        fleet = TestFleet.fleet().faction("hegemony").members(auraShip, plainShip).build();
        NpcGrants.writer(NpcEliteShips.ORIGIN).memberAura("aura", TestEliteAuras.DISCIPLINE).writeTo(fleet);
    }

    @Test
    void safetyOverridesAreImpossibleOnAShipCarryingAnEliteAura() {
        assertFalse(NpcSafetyOverrides.possibleOn(fleet.getMemoryWithoutUpdate(), auraShip));
        assertTrue(NpcSafetyOverrides.possibleOn(fleet.getMemoryWithoutUpdate(), plainShip));
    }

    @Test
    void applyingATreeStripsSafetyOverridesFromAnEliteAuraShipOnly() {
        SkillNode root = TestTrees.root("root_1", "Root");
        String treeTag = NpcTreeTag.encode(TestTrees.allocated(root, TestTrees.small("plain_node", "root_1")), null);

        NpcFleetLeveller.apply(fleet.getMemoryWithoutUpdate(), auraShip, treeTag);
        NpcFleetLeveller.apply(fleet.getMemoryWithoutUpdate(), plainShip, treeTag);

        assertFalse(auraShip.getVariant().hasHullMod(HullMods.SAFETYOVERRIDES));
        assertTrue(plainShip.getVariant().hasHullMod(HullMods.SAFETYOVERRIDES));
    }

    private static FleetMemberAPI cruiserWithSafetyOverrides(String memberId) {
        return TestMember.member(memberId).hullSize(HullSize.CRUISER).variant(TestVariant.variant().mods(HullMods.SAFETYOVERRIDES).build()).build();
    }
}
