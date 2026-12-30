package exiledsector.effectsource;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.characters.MutableCharacterStatsAPI;
import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.ExiledSector;
import exiledsector.ProjectFiles;
import exiledsector.TestCsv;
import exiledsector.skills.allocation.AllocatedNode;
import exiledsector.skills.npc.build.NpcBuildStep;
import exiledsector.skills.npc.build.NpcCohesionData;
import exiledsector.skills.npc.build.NpcTreeBuild;
import exiledsector.skills.npc.build.RealSkillData;
import exiledsector.skills.npc.elite.NpcCriticalStrikeNodes;
import exiledsector.skills.npc.elite.NpcEliteModifiers;
import exiledsector.skills.npc.elite.NpcEliteShips;
import exiledsector.skills.npc.elite.TestEliteAuras;
import exiledsector.skills.npc.grant.NpcGrants;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.npc.inflate.NpcShipJobs;
import exiledsector.skills.npc.level.NpcLevelLimit;
import exiledsector.skills.npc.level.NpcTreeConfig;
import exiledsector.skills.npc.level.TestFleetRules;
import exiledsector.skills.npc.role.NpcRoles;
import exiledsector.skills.npc.elitefleet.NpcElitePlanRecord;
import exiledsector.skills.npc.elitefleet.TestElitePlans;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.weapon.WeaponSkillEffect;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestVariant;
import exiledsector.testkit.TestWeaponSpec;
import org.json.JSONArray;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class NpcFleetLevellerEliteTest {

    private static final int NODE_COUNT = 40;
    private static final NpcLevelLimit FORTY_NODES = NpcLevelLimit.of(NODE_COUNT).fixedFrom(NODE_COUNT);
    private static final Map<SkillEffect, Float> CRITICAL_STRIKES = Map.of(WeaponSkillEffect.CRITICAL_STRIKE_CHANCE_FLAT, 15f);

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @BeforeAll
    static void loadRealData() throws Exception {
        RealSkillData.load();
        NpcCohesionData.load();
    }

    @BeforeEach
    void setUp() throws Exception {
        TestElitePlans.load(game.settings(), new JSONArray());
        TestFleetRules.load(game.settings(), ProjectFiles.csvRows(ExiledSector.configPath("npc_fleet_rules.csv")));
        TestCsv.serve(game.settings(), "role", NpcRoles.DATA_PATH, ProjectFiles.csvRows(NpcRoles.DATA_PATH));
        NpcRoles.load();
        TestEliteAuras.register();
        MutableCharacterStatsAPI playerStats = mock(MutableCharacterStatsAPI.class);
        when(playerStats.getLevel()).thenReturn(15);
        when(game.sector().getPlayerStats()).thenReturn(playerStats);
        when(game.sector().getSeedString()).thenReturn("SEED-1");
        game.luna().set(NpcTreeConfig.OTHER_SHIP_CHANCE_FIELD_ID, 100);
    }

    @Test
    void levellingAnEliteFleetGrowsReservationIntoItsAuraShipAndCriticalStrikePayoffsIntoItsCriticalStrikeShips() {
        CampaignFleetAPI fleet = eliteFleet();
        NpcGrants.writer(NpcEliteShips.ORIGIN).memberAura("cruiser_1", TestEliteAuras.DISCIPLINE)
                .memberEffects("cruiser_0", CRITICAL_STRIKES).memberEffects("destroyer_2", CRITICAL_STRIKES)
                .memberEffects("frigate_4", CRITICAL_STRIKES).writeTo(fleet);

        FleetLevelContext context = FleetLevelContext.of(fleet, FORTY_NODES);

        List<FleetMemberAPI> auraShips = new ArrayList<>();
        List<FleetMemberAPI> criticalStrikeShips = new ArrayList<>();
        for (FleetMemberAPI member : fleet.getFleetData().getMembersListCopy()) {
            NpcEliteModifiers modifiers = NpcEliteShips.of(fleet.getMemoryWithoutUpdate(), member.getId());
            if (modifiers.auraShip()) {
                auraShips.add(member);
            } else if (modifiers.criticalStrikes()) {
                criticalStrikeShips.add(member);
            }
        }
        assertEquals(1, auraShips.size());
        assertEquals(3, criticalStrikeShips.size());

        NpcTreeBuild auraShipBuild = grow(fleet, context, auraShips.get(0));
        assertTrue(auraShipBuild.steps().stream().anyMatch(step -> step.outcome().equals(NpcBuildStep.FLUX_RESERVATION)),
                auraShipBuild.steps().toString());

        boolean criticalStrikePayoff = false;
        List<String> builds = new ArrayList<>();
        for (FleetMemberAPI criticalStrikeShip : criticalStrikeShips) {
            NpcTreeBuild build = grow(fleet, context, criticalStrikeShip);
            criticalStrikePayoff |= payoffOnCriticalStrikes(build);
            builds.add(criticalStrikeShip.getId() + " " + build.roleId() + " " + build.steps());
        }
        assertTrue(criticalStrikePayoff, String.join("\n", builds));
    }

    private static NpcTreeBuild grow(CampaignFleetAPI fleet, FleetLevelContext context, FleetMemberAPI member) {
        NpcFleetLeveller.MemberTree tree = NpcFleetLeveller.MemberTree.start(member, NpcShipJobs.jobFor(fleet, member, context.doctrine()), null,
                context, new Random(member.getId().hashCode()), new Random(1L));
        while (!tree.isComplete()) {
            tree.step();
        }
        assertNotNull(tree.treeBuild(), member.getId());
        return tree.treeBuild();
    }

    private static boolean payoffOnCriticalStrikes(NpcTreeBuild build) {
        for (AllocatedNode allocated : AllocatedNode.of(build.shipData())) {
            boolean payoff = build.steps().stream().anyMatch(step -> step.nodeId().equals(allocated.node().getId())
                    && step.outcome().equals(NpcBuildStep.PAYOFF));
            if (payoff) {
                return NpcCriticalStrikeNodes.servesFocus(allocated.effectiveType(), EnumSet.allOf(NpcWeaponFamily.class));
            }
        }
        return false;
    }

    private CampaignFleetAPI eliteFleet() {
        game.sector();
        List<FleetMemberAPI> members = new ArrayList<>();
        members.add(gunship("cruiser_0", HullSize.CRUISER).flagship().build());
        members.add(gunship("cruiser_1", HullSize.CRUISER).build());
        members.add(gunship("destroyer_2", HullSize.DESTROYER).build());
        members.add(gunship("destroyer_3", HullSize.DESTROYER).build());
        members.add(gunship("frigate_4", HullSize.FRIGATE).build());
        members.add(gunship("frigate_5", HullSize.FRIGATE).build());
        CampaignFleetAPI fleet = TestFleet.fleet().faction("omega").members(members.toArray(FleetMemberAPI[]::new)).build();
        when(fleet.getId()).thenReturn("elite_fleet");
        when(fleet.getFlagship()).thenReturn(members.get(0));
        fleet.getMemoryWithoutUpdate().set(NpcElitePlanRecord.SEED_MEMORY_KEY, "route3");
        return fleet;
    }

    private static TestMember gunship(String memberId, HullSize hullSize) {
        ShipVariantAPI variant = TestVariant.variant().hullSize(hullSize).hullId("hull_" + memberId)
                .weapon("WS0001", TestWeaponSpec.weapon("heavymauler").type(WeaponType.BALLISTIC).size(WeaponSize.MEDIUM)
                        .damageType(DamageType.HIGH_EXPLOSIVE).build())
                .weapon("WS0002", TestWeaponSpec.weapon("heavyac").type(WeaponType.BALLISTIC).size(WeaponSize.MEDIUM)
                        .damageType(DamageType.KINETIC).build())
                .build();
        ShipHullSpecAPI.EngineSpecAPI engine = mock(ShipHullSpecAPI.EngineSpecAPI.class);
        when(engine.getMaxSpeed()).thenReturn(80f);
        when(variant.getHullSpec().getEngineSpec()).thenReturn(engine);
        return TestMember.member(memberId).shipName("ISS " + memberId).hullSpec(variant.getHullSpec()).variant(variant);
    }
}
