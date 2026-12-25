package exiledsector.skills.npc.faction;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.ProjectFiles;
import exiledsector.TestCsv;
import exiledsector.effectsource.GrantedNodeOrigin;
import exiledsector.effectsource.GrantedNodes;
import exiledsector.effectsource.NpcBonusScale;
import exiledsector.effectsource.ShipEffectContext;
import exiledsector.effectsource.SkillTreeEffectSource;
import exiledsector.skills.npc.grant.NpcGrantOrigin;
import exiledsector.skills.npc.grant.NpcGrantSource;
import exiledsector.skills.npc.grant.NpcGrants;
import exiledsector.skills.EffectContribution;
import exiledsector.skills.EffectTotals;
import exiledsector.skills.NotableEffectScaling;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillTreeDomain;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.npc.build.NpcBuildRequest;
import exiledsector.skills.npc.build.RealSkillData;
import exiledsector.skills.npc.level.NpcBuildQuality;
import exiledsector.skills.npc.scoring.NpcMobility;
import exiledsector.skills.npc.scoring.NpcNodeTags;
import exiledsector.skills.npc.scoring.NpcSynergies;
import exiledsector.skills.npc.ship.NpcFastHulls;
import exiledsector.skills.npc.ship.NpcFreedOp;
import exiledsector.skills.npc.ship.NpcHullFrame;
import exiledsector.skills.npc.ship.NpcHullMods;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.npc.weapon.NpcAxisTags;
import exiledsector.skills.npc.weapon.NpcJobs;
import exiledsector.skills.npc.weapon.NpcWeaponOverrides;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.special.SpecialSkillEffect;
import exiledsector.skills.tags.ShipProfile;
import exiledsector.skills.tags.ShipProfileFixture;
import exiledsector.skills.tags.WeaponKind;
import exiledsector.skills.unlock.NodeGates;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestVariant;
import exiledsector.testkit.TestWeaponSpec;
import org.json.JSONArray;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static exiledsector.skills.npc.weapon.NpcSampleWeapons.antimatterBlaster;
import static exiledsector.skills.npc.weapon.NpcSampleWeapons.gravitonBeam;
import static exiledsector.skills.npc.weapon.NpcSampleWeapons.heavyAutocannon;
import static exiledsector.skills.npc.weapon.NpcSampleWeapons.heavyMauler;
import static exiledsector.skills.npc.weapon.NpcSampleWeapons.infraredPulseLaser;
import static exiledsector.skills.npc.weapon.NpcSampleWeapons.ionBeam;
import static exiledsector.skills.npc.weapon.NpcSampleWeapons.lightMortar;
import static exiledsector.skills.npc.weapon.NpcSampleWeapons.lightNeedler;
import static exiledsector.skills.npc.weapon.NpcSampleWeapons.pulseLaser;
import static exiledsector.skills.npc.weapon.NpcSampleWeapons.tacticalLaser;
import static exiledsector.skills.npc.weapon.NpcSampleWeapons.vulcan;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;

class NpcVolumeGrantsTest {

    private static final String SINDRIAN = "sindrian_dictat";
    private static final String TRI_TACHYON = "tritachyon";
    private static final String PERSEAN = "persean_league";
    private static final NpcHullFrame GUNSHIP = new NpcHullFrame(false, false, 0, false);
    private static final int SEEDS = 20;
    private static final float FULL_LEVEL = 1f;
    private static final float NPC_BONUS_SCALE = 1.5f;
    private static final float GRANTED_FLUX = 10f;
    private static final SkillEffect FLUX_CAPACITY = SkillEffect.byName("FLUX_CAPACITY_PERCENT");
    private static final NpcGrantOrigin UNSCALED_ORIGIN = new NpcGrantOrigin(SkillTreeDomain.ID, "unscaledTestGrant", null);
    private static final String OMEGA = "omega";
    private static final String FOUND_OMEGA_KEY = "$exiledSector_foundOmega";

    @RegisterExtension
    final TestGame game = new TestGame();

    private static WeaponSpecAPI ionCannon() {
        return TestWeaponSpec.weapon("ioncannon").type(WeaponType.ENERGY)
                .damageType(DamageType.ENERGY).range(400f).damagePerShot(100f).dps(100f).emp(400f, 0f)
                .fluxPerDamage(1f).build();
    }

    @BeforeEach
    void loadTreeAndWeaponRoles() throws Exception {
        RealSkillData.load();
        game.weapons(vulcan(), lightNeedler(), lightMortar(), heavyAutocannon(), heavyMauler(), tacticalLaser(), gravitonBeam(), ionBeam(),
                ionCannon(), pulseLaser(), infraredPulseLaser(), antimatterBlaster());
        TestCsv.serve(game.settings(), NpcJobs.JOB_COLUMN, NpcJobs.DATA_PATH, ProjectFiles.csvRows(NpcJobs.DATA_PATH));
        TestCsv.serve(game.settings(), NpcAxisTags.AXIS_COLUMN, NpcAxisTags.DATA_PATH, ProjectFiles.csvRows(NpcAxisTags.DATA_PATH));
        TestCsv.serve(game.settings(), NpcWeaponOverrides.WEAPON_COLUMN, NpcWeaponOverrides.DATA_PATH, ProjectFiles.csvRows(NpcWeaponOverrides.DATA_PATH));
        TestCsv.serve(game.settings(), "type", NpcNodeTags.DATA_PATH, ProjectFiles.csvRows(NpcNodeTags.DATA_PATH));
        TestCsv.serve(game.settings(), "from", NpcSynergies.DATA_PATH, ProjectFiles.csvRows(NpcSynergies.DATA_PATH));
        NpcJobs.load();
        NpcAxisTags.load();
        NpcWeaponOverrides.load();
        NpcNodeTags.load();
        NpcSynergies.load();
    }

    private static NpcBuildRequest request(NpcBuildQuality quality, String... weaponIds) {
        TestVariant variant = TestVariant.variant();
        Set<WeaponKind> kinds = EnumSet.noneOf(WeaponKind.class);
        for (int index = 0; index < weaponIds.length; index++) {
            WeaponSpecAPI spec = Global.getSettings().getWeaponSpec(weaponIds[index]);
            variant.weapon("slot_" + index, spec);
            kinds.add(spec.getType() == WeaponType.ENERGY ? WeaponKind.ENERGY : WeaponKind.BALLISTIC);
            if (spec.isBeam()) {
                kinds.add(WeaponKind.BEAM);
            } else if (spec.getType() == WeaponType.ENERGY) {
                kinds.add(WeaponKind.NON_BEAM_ENERGY);
            }
        }
        ShipProfile profile = ShipProfileFixture.of(HullSize.CRUISER, ShieldType.FRONT).weaponKinds(kinds).baseArmor(800f).build();
        return new NpcBuildRequest(profile, null, NpcHullMods.NONE, NpcFreedOp.NONE, 30, null, "test_hull", List.of(), List.of())
                .withFleetBuild(NpcWeaponShare.of(variant.build()), null).withHullFrame(GUNSHIP).withFittedWeapons(List.of(weaponIds), quality);
    }

    private static NpcVolumeGrants.Picks pick(String volume, NpcBuildRequest request, long seed) {
        return NpcVolumeGrants.pick(volume, request, FULL_LEVEL, new Random(seed));
    }

    private static String bestNotable(String volume, NpcBuildRequest request) {
        NpcVolumeGrants.Picks picks = pick(volume, request, 1L);
        return picks.notables().isEmpty() ? null : picks.notables().get(0).nodeId();
    }

    @Test
    void aSindrianBeamShipIsGrantedLionsGaze() {
        NpcBuildRequest beamShip = request(NpcBuildQuality.FACTION, "gravitonbeam", "gravitonbeam", "taclaser", "taclaser");

        assertEquals("lions_gaze_1", bestNotable(SINDRIAN, beamShip), String.valueOf(pick(SINDRIAN, beamShip, 1L)));
    }

    private static boolean mainlyMobility(String nodeId) {
        return NpcMobility.mainlyServes(SkillTree.get(nodeId).getType());
    }

    @Test
    void aFastHullTakesMobilityGrantsOnlyOnceNoOtherNotableOrWheelNodeFits() {
        NpcBuildRequest gunShip = request(NpcBuildQuality.UNCAPPED, "heavyac", "heavyac", "heavymauler", "lightneedler");
        boolean slowHullGrantedMobilityEarly = false;
        for (long seed = 0; seed < SEEDS; seed++) {
            List<Boolean> mobilityOrder = pick(SINDRIAN, gunShip, seed).notables().stream().map(grant -> mainlyMobility(grant.nodeId())).toList();
            slowHullGrantedMobilityEarly |= !mobilityOrder.stream().sorted().toList().equals(mobilityOrder);
        }
        assertTrue(slowHullGrantedMobilityEarly);

        try (MockedStatic<NpcFastHulls> fastHulls = Mockito.mockStatic(NpcFastHulls.class)) {
            fastHulls.when(() -> NpcFastHulls.fast("test_hull")).thenReturn(true);
            for (long seed = 0; seed < SEEDS; seed++) {
                NpcVolumeGrants.Picks picks = pick(SINDRIAN, gunShip, seed);
                List<Boolean> notableOrder = picks.notables().stream().map(grant -> mainlyMobility(grant.nodeId())).toList();
                assertEquals(notableOrder.stream().sorted().toList(), notableOrder, String.valueOf(picks));
                List<Boolean> mobilityOrder = picks.smallNodes().stream().map(grant -> mainlyMobility(grant.nodeId())).toList();
                assertEquals(mobilityOrder.stream().sorted().toList(), mobilityOrder, String.valueOf(picks));
            }
        }
    }

    @Test
    void aSindrianShipWithoutBeamsIsNeverGrantedLionsGaze() {
        NpcBuildRequest gunShip = request(NpcBuildQuality.UNCAPPED, "heavyac", "heavyac", "heavymauler", "lightneedler");

        for (long seed = 0; seed < SEEDS; seed++) {
            assertTrue(pick(SINDRIAN, gunShip, seed).notables().stream().noneMatch(grant -> grant.nodeId().equals("lions_gaze_1")));
        }
    }

    @Test
    void aTriTachyonShipThatDisablesIsGrantedIonCascadeAndOneThatDoesNotIsNot() {
        NpcBuildRequest ionShip = request(NpcBuildQuality.FACTION, "ioncannon", "ioncannon", "ionbeam", "ionbeam");
        NpcBuildRequest pulseShip = request(NpcBuildQuality.FACTION, "pulselaser", "pulselaser", "irpulse", "irpulse");

        assertEquals("ion_cascade_1", bestNotable(TRI_TACHYON, ionShip),
                String.valueOf(pick(TRI_TACHYON, request(NpcBuildQuality.UNCAPPED, "ioncannon", "ioncannon", "ionbeam", "ionbeam"), 1L)));
        assertNotEquals("ion_cascade_1", bestNotable(TRI_TACHYON, pulseShip), String.valueOf(pick(TRI_TACHYON, pulseShip, 1L)));
    }

    @Test
    void aTriTachyonShipFiringHighExplosiveWithoutEmpIsNeverGrantedIonCascade() {
        NpcBuildRequest blasterShip = request(NpcBuildQuality.UNCAPPED, "amblaster", "amblaster", "heavymauler", "heavymauler");

        for (long seed = 0; seed < SEEDS; seed++) {
            NpcVolumeGrants.Picks picks = pick(TRI_TACHYON, blasterShip, seed);
            assertTrue(picks.notables().stream().noneMatch(grant -> grant.nodeId().equals("ion_cascade_1")), String.valueOf(picks));
        }
        assertEquals(Set.of("disable"), NpcNodeTags.requiredAxisIds(SkillTree.get("ion_cascade_1").getType()));
    }

    @Test
    void aLeagueEnergyShipIsGrantedLeaguePicketTargetingAndItsSensorWheel() {
        NpcBuildRequest energyShip = request(NpcBuildQuality.FACTION, "pulselaser", "pulselaser", "gravitonbeam", "heavyac");

        NpcVolumeGrants.Picks picks = pick(PERSEAN, energyShip, 1L);

        assertEquals("league_picket_targeting_1", picks.notables().get(0).nodeId(), String.valueOf(picks));
        assertTrue(picks.smallNodes().stream().anyMatch(grant -> grant.nodeId().startsWith("sensor_strength_")), String.valueOf(picks));
    }

    @Test
    void eachBuildQualityIsGrantedItsCountOfNotablesAndWheelNodesAllFromTheVolume() {
        for (NpcBuildQuality quality : NpcBuildQuality.values()) {
            NpcVolumeGrants.Offer offer = NpcVolumeGrants.offerFor(quality, FULL_LEVEL);
            NpcVolumeGrants.Picks picks = pick(PERSEAN, request(quality, "pulselaser", "pulselaser", "gravitonbeam", "heavyac"), 3L);

            assertEquals(offer.notables(), picks.notables().size(), quality + " " + picks);
            assertEquals(offer.smallNodes(), picks.smallNodes().size(), quality + " " + picks);
            for (String nodeId : picks.nodeIds()) {
                SkillNode node = SkillTree.get(nodeId);
                assertEquals(PERSEAN, node.getVolume(), nodeId);
            }
            picks.smallNodes().forEach(grant -> assertEquals(SkillTier.SMALL, SkillTree.get(grant.nodeId()).getType().getTier(), grant.nodeId()));
            assertEquals(picks.nodeIds().size(), new HashSet<>(picks.nodeIds()).size());
        }
        assertEquals(new NpcVolumeGrants.Offer(1, 2), NpcVolumeGrants.offerFor(NpcBuildQuality.LOW, FULL_LEVEL));
        assertEquals(new NpcVolumeGrants.Offer(2, 3), NpcVolumeGrants.offerFor(NpcBuildQuality.FACTION, FULL_LEVEL));
        assertEquals(new NpcVolumeGrants.Offer(5, 6), NpcVolumeGrants.offerFor(NpcBuildQuality.UNCAPPED, FULL_LEVEL));
    }

    @Test
    void eliteFleetsRampFromTheFactionCountsAtLowLevelUpToTheFullOfferAtTheLevelCap() {
        assertEquals(new NpcVolumeGrants.Offer(2, 3), NpcVolumeGrants.offerFor(NpcBuildQuality.UNCAPPED, 0f));
        assertEquals(new NpcVolumeGrants.Offer(4, 5), NpcVolumeGrants.offerFor(NpcBuildQuality.UNCAPPED, 0.6f));
        assertEquals(new NpcVolumeGrants.Offer(5, 6), NpcVolumeGrants.offerFor(NpcBuildQuality.UNCAPPED, FULL_LEVEL));
        assertEquals(new NpcVolumeGrants.Offer(1, 2), NpcVolumeGrants.offerFor(NpcBuildQuality.LOW, 0f));
        assertEquals(new NpcVolumeGrants.Offer(2, 3), NpcVolumeGrants.offerFor(NpcBuildQuality.FACTION, 0f));
    }

    @Test
    void smallNodesFillTheFirstNotablesWheelBeforeTheNext() {
        NpcVolumeGrants.Picks picks = pick(PERSEAN, request(NpcBuildQuality.UNCAPPED, "pulselaser", "pulselaser", "gravitonbeam", "heavyac"), 3L);
        List<String> wheelOrder = picks.smallNodes().stream().map(NpcVolumeGrants.Grant::wheelOf).toList();
        List<String> notableOrder = picks.notables().stream().map(NpcVolumeGrants.Grant::nodeId).toList();

        for (int index = 1; index < wheelOrder.size(); index++) {
            assertTrue(notableOrder.indexOf(wheelOrder.get(index - 1)) <= notableOrder.indexOf(wheelOrder.get(index)), String.valueOf(picks));
        }
        assertEquals(notableOrder.get(0), wheelOrder.get(0), String.valueOf(picks));
    }

    @Test
    void aFactionWithNoVolumeIsGrantedNothing() throws Exception {
        TestFactionVolumes.load(game.settings(), new JSONArray("[{\"faction\": \"hegemony\", \"volume\": \"hegemony\"}]"));

        assertEquals("hegemony", NpcVolumeGrants.volumeOf("hegemony"));
        assertNull(NpcVolumeGrants.volumeOf("independent"));
        assertNull(NpcVolumeGrants.volumeOf(null));
        assertEquals(List.of(), NpcVolumeGrants.pick(null, request(NpcBuildQuality.UNCAPPED, "pulselaser"), FULL_LEVEL, new Random(1L)).nodeIds());
        assertEquals(List.of(), NpcVolumeGrants.pick("core", request(NpcBuildQuality.UNCAPPED, "pulselaser"), FULL_LEVEL, new Random(1L)).nodeIds());
    }

    @Test
    void theSameSeedGrantsTheSameNodes() {
        NpcBuildRequest ship = request(NpcBuildQuality.UNCAPPED, "pulselaser", "pulselaser", "ionbeam", "gravitonbeam");
        Set<List<String>> grantsBySeed = new HashSet<>();

        for (long seed = 0; seed < SEEDS; seed++) {
            assertEquals(pick(TRI_TACHYON, ship, seed).nodeIds(), pick(TRI_TACHYON, ship, seed).nodeIds());
            grantsBySeed.add(pick(TRI_TACHYON, ship, seed).nodeIds());
        }
        assertTrue(grantsBySeed.size() > 1, String.valueOf(grantsBySeed));
    }

    @Test
    void chartGrantsAreNeverPickedAgain() {
        NpcBuildRequest beamShip = request(NpcBuildQuality.FACTION, "gravitonbeam", "gravitonbeam", "taclaser", "taclaser")
                .withMoreGrants(List.of("lions_gaze_1"));

        assertTrue(pick(SINDRIAN, beamShip, 1L).nodeIds().stream().noneMatch("lions_gaze_1"::equals));
    }

    @Test
    void aChartGrantThatDropsTheShieldKeepsShieldNotablesFromBeingGranted() {
        NpcBuildRequest gunShip = request(NpcBuildQuality.UNCAPPED, "heavyac", "heavyac", "heavymauler", "lightneedler");
        NpcBuildRequest shuntedGunShip = gunShip.withMoreGrants(List.of("shield_shunt_1"));

        assertTrue(pick(SINDRIAN, gunShip, 1L).nodeIds().contains("sindrian_shielding_1"), String.valueOf(pick(SINDRIAN, gunShip, 1L)));
        for (long seed = 0; seed < SEEDS; seed++) {
            assertFalse(pick(SINDRIAN, shuntedGunShip, seed).nodeIds().contains("sindrian_shielding_1"));
        }
    }

    @Test
    void omegaNodesAreGrantedOnlyOnceTheOmegaGateIsOpen() throws Exception {
        NodeGates.register(ProjectFiles.readJson(ProjectFiles.gameFile(NodeGates.DATA_PATH)));
        NpcBuildRequest energyShip = request(NpcBuildQuality.UNCAPPED, "pulselaser", "pulselaser", "gravitonbeam", "irpulse");

        assertEquals(List.of(), pick(OMEGA, energyShip, 1L).nodeIds());
        game.sector().getPlayerMemoryWithoutUpdate().set(FOUND_OMEGA_KEY, true);

        assertFalse(pick(OMEGA, energyShip, 1L).nodeIds().isEmpty());
        assertTrue(pick(OMEGA, energyShip, 1L).nodeIds().stream().allMatch(nodeId -> OMEGA.equals(SkillTree.get(nodeId).getVolume())));
    }

    @Test
    void aRejectedNotableIsReplacedByTheNextCandidateAndTakesItsWheelWithIt() {
        NpcBuildRequest beamShip = request(NpcBuildQuality.FACTION, "gravitonbeam", "gravitonbeam", "taclaser", "taclaser");
        NpcVolumeGrants.Picks first = pick(SINDRIAN, beamShip, 1L);

        NpcVolumeGrants.Picks refilled = NpcVolumeGrants.pick(SINDRIAN, beamShip, FULL_LEVEL, Set.of("lions_gaze_1"), new Random(1L));

        assertEquals("lions_gaze_1", first.notables().get(0).nodeId());
        assertEquals(first.notables().size(), refilled.notables().size(), String.valueOf(refilled));
        assertFalse(refilled.nodeIds().contains("lions_gaze_1"));
        assertTrue(refilled.smallNodes().stream().noneMatch(grant -> "lions_gaze_1".equals(grant.wheelOf())));
    }

    @Test
    void aWheelNodeIsKeptOnlyWhileItsNotableWasPlaced() {
        NpcVolumeGrants.Picks picks = new NpcVolumeGrants.Picks(SINDRIAN,
                List.of(new NpcVolumeGrants.Grant("lions_gaze_1", "beam", null), new NpcVolumeGrants.Grant("honor_guard_1", "general", null)),
                List.of(new NpcVolumeGrants.Grant("additional_beam_splits_1", "wheel", "lions_gaze_1"),
                        new NpcVolumeGrants.Grant("top_speed_11", "wheel", "honor_guard_1")));
        Set<String> placed = Set.of("honor_guard_1", "additional_beam_splits_1", "top_speed_11");

        assertEquals(Set.of("lions_gaze_1"), picks.notablesMissingFrom(placed::contains));
        assertEquals(List.of("honor_guard_1", "top_speed_11"), picks.keptIn(placed::contains));
    }

    @Test
    void recordingAShipsGrantsDropsShipsThatLeftTheFleet() {
        FleetMemberAPI first = TestMember.member("first").variant(TestVariant.create()).build();
        FleetMemberAPI second = TestMember.member("second").variant(TestVariant.create()).build();
        CampaignFleetAPI fleet = TestFleet.of(first, second);
        NpcVolumeGrants.record(fleet, "first", SINDRIAN, List.of("lions_gaze_1"));

        fleet.getFleetData().removeFleetMember(first);
        NpcVolumeGrants.record(fleet, "second", SINDRIAN, List.of("honor_guard_1"));

        assertEquals(List.of(), NpcGrants.nodeIdsFor(fleet.getMemoryWithoutUpdate(), "first"));
        assertEquals(List.of("honor_guard_1"), NpcGrants.nodeIdsFor(fleet.getMemoryWithoutUpdate(), "second"));
    }

    @Test
    void recordingNoGrantsForARebuiltShipDropsItsEarlierGrantsAndKeepsTheOthers() {
        FleetMemberAPI rebuilt = TestMember.member("rebuilt").variant(TestVariant.create()).build();
        FleetMemberAPI kept = TestMember.member("kept").variant(TestVariant.create()).build();
        CampaignFleetAPI fleet = TestFleet.of(rebuilt, kept);
        NpcVolumeGrants.record(fleet, "rebuilt", SINDRIAN, List.of("lions_gaze_1"));
        NpcVolumeGrants.record(fleet, "kept", SINDRIAN, List.of("honor_guard_1"));

        NpcVolumeGrants.record(fleet, "rebuilt", SINDRIAN, List.of());

        assertEquals(List.of(), NpcGrants.nodeIdsFor(fleet.getMemoryWithoutUpdate(), "rebuilt"));
        assertEquals(List.of("honor_guard_1"), NpcGrants.nodeIdsFor(fleet.getMemoryWithoutUpdate(), "kept"));
    }

    @Test
    void recordingNoGrantsForAShipWithoutAnyLeavesTheFleetUntouched() {
        CampaignFleetAPI fleet = TestFleet.of(TestMember.member("first").variant(TestVariant.create()).build());

        NpcVolumeGrants.record(fleet, "first", SINDRIAN, List.of());

        assertTrue(NpcGrants.recorded(fleet).isEmpty());
    }

    @Test
    void volumeGrantsScaleWithTheNpcBonusLikeTreeNodesWhileOtherGrantsStayUnscaled() {
        FleetMemberAPI member = TestMember.member("first").variant(TestVariant.create()).build();
        FleetMemberAPI chartOnly = TestMember.member("second").variant(TestVariant.create()).build();
        CampaignFleetAPI fleet = TestFleet.of(member, chartOnly);
        NpcVolumeGrants.record(fleet, "first", SINDRIAN, List.of("lions_gaze_1"));
        NpcGrants.writer(UNSCALED_ORIGIN).memberNodes("first", List.of("honor_guard_1")).memberNodes("second", List.of("honor_guard_1")).writeTo(fleet);
        ShipEffectContext context = new ShipEffectContext(null, member, member.getVariant(), HullSize.CRUISER);
        List<EffectContribution> contributions;
        float volumeShipScale;
        float otherShipScale;
        try (MockedStatic<GrantedNodes> grantedNodes = Mockito.mockStatic(GrantedNodes.class);
             MockedStatic<NpcBonusScale> bonusScale = Mockito.mockStatic(NpcBonusScale.class)) {
            grantedNodes.when(() -> GrantedNodes.withoutTree(anyList(), any(), anyString())).thenAnswer(call -> grantedFlux(call.getArgument(0)));
            bonusScale.when(() -> NpcBonusScale.forShip(any(), any())).thenReturn(NPC_BONUS_SCALE);
            contributions = NpcGrantSource.INSTANCE.contributions(context);
            volumeShipScale = SkillTreeEffectSource.INSTANCE.bonusScale(context);
            otherShipScale = SkillTreeEffectSource.INSTANCE.bonusScale(new ShipEffectContext(null, chartOnly, chartOnly.getVariant(), HullSize.CRUISER));
        }
        EffectTotals totals = EffectTotals.of(contributions, NPC_BONUS_SCALE);

        assertEquals(NPC_BONUS_SCALE, volumeShipScale);
        assertEquals(1f, otherShipScale);
        assertEquals(2, contributions.size());
        for (EffectContribution contribution : totals.contributions()) {
            boolean volume = "Sindrian volume".equals(NpcGrantSource.INSTANCE.originName(contribution.origin(), null));
            assertEquals(volume ? GRANTED_FLUX * NPC_BONUS_SCALE : GRANTED_FLUX, contribution.effects().get(0).magnitude(), 0.001f);
            assertEquals(volume, contribution.bonusScaled());
        }
    }

    @Test
    void aGrantedVolumeNotableCompetesForTheEliteBoostLikeATreeNotable() {
        FleetMemberAPI member = TestMember.member("first").variant(TestVariant.create()).build();
        CampaignFleetAPI fleet = TestFleet.of(member);
        NpcVolumeGrants.record(fleet, "first", SINDRIAN, List.of("lions_gaze_1"));
        ShipEffectContext context = new ShipEffectContext(null, member, member.getVariant(), HullSize.CRUISER);
        List<EffectContribution> contributions;
        try (MockedStatic<GrantedNodes> grantedNodes = Mockito.mockStatic(GrantedNodes.class)) {
            grantedNodes.when(() -> GrantedNodes.withoutTree(anyList(), any(), anyString())).thenAnswer(call -> {
                List<String> nodeIds = call.getArgument(0);
                return nodeIds.stream().map(nodeId -> new EffectContribution(new GrantedNodeOrigin(nodeId, nodeId, true), "granted_" + nodeId + "_",
                        List.of(new SkillTypeEffect(FLUX_CAPACITY, GRANTED_FLUX)), null, null, false, false)).toList();
            });
            contributions = new ArrayList<>(NpcGrantSource.INSTANCE.contributions(context));
        }
        contributions.add(new EffectContribution("elite", "elite_", List.of(new SkillTypeEffect(SpecialSkillEffect.CHOSEN_NOTABLES_EFFECT_PERCENT,
                NpcGrantSource.ELITE_NOTABLE_EFFECT_PERCENT)), null, null, false, false));

        List<EffectContribution> scaled = NotableEffectScaling.withScaledNotables(contributions);

        assertEquals(GRANTED_FLUX * (1f + NpcGrantSource.ELITE_NOTABLE_EFFECT_PERCENT / 100f), scaled.get(0).effects().get(0).magnitude(), 0.001f);
    }

    private static List<EffectContribution> grantedFlux(List<String> nodeIds) {
        List<EffectContribution> granted = new ArrayList<>();
        nodeIds.forEach(nodeId -> granted.add(new EffectContribution(new GrantedNodeOrigin(nodeId, nodeId, true), "granted_" + nodeId + "_",
                List.of(new SkillTypeEffect(FLUX_CAPACITY, GRANTED_FLUX)), null, null, false, false)));
        return granted;
    }

    @Test
    void recordedGrantsShowInTheStatSheetUnderTheVolumesNameAndKeepOtherShipsGrants() {
        FleetMemberAPI first = TestMember.member("first").variant(TestVariant.create()).build();
        FleetMemberAPI second = TestMember.member("second").variant(TestVariant.create()).build();
        CampaignFleetAPI fleet = TestFleet.of(first, second);

        NpcVolumeGrants.record(fleet, "first", SINDRIAN, List.of("lions_gaze_1"));
        NpcVolumeGrants.record(fleet, "second", SINDRIAN, List.of("honor_guard_1"));

        assertEquals(List.of("lions_gaze_1"), NpcGrants.nodeIdsFor(fleet.getMemoryWithoutUpdate(), "first"));
        assertEquals(List.of("honor_guard_1"), NpcGrants.nodeIdsFor(fleet.getMemoryWithoutUpdate(), "second"));
        List<EffectContribution> contributions;
        try (MockedStatic<GrantedNodes> grantedNodes = Mockito.mockStatic(GrantedNodes.class)) {
            grantedNodes.when(() -> GrantedNodes.withoutTree(anyList(), any(), anyString())).thenAnswer(call -> {
                List<String> nodeIds = call.getArgument(0);
                List<EffectContribution> granted = new ArrayList<>();
                nodeIds.forEach(nodeId -> granted.add(EffectContribution.scaledPermanent(new GrantedNodeOrigin(nodeId, nodeId, false), "granted_" + nodeId + "_",
                        List.of(new SkillTypeEffect(SkillEffect.byName("FLUX_CAPACITY_PERCENT"), 10f)))));
                return granted;
            });
            contributions = NpcGrantSource.INSTANCE.contributions(new ShipEffectContext(null, first, null, HullSize.CRUISER));
        }

        assertEquals(1, contributions.size());
        assertEquals("Sindrian volume", NpcGrantSource.INSTANCE.originName(contributions.get(0).origin(), null));
    }
}
