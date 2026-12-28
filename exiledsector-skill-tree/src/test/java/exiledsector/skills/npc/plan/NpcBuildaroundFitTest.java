package exiledsector.skills.npc.plan;

import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;
import com.fs.starfarer.api.loading.WingRole;
import exiledsector.items.anchor.AnchorRows;
import exiledsector.items.anchor.WormholeAnchorDefinitions;
import exiledsector.skills.integration.IntegratedEffects;
import exiledsector.skills.HullSizeSkillEffect;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.TestTrees;
import exiledsector.skills.npc.identity.NpcCriticalPointArmor;
import exiledsector.skills.npc.identity.NpcSafetyOverrides;
import exiledsector.skills.npc.identity.NpcDefenceLayer;
import exiledsector.skills.npc.ship.NpcRoleFact;
import exiledsector.skills.skilleffect.defense.DefenseSkillEffect;
import exiledsector.skills.skilleffect.shield.ShieldSkillEffect;
import exiledsector.skills.tags.SkillTags;
import exiledsector.skills.unlock.FactionEncounterGate;
import exiledsector.skills.unlock.NodeGates;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestWingSpec;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

class NpcBuildaroundFitTest {

    private static final String CIVILIAN_ONLY = "civilian_only";
    private static final String MID_SIZES = "mid_sizes";
    private static final String DRIVE_SUBSYSTEM = "drive_subsystem";
    private static final String INTEGRABLE = "integrable";
    private static final String PLAIN = "plain";
    private static final String TEST_GATE = "gate_test";

    @RegisterExtension
    final TestGame game = new TestGame();

    @BeforeEach
    void setUp() {
        TestTrees.root("root_1", "Root");
        TestTrees.node("plain_1", TestTrees.registered(TestTrees.type(PLAIN, SkillTier.NOTABLE).build()), "root_1");
        TestTrees.node("civilian_only_1", TestTrees.registered(TestTrees.type(CIVILIAN_ONLY, SkillTier.NOTABLE)
                .tags(List.of("req_civilian_hull")).build()), "root_1");
        TestTrees.node("mid_sizes_1", TestTrees.registered(TestTrees.type(MID_SIZES, SkillTier.NOTABLE)
                .requiredHullSizes(List.of(HullSize.DESTROYER, HullSize.CRUISER)).build()), "root_1");
        TestTrees.node("drive_subsystem_1", TestTrees.registered(TestTrees.type(DRIVE_SUBSYSTEM, SkillTier.NOTABLE)
                .tags(List.of(SkillTags.AI_SUBSYSTEM)).build()), "root_1");
        TestTrees.node("integrable_1", TestTrees.registered(TestTrees.type(INTEGRABLE, SkillTier.NOTABLE)
                .integratedEffects(new IntegratedEffects(List.of(new SkillTypeEffect(DefenseSkillEffect.HULL_PERCENT, 10f)), List.of(), List.of()))
                .build()), "root_1");
        TestTrees.node("burn_a_1", TestTrees.registered(TestTrees.type("burn_a", SkillTier.NOTABLE).tags(List.of("logistics_cap")).build()), "root_1");
        TestTrees.node("burn_b_1", TestTrees.registered(TestTrees.type("burn_b", SkillTier.NOTABLE).tags(List.of("logistics_cap")).build()), "root_1");
        TestTrees.node("burn_c_1", TestTrees.registered(TestTrees.type("burn_c", SkillTier.NOTABLE).tags(List.of("campaign_only", "logistics_cap"))
                .build()), "root_1");
    }

    private static NpcBuildaround buildaround(String... nodeEntries) {
        return new NpcBuildaround("test", List.of(nodeEntries).stream().map(NpcRequiredNode::parse).toList(), List.of(), null, null, Map.of(), Map.of());
    }

    @Test
    void anArcTargetRepeatsANodeUntilTheFrontShieldReachesItAndOnlyAsOftenAsTheTreeHoldsIt() {
        TestTrees.node("wide_arc_1", TestTrees.registered(TestTrees.typeWithEffect("wide_arc", "Wide Arc", SkillTier.NOTABLE, ShieldSkillEffect.SHIELD_ARC_FLAT, 40f)),
                "root_1");
        SkillType arcType = TestTrees.registered(TestTrees.typeWithEffect("arc", "Arc", SkillTier.SMALL, ShieldSkillEffect.SHIELD_ARC_FLAT, 15f));
        for (int arcNode = 1; arcNode <= 4; arcNode++) {
            TestTrees.node("arc_" + arcNode, arcType, "root_1");
        }
        NpcBuildaround tank = buildaround(PLAIN, "wide_arc (arc 300)", "arc (arc 300)");

        assertEquals(List.of(PLAIN, "wide_arc", "arc", "arc", "arc", "arc"),
                NpcBuildaroundFit.requiredTypeIds(tank, TestHullSpec.hullSpec("sunder").hullSize(HullSize.DESTROYER).frontShield(200f).build()));
        assertEquals(List.of(PLAIN, "wide_arc", "arc"),
                NpcBuildaroundFit.requiredTypeIds(tank, TestHullSpec.hullSpec("medusa").hullSize(HullSize.DESTROYER).frontShield(250f).build()));
        assertEquals(List.of(PLAIN),
                NpcBuildaroundFit.requiredTypeIds(tank, TestHullSpec.hullSpec("aurora").hullSize(HullSize.CRUISER).frontShield(300f).build()));
        assertEquals(List.of(PLAIN, "wide_arc", "arc", "arc", "arc", "arc"),
                NpcBuildaroundFit.requiredTypeIds(tank, TestHullSpec.hullSpec("tempest").hullSize(HullSize.FRIGATE).frontShield(60f).build()));
        assertEquals(List.of(PLAIN),
                NpcBuildaroundFit.requiredTypeIds(tank, TestHullSpec.hullSpec("omen").hullSize(HullSize.FRIGATE).shieldType(ShieldType.OMNI).build()));
        assertTrue(NpcBuildaroundFit.nodesFit(tank, TestHullSpec.hullSpec("sunder").hullSize(HullSize.DESTROYER).frontShield(200f).build()));
    }

    @Test
    void aNodeRequiredIfEligibleIsOnlyRequiredOnHullsThatCanTakeItAndNeverTurnsTheOthersAway() {
        NpcBuildaround heartbeat = buildaround(PLAIN, "civilian_only (if eligible)", "drive_subsystem (if eligible)");
        ShipHullSpecAPI freighter = TestHullSpec.hullSpec("buffalo").hullSize(HullSize.DESTROYER).builtInMods(HullMods.CIVGRADE).build();
        ShipHullSpecAPI warship = TestHullSpec.hullSpec("enforcer").hullSize(HullSize.DESTROYER).build();

        assertEquals(List.of(PLAIN, CIVILIAN_ONLY), NpcBuildaroundFit.requiredTypeIds(heartbeat, freighter));
        assertEquals(List.of(PLAIN), NpcBuildaroundFit.requiredTypeIds(heartbeat, warship));
        assertTrue(NpcBuildaroundFit.usable(heartbeat, Set.of()));
        assertTrue(NpcBuildaroundFit.nodesFit(heartbeat, freighter));
        assertTrue(NpcBuildaroundFit.nodesFit(heartbeat, warship));
        assertFalse(NpcBuildaroundFit.nodesFit(buildaround(PLAIN, CIVILIAN_ONLY), warship));
    }

    @Test
    void alternativeNodeTypesResolveToTheNearestOneTheHullCanTakeAndNeedOnlyOneToExist() {
        TestTrees.node("far_1", TestTrees.registered(TestTrees.type("far", SkillTier.NOTABLE).build()), "plain_1");
        ShipHullSpecAPI frigate = TestHullSpec.hullSpec("wolf").hullSize(HullSize.FRIGATE).build();
        ShipHullSpecAPI cruiser = TestHullSpec.hullSpec("eagle").hullSize(HullSize.CRUISER).build();
        NpcBuildaround nearestFirst = buildaround("far|plain");

        assertEquals(List.of(PLAIN), NpcBuildaroundFit.requiredTypeIds(nearestFirst, cruiser));
        assertEquals(Map.of(PLAIN, List.of("far")), NpcBuildaroundFit.alternativeTypeIdsByTypeId(nearestFirst, cruiser));
        assertEquals(List.of(MID_SIZES), NpcBuildaroundFit.requiredTypeIds(buildaround("mid_sizes|plain"), cruiser));
        assertEquals(List.of(PLAIN), NpcBuildaroundFit.requiredTypeIds(buildaround("mid_sizes|plain"), frigate));
        assertTrue(NpcBuildaroundFit.nodesFit(buildaround("mid_sizes|plain"), frigate));
        assertFalse(NpcBuildaroundFit.nodesFit(buildaround(MID_SIZES), frigate));
        assertNull(NpcBuildaroundFit.nodeShortfall(NpcRequiredNode.parse("made_up|plain")));
        assertEquals(NpcBuildaroundShortfall.of(NpcBuildaroundShortfall.Reason.MISSING_NODE, "made_up"),
                NpcBuildaroundFit.nodeShortfall(NpcRequiredNode.parse("made_up|also_made_up")));
    }

    @Test
    void aNodeTakenByChanceIsNeverRequiredNorTurnsAHullAwayAndIsOfferedOnlyWhereTheHullCanTakeIt() {
        ShipHullSpecAPI frigate = TestHullSpec.hullSpec("wolf").hullSize(HullSize.FRIGATE).build();
        ShipHullSpecAPI cruiser = TestHullSpec.hullSpec("eagle").hullSize(HullSize.CRUISER).build();
        NpcBuildaround sometimes = buildaround(PLAIN, "mid_sizes (chance 0.5)", "made_up (chance 0.5)");

        assertEquals(List.of(PLAIN), NpcBuildaroundFit.requiredTypeIds(sometimes, cruiser));
        assertEquals(List.of(MID_SIZES), NpcBuildaroundFit.sometimesNodes(sometimes, cruiser).stream().map(NpcRequiredNode::typeId).toList());
        assertEquals(List.of(), NpcBuildaroundFit.sometimesNodes(sometimes, frigate));
        assertTrue(NpcBuildaroundFit.usable(sometimes, Set.of()));
        assertTrue(NpcBuildaroundFit.nodesFit(sometimes, frigate));
    }

    @Test
    void anOptionalNodeIsNeverRequiredNorTurnsAHullAwayAndIsOfferedOnlyWhereTheHullCanTakeIt() {
        ShipHullSpecAPI frigate = TestHullSpec.hullSpec("wolf").hullSize(HullSize.FRIGATE).build();
        ShipHullSpecAPI cruiser = TestHullSpec.hullSpec("eagle").hullSize(HullSize.CRUISER).build();
        NpcBuildaround optional = buildaround(PLAIN, "mid_sizes (optional)", "made_up (optional)");

        assertEquals(List.of(PLAIN), NpcBuildaroundFit.requiredTypeIds(optional, cruiser));
        assertEquals(List.of(MID_SIZES), NpcBuildaroundFit.optionalNodes(optional, cruiser).stream().map(NpcRequiredNode::typeId).toList());
        assertEquals(List.of(), NpcBuildaroundFit.optionalNodes(optional, frigate));
        assertEquals(List.of(), NpcBuildaroundFit.sometimesNodes(optional, cruiser));
        assertTrue(NpcBuildaroundFit.usable(optional, Set.of()));
        assertTrue(NpcBuildaroundFit.nodesFit(optional, frigate));
    }

    @Test
    void aNodeTakenOnAShipFactIsNeverRequiredNorTurnsAHullAwayAndIsOfferedOnlyWhereTheHullCanTakeIt() {
        ShipHullSpecAPI frigate = TestHullSpec.hullSpec("wolf").hullSize(HullSize.FRIGATE).build();
        ShipHullSpecAPI cruiser = TestHullSpec.hullSpec("eagle").hullSize(HullSize.CRUISER).build();
        NpcBuildaround conditional = buildaround(PLAIN, "mid_sizes (if beam_third)", "made_up (if ballistic_half)");

        assertEquals(List.of(PLAIN), NpcBuildaroundFit.requiredTypeIds(conditional, cruiser));
        assertEquals(List.of(MID_SIZES), NpcBuildaroundFit.conditionalNodes(conditional, cruiser).stream().map(NpcRequiredNode::typeId).toList());
        assertEquals(List.of(), NpcBuildaroundFit.conditionalNodes(conditional, frigate));
        assertEquals(List.of(), NpcBuildaroundFit.sometimesNodes(conditional, cruiser));
        assertTrue(NpcBuildaroundFit.usable(conditional, Set.of()));
        assertTrue(NpcBuildaroundFit.nodesFit(conditional, frigate));
    }

    @Test
    void aShipTakesANodeWithAnIfConditionOnlyWhenItHoldsThatFact() {
        ShipHullSpecAPI cruiser = TestHullSpec.hullSpec("eagle").hullSize(HullSize.CRUISER).build();
        NpcSlotBuild slotBuild = new NpcSlotBuild(null, null, buildaround(PLAIN, "mid_sizes (if beam_third)"));

        assertEquals(List.of(PLAIN, MID_SIZES), slotBuild.rolledTypeIds(cruiser, fact -> fact == NpcRoleFact.BEAM_THIRD, new Random(1)));
        assertEquals(List.of(PLAIN), slotBuild.rolledTypeIds(cruiser, fact -> false, new Random(1)));
    }

    @Test
    void aNodeForOneKindOfHullIsRequiredOnlyOnHullsWhoseMainDefenceItIsAndTheTreeFollowsThatLayer() {
        TestTrees.node("arc_1", TestTrees.registered(TestTrees.typeWithEffect("arc", "Arc", SkillTier.SMALL, ShieldSkillEffect.SHIELD_ARC_FLAT, 15f)), "root_1");
        NpcBuildaround barrage = buildaround(PLAIN, "integrable (if shield_hull, integrated)", "arc (if shield_hull, arc 300)", "mid_sizes (if armour_hull)",
                "burn_a (if phase_hull)", "made_up (if armour_hull)");
        ShipHullSpecAPI shieldHull = TestHullSpec.hullSpec("aurora").hullSize(HullSize.CRUISER).frontShield(200f).build();
        ShipHullSpecAPI shieldlessHull = TestHullSpec.hullSpec("brick").hullSize(HullSize.CRUISER).shieldType(ShieldType.NONE).build();
        ShipHullSpecAPI shieldlessCapital = TestHullSpec.hullSpec("slab").hullSize(HullSize.CAPITAL_SHIP).shieldType(ShieldType.NONE).build();
        ShipHullSpecAPI phaseHull = TestHullSpec.hullSpec("doom").hullSize(HullSize.CRUISER).phase().build();
        when(shieldHull.getShieldSpec().getType()).thenReturn(ShieldType.FRONT);
        when(shieldHull.getShieldSpec().getFluxPerDamageAbsorbed()).thenReturn(1f);
        when(game.settings().getAllShipHullSpecs()).thenReturn(List.of(shieldHull));

        assertEquals(List.of(PLAIN, INTEGRABLE, "arc"), NpcBuildaroundFit.requiredTypeIds(barrage, shieldHull));
        assertEquals(List.of(INTEGRABLE), NpcBuildaroundFit.integratedTypeIds(barrage, shieldHull));
        assertEquals(List.of(PLAIN, MID_SIZES), NpcBuildaroundFit.requiredTypeIds(barrage, shieldlessHull));
        assertEquals(List.of(PLAIN), NpcBuildaroundFit.requiredTypeIds(barrage, shieldlessCapital));
        assertEquals(List.of(PLAIN, "burn_a"), NpcBuildaroundFit.requiredTypeIds(barrage, phaseHull));
        assertTrue(NpcBuildaroundFit.usable(barrage, Set.of()));
        assertTrue(NpcBuildaroundFit.nodesFit(barrage, shieldlessCapital));
        assertEquals(NpcDefenceLayer.ARMOUR, NpcBuildaroundFit.followedLayer(barrage, shieldlessHull));
        assertNull(NpcBuildaroundFit.followedLayer(buildaround(PLAIN), shieldlessHull));
    }

    @Test
    void aWingRoleNeedsTheFactionToKnowAWingOfThatRoleAndTheHullAFreeBay() {
        game.fighterWings(TestWingSpec.wing("piranha_wing").role(WingRole.BOMBER).build(),
                TestWingSpec.wing("talon_wing").role(WingRole.INTERCEPTOR).build());
        NpcBuildaround bombers = new NpcBuildaround("bombers", List.of(NpcRequiredNode.always(PLAIN)), List.of(), null, null, Map.of(), Map.of(),
                List.of(), null, Set.of(), null, WingRole.BOMBER);
        ShipHullSpecAPI carrier = TestHullSpec.hullSpec("condor").hullSize(HullSize.DESTROYER).fighterBays(2).build();
        ShipHullSpecAPI gunship = TestHullSpec.hullSpec("enforcer").hullSize(HullSize.DESTROYER).build();

        assertNull(NpcBuildaroundFit.wingRoleShortfall(bombers, carrier, Set.of("piranha_wing", "talon_wing")));
        assertEquals(NpcBuildaroundShortfall.of(NpcBuildaroundShortfall.Reason.NO_ROLE_WING, "BOMBER"),
                NpcBuildaroundFit.wingRoleShortfall(bombers, carrier, Set.of("talon_wing")));
        assertEquals(NpcBuildaroundShortfall.Reason.NO_FREE_BAY, NpcBuildaroundFit.wingRoleShortfall(bombers, gunship, Set.of("piranha_wing")).reason());
    }

    @Test
    void aBuildaroundLimitedToHullSizesTurnsOtherHullsAwayAndItsRootReplacesTheDesignType() {
        NpcBuildaround capitalsOnly = new NpcBuildaround("bulwark", List.of(NpcRequiredNode.always(PLAIN)), List.of(), null, null, Map.of(), Map.of(),
                List.of(), null, Set.of(HullSize.CAPITAL_SHIP), "midline");
        ShipHullSpecAPI cruiser = TestHullSpec.hullSpec("eagle").hullSize(HullSize.CRUISER).manufacturer("High Tech").build();
        ShipHullSpecAPI capital = TestHullSpec.hullSpec("onslaught").hullSize(HullSize.CAPITAL_SHIP).manufacturer("Low Tech").build();

        assertEquals(new NpcBuildaroundShortfall(NpcBuildaroundShortfall.Reason.HULL_SIZE_NOT_ALLOWED, "CRUISER", "capital", 0f, 0f),
                NpcBuildaroundFit.hullSizeShortfall(capitalsOnly, cruiser));
        assertNull(NpcBuildaroundFit.hullSizeShortfall(capitalsOnly, capital));
        assertEquals("Midline", NpcBuildaroundFit.rootDesignType(capitalsOnly, capital));
        assertEquals("Low Tech", NpcBuildaroundFit.rootDesignType(buildaround(PLAIN), capital));
    }

    @Test
    void aNodeLimitedToHullSizesIsOnlyRequiredOnThemAndAPlainRequiredNodeTheHullCannotTakeTurnsItAway() {
        ShipHullSpecAPI frigate = TestHullSpec.hullSpec("wolf").hullSize(HullSize.FRIGATE).build();
        ShipHullSpecAPI cruiser = TestHullSpec.hullSpec("eagle").hullSize(HullSize.CRUISER).build();

        assertEquals(List.of(PLAIN), NpcBuildaroundFit.requiredTypeIds(buildaround(PLAIN, "mid_sizes (destroyer, cruiser)"), frigate));
        assertEquals(List.of(PLAIN, MID_SIZES), NpcBuildaroundFit.requiredTypeIds(buildaround(PLAIN, "mid_sizes (destroyer, cruiser)"), cruiser));
        assertEquals(List.of(PLAIN), NpcBuildaroundFit.requiredTypeIds(buildaround(PLAIN, "mid_sizes (if eligible)"), frigate));
        assertTrue(NpcBuildaroundFit.nodesFit(buildaround(PLAIN, "mid_sizes (if eligible)"), frigate));
        assertFalse(NpcBuildaroundFit.nodesFit(buildaround(PLAIN, MID_SIZES), frigate));
        assertTrue(NpcBuildaroundFit.nodesFit(buildaround(PLAIN, MID_SIZES), cruiser));
    }

    @Test
    void aRequiredCampaignOnlyNodeIsTakenAndRequiredLogisticsNodesAreNotHeldToTheLogisticsCap() {
        ShipHullSpecAPI cruiser = TestHullSpec.hullSpec("eagle").hullSize(HullSize.CRUISER).build();
        NpcBuildaround burns = buildaround("burn_a", "burn_c", "burn_b (if eligible)");

        assertEquals(List.of("burn_a", "burn_c", "burn_b"), NpcBuildaroundFit.requiredTypeIds(burns, cruiser));
        assertTrue(NpcBuildaroundFit.nodesFit(burns, cruiser));
        assertTrue(NpcBuildaroundFit.nodesFit(buildaround("burn_a", "burn_b", "burn_c"), cruiser));
    }

    @Test
    void aRequiredNodeBehindAnUnmetGateLeavesTheBuildaroundUnusableUntilThePlayerMeetsIt() throws Exception {
        NodeGates.register(new JSONObject("{\"" + TEST_GATE + "\": {\"unlockConditions\": [{\"type\": \"remnantFought\"}]}}"));
        SkillTree.register(TestTrees.unregistered("gated_1", TestTrees.registered(TestTrees.type("gated", SkillTier.NOTABLE).build()), List.of(TEST_GATE), "root_1"));
        SkillType exitType = TestTrees.registered(TestTrees.type("wormhole_exit", SkillTier.WORMHOLE_EXIT).build());
        SkillTree.register(TestTrees.unregistered("omega_exit_1", exitType, List.of(SkillTags.OMEGA_VOLUME, TEST_GATE)));
        SkillTree.register(TestTrees.unregistered("rift_1", TestTrees.registered(TestTrees.type("rift", SkillTier.NOTABLE).build()),
                List.of(SkillTags.OMEGA_VOLUME), "omega_exit_1"));
        WormholeAnchorDefinitions.register(new JSONArray().put(AnchorRows.row("omega_anchor", SkillTags.OMEGA_VOLUME, "omega_exit_1")));
        ShipHullSpecAPI cruiser = TestHullSpec.hullSpec("eagle").hullSize(HullSize.CRUISER).build();

        assertEquals(NpcBuildaroundShortfall.of(NpcBuildaroundShortfall.Reason.GATED_NODE, "gated", TEST_GATE),
                NpcBuildaroundFit.usableShortfall(buildaround(PLAIN, "gated"), Set.of()));
        assertEquals(NpcBuildaroundShortfall.of(NpcBuildaroundShortfall.Reason.GATED_NODE, "rift", TEST_GATE),
                NpcBuildaroundFit.usableShortfall(buildaround(PLAIN, "rift"), Set.of()));
        assertEquals(List.of(PLAIN), NpcBuildaroundFit.requiredTypeIds(buildaround(PLAIN, "gated (if eligible)"), cruiser));

        game.sector().getPlayerMemoryWithoutUpdate().set(FactionEncounterGate.REMNANT.flagKey(), true);

        assertTrue(NpcBuildaroundFit.usable(buildaround(PLAIN, "gated"), Set.of()));
        assertTrue(NpcBuildaroundFit.usable(buildaround(PLAIN, "rift"), Set.of()));
        assertEquals(List.of(PLAIN, "gated"), NpcBuildaroundFit.requiredTypeIds(buildaround(PLAIN, "gated (if eligible)"), cruiser));
    }

    @Test
    void anIntegratedNodeMustBeIntegrableAndIsListedForIntegration() {
        ShipHullSpecAPI cruiser = TestHullSpec.hullSpec("eagle").hullSize(HullSize.CRUISER).build();

        assertTrue(NpcBuildaroundFit.usable(buildaround(PLAIN, "integrable (integrated)"), Set.of()));
        assertFalse(NpcBuildaroundFit.usable(buildaround("plain (integrated)"), Set.of()));
        assertEquals(List.of(INTEGRABLE), NpcBuildaroundFit.integratedTypeIds(buildaround(PLAIN, "integrable (integrated)"), cruiser));
        assertFalse(NpcBuildaroundFit.usable(buildaround(PLAIN, "missing_type"), Set.of()));
    }

    @Test
    void aShortfallNamesTheFirstRuleAHullBreaksSoTheEditorCanSayWhyTheHullIsTurnedAway() {
        TestTrees.node("safety_overrides_1", TestTrees.registered(TestTrees.type(NpcSafetyOverrides.TYPE_ID, SkillTier.NOTABLE).build()), "root_1");
        ShipHullSpecAPI frigate = TestHullSpec.hullSpec("wolf").hullSize(HullSize.FRIGATE).build();
        ShipHullSpecAPI capital = TestHullSpec.hullSpec("onslaught").hullSize(HullSize.CAPITAL_SHIP).build();
        ShipHullSpecAPI carrier = TestHullSpec.hullSpec("condor").hullSize(HullSize.DESTROYER).fighterBays(2).build();

        assertEquals(NpcBuildaroundShortfall.of(NpcBuildaroundShortfall.Reason.MISSING_NODE, "missing_type"),
                NpcBuildaroundFit.usableShortfall(buildaround(PLAIN, "missing_type"), Set.of()));
        assertEquals(NpcBuildaroundShortfall.of(NpcBuildaroundShortfall.Reason.NOT_INTEGRABLE, PLAIN),
                NpcBuildaroundFit.usableShortfall(buildaround("plain (integrated)"), Set.of()));
        assertEquals(NpcBuildaroundShortfall.of(NpcBuildaroundShortfall.Reason.NODE_NOT_ALLOWED, DRIVE_SUBSYSTEM, NpcBuildaroundShortfall.AI_SUBSYSTEM),
                NpcBuildaroundFit.nodesShortfall(buildaround(PLAIN, DRIVE_SUBSYSTEM), frigate));
        assertEquals(NpcBuildaroundShortfall.of(NpcBuildaroundShortfall.Reason.NODE_NOT_ALLOWED, NpcSafetyOverrides.TYPE_ID, NpcBuildaroundShortfall.CAPITAL),
                NpcBuildaroundFit.nodesShortfall(buildaround(NpcSafetyOverrides.TYPE_ID), capital));
        assertEquals(NpcBuildaroundShortfall.of(NpcBuildaroundShortfall.Reason.NODE_NOT_ALLOWED, NpcSafetyOverrides.TYPE_ID, NpcBuildaroundShortfall.CARRIER),
                NpcBuildaroundFit.nodesShortfall(buildaround(NpcSafetyOverrides.TYPE_ID), carrier));
        NpcBuildaroundShortfall wrongSize = NpcBuildaroundFit.nodesShortfall(buildaround(PLAIN, MID_SIZES), frigate);
        assertEquals(NpcBuildaroundShortfall.Reason.NODE_NOT_ALLOWED, wrongSize.reason());
        assertTrue(wrongSize.detail().startsWith("WRONG_HULL_SIZE"), wrongSize.detail());
        assertNull(NpcBuildaroundFit.shortfall(buildaround(PLAIN, NpcSafetyOverrides.TYPE_ID), frigate, List.of(), Set.of()));
    }

    private static ShipHullSpecAPI frigateWithArmor(float baseArmor) {
        ShipHullSpecAPI frigate = TestHullSpec.hullSpec("frigate_" + Math.round(baseArmor)).hullSize(HullSize.FRIGATE).build();
        when(frigate.getArmorRating()).thenReturn(baseArmor);
        return frigate;
    }

    @Test
    void criticalPointArmorIsRequiredOnlyOnHullsItGivesMoreArmorThanHeavyArmor() {
        TestTrees.registered(TestTrees.type(NpcCriticalPointArmor.HEAVY_ARMOR_TYPE_ID, SkillTier.NOTABLE)
                .hullSizeEffects(List.of(new HullSizeSkillEffect(DefenseSkillEffect.ARMOR_FLAT, 150f, 300f, 400f, 500f))).build());
        TestTrees.node("critical_1", TestTrees.registered(TestTrees.typeWithEffect(NpcCriticalPointArmor.TYPE_ID, "Critical", SkillTier.NOTABLE,
                DefenseSkillEffect.ARMOR_FLAT_FOR_LOW_BASE_ARMOR, 1f)), "root_1");
        NpcBuildaround runner = buildaround(NpcCriticalPointArmor.TYPE_ID);
        NpcBuildaroundShortfall heavyArmorAsGood = NpcBuildaroundShortfall.of(NpcBuildaroundShortfall.Reason.NODE_NOT_ALLOWED,
                NpcCriticalPointArmor.TYPE_ID, NpcBuildaroundShortfall.HEAVY_ARMOR_AS_GOOD);

        assertNull(NpcBuildaroundFit.nodesShortfall(runner, frigateWithArmor(300f)));
        assertEquals(heavyArmorAsGood, NpcBuildaroundFit.nodesShortfall(runner, frigateWithArmor(400f)));
        assertEquals(heavyArmorAsGood, NpcBuildaroundFit.nodesShortfall(runner, frigateWithArmor(500f)));
    }

    @Test
    void requiredWingsNeedAFreeBayEachAndAWingTheFactionDoesNotKnowMustNotBeASplashExclusion() {
        game.fighterWings(TestWingSpec.wing("xyphos_wing").tags("fighter").build());
        NpcBuildaround escortCarrier = new NpcBuildaround("escort", List.of(NpcRequiredNode.always(PLAIN)), List.of("xyphos_wing"), null, null,
                Map.of(), Map.of());
        ShipHullSpecAPI condor = TestHullSpec.hullSpec("condor").fighterBays(2).build();
        ShipHullSpecAPI builtInOnly = TestHullSpec.hullSpec("drover").fighterBays(1).builtInWings("talon_wing").build();

        assertTrue(NpcBuildaroundFit.usable(escortCarrier, Set.of("xyphos_wing")));
        assertTrue(NpcBuildaroundFit.wingsFit(escortCarrier, condor));
        assertFalse(NpcBuildaroundFit.wingsFit(escortCarrier, builtInOnly));
        assertEquals(new NpcBuildaroundShortfall(NpcBuildaroundShortfall.Reason.NO_FREE_BAY, null, null, 0f, 1f),
                NpcBuildaroundFit.wingsShortfall(escortCarrier, builtInOnly));
        assertFalse(NpcBuildaroundFit.usable(new NpcBuildaround("escort", List.of(NpcRequiredNode.always(PLAIN)), List.of("unknown_wing"), null, null,
                Map.of(), Map.of()), Set.of()));
    }
}
