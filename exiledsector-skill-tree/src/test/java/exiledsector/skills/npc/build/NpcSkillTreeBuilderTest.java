package exiledsector.skills.npc.build;

import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.npc.faction.NpcTechLevel;
import exiledsector.skills.npc.level.NpcBuildQuality;
import exiledsector.skills.npc.record.NpcTreeTag;
import exiledsector.skills.npc.ship.NpcFreedOp;
import exiledsector.skills.npc.ship.NpcHullMods;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.npc.ship.NpcWeaponShare.FittedWeapon;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.shield.ShieldSkillEffect;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.skills.TestTrees;
import exiledsector.skills.tags.ShipProfile;
import exiledsector.skills.tags.ShipProfileFixture;
import exiledsector.skills.tags.WeaponKind;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static exiledsector.skills.TestTrees.registered;
import static exiledsector.skills.TestTrees.type;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcSkillTreeBuilderTest {

    private static final ShipProfile BALLISTIC_FRIGATE =
            ShipProfileFixture.of(HullSize.FRIGATE, ShieldType.FRONT).weaponKinds(Set.of(WeaponKind.BALLISTIC)).build();
    private static final String ROOT = "root";
    private static final NpcWeaponShare CANNONS = NpcWeaponShare.of(List.of(
            new FittedWeapon(WeaponType.BALLISTIC, WeaponSize.MEDIUM, false, false, DamageType.KINETIC)), NpcWeaponShare.WingShares.NONE);
    private static final ShipProfile STATION =
            ShipProfileFixture.of(HullSize.CAPITAL_SHIP, ShieldType.NONE).weaponKinds(Set.of(WeaponKind.BALLISTIC)).flagship(true).baseArmor(1600f)
                    .station(true).build();

    private static SkillNode node(String id, SkillType type, List<String> tags, String... connectedTo) {
        SkillNode node = TestTrees.unregistered(id, type, tags, connectedTo);
        SkillTree.register(node);
        return node;
    }

    private static SkillNode node(String id, SkillType type, String... connectedTo) {
        return node(id, type, List.of(), connectedTo);
    }

    private static void root() {
        node(ROOT, registered(type("root_type", SkillTier.ROOT).build()));
    }

    private static SkillNode small(String id, String... connectedTo) {
        return node(id, registered(type(id + "_type", SkillTier.SMALL).build()), connectedTo);
    }

    private static SkillNode notable(String id, String... connectedTo) {
        return node(id, registered(type(id + "_type", SkillTier.NOTABLE).build()), connectedTo);
    }

    private static void chain(String prefix, int length, String from) {
        String previous = from;
        for (int i = 1; i <= length; i++) {
            small(prefix + i, previous);
            previous = prefix + i;
        }
    }

    private static void otherVolume(String socketId, String coreLink, String exitId, String volume) {
        SkillType socket = SkillTree.getType("stable_location") != null ? SkillTree.getType("stable_location")
                : registered(type("stable_location", SkillTier.STABLE_LOCATION).build());
        SkillType exit = SkillTree.getType("wormhole_exit") != null ? SkillTree.getType("wormhole_exit")
                : registered(type("wormhole_exit", SkillTier.WORMHOLE_EXIT).build());
        if (socketId != null) {
            node(socketId, socket, List.of("core"), coreLink);
        }
        node(exitId, exit, List.of(volume));
    }

    private static void wormholePair(String core, String far, String coreVolume, String farVolume, String coreLink) {
        SkillType wormhole = SkillTree.getType("wormhole") != null ? SkillTree.getType("wormhole")
                : registered(type("wormhole", SkillTier.WORMHOLE).build());
        SkillTree.register(TestTrees.wormhole(core, wormhole, far, List.of(coreVolume), coreLink, far));
        SkillTree.register(TestTrees.wormhole(far, wormhole, core, List.of(farVolume), core));
    }

    private static NpcTreeBuild generate(int nodeCount) {
        return generate(nodeCount, NpcHullMods.NONE, NpcFreedOp.NONE, 1L);
    }

    private static NpcTreeBuild generate(int nodeCount, NpcHullMods hullMods, NpcFreedOp freedOp, long seed) {
        return generate(BALLISTIC_FRIGATE, null, nodeCount, hullMods, freedOp, seed);
    }

    private static NpcTreeBuild generate(ShipProfile profile, NpcTechLevel rootTech, int nodeCount,
                                         NpcHullMods hullMods, NpcFreedOp freedOp, long seed) {
        return NpcSkillTreeBuilder.generate(NpcBuildRequestFixture.of(profile, nodeCount).rootTech(rootTech)
                .hullMods(hullMods).freedOp(freedOp).build(),
                new Random(seed));
    }

    private static List<String> allocated(NpcTreeBuild build) {
        return List.copyOf(build.shipData().getAllocatedNodeIds());
    }

    @Test
    void aTreeGrownOneStepAtATimeMatchesOneGeneratedInOneGo() {
        root();
        chain("a", 6, ROOT);
        chain("b", 6, ROOT);
        NpcBuildRequest request = NpcBuildRequestFixture.of(BALLISTIC_FRIGATE, 8).build();

        NpcSkillTreeBuilder.Growth growth = NpcSkillTreeBuilder.start(request, new Random(7L));
        int steps = 1;
        while (!growth.step()) {
            steps++;
        }
        NpcTreeBuild grown = growth.finish();
        NpcTreeBuild generated = NpcSkillTreeBuilder.generate(request, new Random(7L));

        assertTrue(steps > 8, "steps " + steps);
        assertEquals(allocated(generated), allocated(grown));
        assertEquals(generated.steps(), grown.steps());
    }

    @Test
    void theRootMatchesTheHullsDesignType() {
        for (String type : List.of("root_low_tech", "root_midline", "root_high_tech")) {
            node(type + "_1", registered(type(type, SkillTier.ROOT).build()));
        }

        assertEquals("root_midline_1", allocated(generate(BALLISTIC_FRIGATE, NpcTechLevel.MIDLINE, 0, NpcHullMods.NONE,
                NpcFreedOp.NONE, 1L)).get(0));
        assertEquals("root_low_tech_1", allocated(generate(BALLISTIC_FRIGATE, NpcTechLevel.LOW_TECH, 0, NpcHullMods.NONE,
                NpcFreedOp.NONE, 1L)).get(0));
        assertEquals("root_high_tech_1", allocated(generate(BALLISTIC_FRIGATE, NpcTechLevel.HIGH_TECH, 0, NpcHullMods.NONE,
                NpcFreedOp.NONE, 1L)).get(0));
    }

    @Test
    void aHullWithoutATechLevelStartsAtARandomRootThatTheSeedDecides() {
        for (String type : List.of("root_low_tech", "root_midline", "root_high_tech")) {
            node(type + "_1", registered(type(type, SkillTier.ROOT).build()));
        }

        String first = allocated(generate(BALLISTIC_FRIGATE, null, 0, NpcHullMods.NONE, NpcFreedOp.NONE, 7L)).get(0);
        String again = allocated(generate(BALLISTIC_FRIGATE, null, 0, NpcHullMods.NONE, NpcFreedOp.NONE, 7L)).get(0);

        assertEquals(first, again);
        assertTrue(first.startsWith("root_"));
    }

    @Test
    void npcsPassThroughASocketOnTheWayButNeverAimForOne() {
        root();
        SkillType socket = registered(type("socket", SkillTier.SOCKET).build());
        node("socket_1", socket, ROOT);
        notable("behind_socket", "socket_1");
        node("dead_end_socket", socket, ROOT);
        chain("n", 3, ROOT);

        List<String> allocated = allocated(generate(10));

        assertTrue(allocated.contains("socket_1") && allocated.contains("behind_socket"));
        assertFalse(allocated.contains("dead_end_socket"));
        assertTrue(allocated.contains("n3"));
    }

    @Test
    void theRootIsFreeAndTheTreeReachesTheRolledCount() {
        root();
        chain("n", 10, ROOT);

        NpcTreeBuild build = generate(7);

        assertEquals(8, build.shipData().getAllocatedNodeIds().size());
        assertEquals(7, build.shipData().getLevel());
        assertEquals(0, ShipTrees.getSpentOp(build.shipData(), 1));
    }

    @Test
    void eliteBuildsSkipOffFocusFillersAndSpendTheirWholeCountOnTheNodesBehindThem() {
        root();
        SkillType missileSmall = registered(type("missile_small", SkillTier.SMALL).tags(List.of("missile")).build());
        node("missile_leaf_a", missileSmall, ROOT);
        node("missile_leaf_b", missileSmall, ROOT);
        node("missile_gate", missileSmall, ROOT);
        chain("hull_", 6, "missile_gate");
        NpcBuildRequest request = NpcBuildRequestFixture.of(BALLISTIC_FRIGATE, 5).freedOp(NpcFreedOp.NONE).build()
                .withFleetBuild(CANNONS, Map.of()).withFittedWeapons(List.of(), NpcBuildQuality.UNCAPPED);

        for (long seed = 1; seed <= 20; seed++) {
            NpcTreeBuild build = NpcSkillTreeBuilder.generate(request, new Random(seed));

            assertEquals(Set.of(ROOT, "missile_gate", "hull_1", "hull_2", "hull_3", "hull_4"), Set.copyOf(allocated(build)), "seed " + seed);
        }
    }

    @Test
    void theNodeCountIsCappedAtTheMaximum() {
        root();
        chain("n", 80, ROOT);

        assertEquals(NpcSkillTreeBuilder.MAX_NODE_COUNT + 1, generate(500).shipData().getAllocatedNodeIds().size());
    }

    @Test
    void strippingAHullmodTheTreeReplacesBuysExtraNodesWithTheTreeShareOfItsOp() {
        root();
        node("armor_node", registered(type("armor_node_type", SkillTier.NOTABLE).exclusiveHullModIds(List.of("heavyarmor")).build()), ROOT);
        chain("n", 10, "armor_node");
        NpcFreedOp freedOp = new NpcFreedOp(2, Map.of("heavyarmor", 10), 60);

        NpcTreeBuild build = generate(1, new NpcHullMods(Set.of("heavyarmor"), Set.of()), freedOp, 1L);

        assertEquals(List.of("heavyarmor"), NpcBuildSimulator.convertedHullModIds(build));
        assertEquals(List.of(ROOT, "armor_node", "n1", "n2", "n3"), allocated(build));
        assertEquals(6, ShipTrees.getSpentOp(build.shipData(), 2));
        assertTrue(build.steps().get(0).outcome().startsWith(NpcBuildStep.CONVERTED_HULLMOD));
    }

    @Test
    void aHullmodWhoseNodeIsOutOfReachIsPutBackAndItsOpIsNotSpent() {
        root();
        chain("n", 5, ROOT);
        node("armor_node", registered(type("armor_node_type", SkillTier.NOTABLE).exclusiveHullModIds(List.of("heavyarmor")).build()), "n5");
        NpcFreedOp freedOp = new NpcFreedOp(2, Map.of("heavyarmor", 2), 60);

        NpcTreeBuild build = generate(2, new NpcHullMods(Set.of("heavyarmor"), Set.of()), freedOp, 1L);

        assertTrue(NpcBuildSimulator.convertedHullModIds(build).isEmpty());
        assertTrue(build.steps().stream().anyMatch(step -> step.outcome().equals(NpcBuildStep.HULLMOD_KEPT + "heavyarmor")));
        assertEquals(3, build.shipData().getAllocatedNodeIds().size());
        assertEquals(0, ShipTrees.getSpentOp(build.shipData(), 2));
    }

    @Test
    void aShortBudgetGoesToTheNotablesWithoutSmallDetours() {
        root();
        small("s1", ROOT);
        notable("near", "s1");
        small("t1", ROOT);
        small("t2", "t1");
        notable("far", "t2");
        small("leaf", ROOT);

        for (long seed = 1; seed <= 20; seed++) {
            NpcTreeBuild build = generate(5, NpcHullMods.NONE, NpcFreedOp.NONE, seed);

            assertEquals(Set.of(ROOT, "s1", "near", "t1", "t2", "far"), Set.copyOf(allocated(build)), "seed " + seed);
        }
    }

    @Test
    void smallNodesFillTheBudgetOnlyWhenNoNotableIsAffordable() {
        root();
        small("s1", ROOT);
        notable("notable", "s1");
        small("leaf", ROOT);

        NpcTreeBuild build = generate(1);

        assertEquals(2, build.shipData().getAllocatedNodeIds().size());
        assertFalse(build.shipData().isAllocated("notable"));
    }

    @Test
    void anotherRootIsBoughtAsAPaidNodeOnTheWayToANotableAndSurvivesTheTag() {
        root();
        node("other_root", registered(type("other_root_type", SkillTier.ROOT).build()), ROOT);
        notable("notable", "other_root");

        NpcTreeBuild build = generate(2);
        ShipSkillData decoded = NpcTreeTag.decode(NpcTreeTag.encode(build.shipData(), null));

        assertEquals(List.of(ROOT, "other_root", "notable"), allocated(build));
        assertEquals(ROOT, ShipTrees.resolveStartingRootId(build.shipData()));
        assertEquals(allocated(build), List.copyOf(decoded.getAllocatedNodeIds()));
        assertEquals(ROOT, ShipTrees.resolveStartingRootId(decoded));
    }

    @Test
    void anotherRootCanFillTheBudgetLikeASmallNode() {
        root();
        node("other_root", registered(type("other_root_type", SkillTier.ROOT).build()), ROOT);

        assertEquals(List.of(ROOT, "other_root"), allocated(generate(1)));
    }


    @Test
    void treesStayInTheCoreVolumeAndNeverSocketAnAnchor() {
        root();
        chain("c", 3, ROOT);
        otherVolume("socket", "c1", "heg_far", "hegemony");
        node("heg_notable", registered(type("heg_type", SkillTier.NOTABLE).build()), List.of("hegemony"), "heg_far");
        otherVolume(null, null, "tt_far", "tritachyon");
        node("tt_notable", registered(type("tt_type", SkillTier.NOTABLE).build()), List.of("tritachyon"), "tt_far");
        wormholePair("short_a", "short_b", "core", "core", "c3");
        node("beyond_shortcut", registered(type("beyond_type", SkillTier.NOTABLE).build()), List.of("core"), "short_b");

        NpcTreeBuild build = generate(30, NpcHullMods.NONE, NpcFreedOp.NONE, 1L);

        for (String forbidden : List.of("heg_far", "heg_notable", "tt_far", "tt_notable", "short_a", "beyond_shortcut")) {
            assertFalse(build.shipData().isAllocated(forbidden), forbidden);
        }
        assertTrue(build.shipData().getSocketedItems().isEmpty());
    }

    @Test
    void nodesTheShipCannotUseAreNeverTaken() {
        root();
        node("missile_notable", registered(type("missile_notable_type", SkillTier.NOTABLE).tags(List.of("req_missile")).build()), ROOT);
        node("first", registered(type("first_type", SkillTier.NOTABLE).exclusiveSkillTypeIds(List.of("second_type")).build()), ROOT);
        node("second", registered(type("second_type", SkillTier.NOTABLE).build()), ROOT);

        NpcTreeBuild build = generate(10);

        assertFalse(build.shipData().isAllocated("missile_notable"));
        assertTrue(build.shipData().isAllocated("first") ^ build.shipData().isAllocated("second"));
    }

    @Test
    void choiceNodesOnlyPickOptionsTheShipCanUse() {
        root();
        registered(type("missile_option", SkillTier.SMALL).tags(List.of("req_missile")).build());
        registered(type("hull_option", SkillTier.SMALL).build());
        node("optional", registered(type("optional_type", SkillTier.SMALL)
                .choiceOptionIds(List.of("missile_option", "hull_option")).build()), ROOT);

        for (long seed = 1; seed <= 10; seed++) {
            ShipSkillData data = generate(1, NpcHullMods.NONE, NpcFreedOp.NONE, seed).shipData();

            assertEquals("hull_option", data.getChoiceSelection("optional"));
        }
    }

    @Test
    void aBuildaroundsAffinityPicksTheOptionOfItsTechLevelOnEveryChoiceNode() {
        root();
        registered(type("low_tech_option", SkillTier.SMALL).tags(List.of("low_tech")).build());
        registered(type("high_tech_option", SkillTier.SMALL).tags(List.of("high_tech")).build());
        node("optional", registered(type("optional_type", SkillTier.SMALL)
                .choiceOptionIds(List.of("low_tech_option", "high_tech_option")).build()), ROOT);
        NpcBuildaroundNeeds highTech = new NpcBuildaroundNeeds(List.of(), List.of(), NpcTechLevel.HIGH_TECH, Map.of(), List.of(), null);

        for (long seed = 1; seed <= 20; seed++) {
            NpcTreeBuild build = NpcSkillTreeBuilder.generate(NpcBuildRequestFixture.of(BALLISTIC_FRIGATE, 1).focusSources(List.of(Map.of("low_tech", 30f)))
                    .build().withBuildaroundNeeds(highTech), new Random(seed));

            assertEquals("high_tech_option", build.shipData().getChoiceSelection("optional"), "seed " + seed);
        }
    }

    private static NpcTreeBuild generateFocused(int nodeCount, Map<String, Float> focus, long seed) {
        return NpcSkillTreeBuilder.generate(NpcBuildRequestFixture.of(BALLISTIC_FRIGATE, nodeCount).focusSources(List.of(focus)).build(),
                new Random(seed));
    }

    private static int countSelections(String nodeId, String optionId, Map<String, Float> focus) {
        int selections = 0;
        for (long seed = 1; seed <= 60; seed++) {
            if (optionId.equals(generateFocused(1, focus, seed).shipData().getChoiceSelection(nodeId))) {
                selections++;
            }
        }
        return selections;
    }

    @Test
    void factionFocusSteersWhichOptionAChoiceNodeTakes() {
        root();
        registered(type("repair_option", SkillTier.SMALL).tags(List.of("repair")).build());
        registered(type("flux_option", SkillTier.SMALL).tags(List.of("flux")).build());
        node("optional", registered(type("optional_type", SkillTier.SMALL)
                .choiceOptionIds(List.of("repair_option", "flux_option")).build()), ROOT);

        int unfocused = countSelections("optional", "repair_option", Map.of());
        int focused = countSelections("optional", "repair_option", Map.of("repair", 30f));

        assertTrue(unfocused < 30, "unfocused " + unfocused);
        assertTrue(focused > 45, "focused " + focused);
    }

    @Test
    void factionFocusWeighsAChoiceNotableByTheOptionItWouldTake() {
        root();
        registered(type("armour_notable_option", SkillTier.NOTABLE).tags(List.of("armour")).build());
        registered(type("missile_notable_option", SkillTier.NOTABLE).tags(List.of("armour", "missile", "req_missile")).build());
        node("optional_notable", registered(type("optional_notable_type", SkillTier.NOTABLE)
                .choiceOptionIds(List.of("armour_notable_option", "missile_notable_option")).build()), ROOT);
        node("flux_notable", registered(type("flux_notable_type", SkillTier.NOTABLE).tags(List.of("flux")).build()), ROOT);

        int unfocused = 0;
        int focused = 0;
        for (long seed = 1; seed <= 60; seed++) {
            unfocused += generateFocused(1, Map.of(), seed).shipData().isAllocated("optional_notable") ? 1 : 0;
            ShipSkillData focusedData = generateFocused(1, Map.of("armour", 30f), seed).shipData();
            if (focusedData.isAllocated("optional_notable")) {
                focused++;
                assertEquals("armour_notable_option", focusedData.getChoiceSelection("optional_notable"));
            }
        }

        assertTrue(unfocused < 30, "unfocused " + unfocused);
        assertTrue(focused > 45, "focused " + focused);
    }

    @Test
    void aShipNeverPairsShieldShuntWithShieldNodes() {
        root();
        node("shunt", registered(type("shunt_type", SkillTier.NOTABLE)
                .effects(List.of(new SkillTypeEffect(ShieldSkillEffect.REMOVE_SHIELD, 1f))).build()), ROOT);
        node("emitter", registered(type("emitter_type", SkillTier.NOTABLE).tags(List.of("shield", "req_shields")).build()), ROOT);
        small("arc", "emitter");
        node("raise", registered(type("raise_type", SkillTier.SMALL).tags(List.of("req_shields")).build()), "shunt");

        for (long seed = 1; seed <= 30; seed++) {
            ShipSkillData data = generate(4, NpcHullMods.NONE, NpcFreedOp.NONE, seed).shipData();

            assertFalse(data.isAllocated("shunt") && (data.isAllocated("emitter") || data.isAllocated("raise")), "seed " + seed);
        }
    }

    @Test
    void aShipWithConvertedHangarCanTradeItForTheNoFighterBaysNode() {
        root();
        node("hangar", registered(type("hangar_type", SkillTier.KEYSTONE).tags(List.of("strikecraft", "req_no_strikecraft_bays"))
                .exclusiveHullModIds(List.of("converted_hangar")).build()), ROOT);
        ShipProfile hangarShip = ShipProfileFixture.of(HullSize.DESTROYER, ShieldType.FRONT).fighterBays(1).weaponKinds(Set.of(WeaponKind.BALLISTIC))
                .build();
        NpcHullMods hullMods = new NpcHullMods(Set.of("converted_hangar"), Set.of());

        NpcTreeBuild counted = generate(hangarShip, null, 1, hullMods,
                new NpcFreedOp(2, Map.of("converted_hangar", 10), Map.of("converted_hangar", 1), 60), 1L);
        NpcTreeBuild unknown = generate(hangarShip, null, 1, hullMods, new NpcFreedOp(2, Map.of("converted_hangar", 10), 60), 1L);

        assertTrue(counted.shipData().isAllocated("hangar"));
        assertEquals(List.of("converted_hangar"), NpcBuildSimulator.convertedHullModIds(counted));
        assertFalse(unknown.shipData().isAllocated("hangar"));
    }

    private static SkillType effectType(String typeId, SkillTier tier, String... effectNames) {
        List<SkillTypeEffect> effects = Arrays.stream(effectNames).map(name -> new SkillTypeEffect(SkillEffect.byName(name), 10f)).toList();
        return registered(type(typeId, tier).effects(effects).build());
    }

    private static void stationChoices() {
        root();
        node("speed", effectType("speed_type", SkillTier.NOTABLE, "TOP_SPEED_PERCENT"), ROOT);
        node("cloak", effectType("cloak_type", SkillTier.NOTABLE, "PHASE_CLOAK_COOLDOWN_PERCENT"), ROOT);
        node("system", effectType("system_type", SkillTier.NOTABLE, "SYSTEM_COOLDOWN_PERCENT"), ROOT);
        node("wings", effectType("wings_type", SkillTier.NOTABLE, "FIGHTER_WEAPON_DAMAGE_PERCENT"), ROOT);
        node("capacitors", effectType("capacitors_type", SkillTier.NOTABLE, "FLUX_CAPACITY_PERCENT"), ROOT);
        node("speed_small", effectType("speed_small_type", SkillTier.SMALL, "MANEUVERABILITY_PERCENT"), ROOT);
        node("flux_small", effectType("flux_small_type", SkillTier.SMALL, "FLUX_DISSIPATION_PERCENT"), ROOT);
    }

    @Test
    void stationsNeverTakeMovementPhaseShipSystemOrFighterNodesWithoutBays() {
        stationChoices();

        for (long seed = 1; seed <= 20; seed++) {
            List<String> allocated = allocated(generate(STATION, null, 2, NpcHullMods.NONE, NpcFreedOp.NONE, seed));

            assertEquals(Set.of(ROOT, "capacitors", "flux_small"), Set.copyOf(allocated), "seed " + seed);
        }
    }

    @Test
    void stationsWithHangarModulesCanTakeFighterNodesAndOtherShipsKeepTheFullChoice() {
        stationChoices();
        ShipProfile carrierStation = ShipProfileFixture.of(HullSize.CAPITAL_SHIP, ShieldType.NONE).fighterBays(4)
                .weaponKinds(Set.of(WeaponKind.BALLISTIC)).flagship(true).baseArmor(1600f).station(true).build();
        ShipProfile cruiser = ShipProfileFixture.of(HullSize.CRUISER, ShieldType.FRONT).weaponKinds(Set.of(WeaponKind.BALLISTIC)).build();
        boolean stationTookWings = false;
        boolean cruiserTookMovement = false;
        for (long seed = 1; seed <= 40; seed++) {
            stationTookWings |= allocated(generate(carrierStation, null, 1, NpcHullMods.NONE, NpcFreedOp.NONE, seed)).contains("wings");
            List<String> cruiserNodes = allocated(generate(cruiser, null, 1, NpcHullMods.NONE, NpcFreedOp.NONE, seed));
            cruiserTookMovement |= cruiserNodes.contains("speed") || cruiserNodes.contains("speed_small");
        }

        assertTrue(stationTookWings);
        assertTrue(cruiserTookMovement);
    }

    @Test
    void aStationKeepsNodesWhoseMovementEffectComesWithAUsefulOne() {
        root();
        node("mixed", effectType("mixed_type", SkillTier.NOTABLE, "TOP_SPEED_PERCENT", "FLUX_CAPACITY_PERCENT"), ROOT);

        assertTrue(allocated(generate(STATION, null, 1, NpcHullMods.NONE, NpcFreedOp.NONE, 1L)).contains("mixed"));
    }

    @Test
    void aStationsChoiceNodeTakesTheOptionItCanUse() {
        root();
        effectType("speed_option", SkillTier.SMALL, "TOP_SPEED_PERCENT");
        effectType("flux_option", SkillTier.SMALL, "FLUX_CAPACITY_PERCENT");
        node("optional", registered(type("optional_type", SkillTier.SMALL)
                .choiceOptionIds(List.of("speed_option", "flux_option")).build()), ROOT);

        for (long seed = 1; seed <= 10; seed++) {
            ShipSkillData data = generate(STATION, null, 1, NpcHullMods.NONE, NpcFreedOp.NONE, seed).shipData();

            assertEquals("flux_option", data.getChoiceSelection("optional"), "seed " + seed);
        }
    }
}
