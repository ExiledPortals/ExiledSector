package exiledsector.skills.npc.flux;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.skills.npc.grant.NpcGrantOrigin;
import exiledsector.skills.npc.grant.NpcGrants;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTreeDomain;
import exiledsector.skills.SkillTier;
import exiledsector.skills.TestTrees;
import exiledsector.skills.npc.elite.NpcEliteShips;
import exiledsector.skills.npc.elite.TestEliteAuras;
import exiledsector.skills.npc.record.NpcTreeRecords;
import exiledsector.skills.npc.record.NpcTreeTag;
import exiledsector.skills.skilleffect.aura.AuraSkillEffect;
import exiledsector.skills.skilleffect.weapon.WeaponSkillEffect;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcGrantedAuraReservationTest {

    private static final NpcGrantOrigin OTHER_GRANT_SOURCE = new NpcGrantOrigin(SkillTreeDomain.ID, "chartLikeAuras", "chart.source");

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @BeforeEach
    void setUp() throws Exception {
        TestEliteAuras.register();
    }

    @Test
    void shipsWhoseGrantedAurasReserveFluxFillCapacitorsFirstWhicheverSourceGrantedThem() {
        FleetMemberAPI eliteAuraShip = cruiser("elite");
        FleetMemberAPI chartAuraShip = cruiser("chart");
        FleetMemberAPI criticalStrikeShip = cruiser("critical");
        FleetMemberAPI plainShip = cruiser("plain");
        CampaignFleetAPI fleet = TestFleet.fleet().faction("omega").members(eliteAuraShip, chartAuraShip, criticalStrikeShip, plainShip).build();
        NpcGrants.writer(NpcEliteShips.ORIGIN).memberAura("elite", TestEliteAuras.DISCIPLINE)
                .memberEffects("critical", Map.of(WeaponSkillEffect.CRITICAL_STRIKE_CHANCE_FLAT, NpcEliteShips.CRITICAL_STRIKE_CHANCE)).writeTo(fleet);
        NpcGrants.writer(OTHER_GRANT_SOURCE).memberAura("chart", TestEliteAuras.HASTE).writeTo(fleet);

        assertTrue(NpcGrantedAuraReservation.reservesCapacity(fleet.getMemoryWithoutUpdate(), eliteAuraShip));
        assertTrue(NpcGrantedAuraReservation.reservesCapacity(fleet.getMemoryWithoutUpdate(), chartAuraShip));
        assertFalse(NpcGrantedAuraReservation.reservesCapacity(fleet.getMemoryWithoutUpdate(), criticalStrikeShip));
        assertFalse(NpcGrantedAuraReservation.reservesCapacity(fleet.getMemoryWithoutUpdate(), plainShip));
    }

    @Test
    void aShipWhoseTreeTookAReservingAuraFillsCapacitorsFirstToo() {
        SkillNode root = TestTrees.root("root_1", "Root");
        SkillNode treeAura = TestTrees.node("discipline_node", TestTrees.registered(TestTrees.typeWithEffect("tree_discipline", "Discipline",
                SkillTier.NOTABLE, AuraSkillEffect.AURA_FLUX_CAPACITY_PERCENT, 3f)), "root_1");
        SkillNode plainNode = TestTrees.small("plain_node", "root_1");
        FleetMemberAPI auraTreeShip = cruiser("aura_tree");
        FleetMemberAPI plainTreeShip = cruiser("plain_tree");
        CampaignFleetAPI fleet = TestFleet.fleet().faction("hegemony").members(auraTreeShip, plainTreeShip).build();
        Map<String, String> records = NpcTreeRecords.of(fleet.getMemoryWithoutUpdate());
        records.put("aura_tree", NpcTreeTag.encode(TestTrees.allocated(root, treeAura), null));
        records.put("plain_tree", NpcTreeTag.encode(TestTrees.allocated(root, plainNode), null));

        assertTrue(NpcGrantedAuraReservation.reservesCapacity(fleet.getMemoryWithoutUpdate(), auraTreeShip));
        assertFalse(NpcGrantedAuraReservation.reservesCapacity(fleet.getMemoryWithoutUpdate(), plainTreeShip));
    }

    private static FleetMemberAPI cruiser(String memberId) {
        return TestMember.member(memberId).hullSize(HullSize.CRUISER).build();
    }
}
