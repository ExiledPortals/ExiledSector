package exiledsector.skills.npc.flux;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FactionDoctrineAPI;
import com.fs.starfarer.api.campaign.listeners.ListenerManagerAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.HullModEffect;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.fleets.DefaultFleetInflaterParams;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;
import com.fs.starfarer.api.loading.HullModSpecAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.ProjectFiles;
import exiledsector.TestCsv;
import exiledsector.effectsource.SkillTreeHullMod;
import exiledsector.skills.npc.grant.NpcGrants;
import exiledsector.skills.hullmod.InstalledHullMods;
import exiledsector.skills.SkillTreeDomain;
import exiledsector.skills.npc.elite.NpcEliteShips;
import exiledsector.skills.npc.elite.TestEliteAuras;
import exiledsector.skills.npc.faction.NpcVolumeGrants;
import exiledsector.skills.npc.inflate.NpcFitRoles;
import exiledsector.skills.npc.inflate.NpcFleetInflater;
import exiledsector.skills.npc.inflate.NpcShipJobs;
import exiledsector.skills.npc.record.NpcTreeRecords;
import exiledsector.skills.npc.role.NpcRoles;
import exiledsector.skills.npc.weapon.NpcAxisTags;
import exiledsector.skills.npc.weapon.NpcJobs;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestStats;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import static exiledsector.skills.npc.flux.NpcFluxWeapons.slot;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class NpcFluxBalanceAutofitTest {

    private static final float DISSIPATION_PER_VENT = 10f;
    private static final String MEDIUM_LEFT = "MED_L";
    private static final String MEDIUM_RIGHT = "MED_R";
    private static final String SMALL_LEFT = "SM_L";
    private static final String SMALL_RIGHT = "SM_R";
    private static final int TEMPLATE_WEAPON_OP = 32;
    private static final String MEMBER_ID = "m1";
    private static final int SPARE_ORDNANCE = 2;
    private static final long SEED = 3L;
    private static final String TREE_MOD = "tree";
    private static final String TREE_RECORD = "tree";
    private static final int HULL_MOD_COST = 5;
    private static final String APPLIED_TREE_TAG = "test_tree_applied";
    private static final String GRANT_MOD = "grant";
    private static final float GRANTED_BALLISTIC_COST_MULT = 0.5f;
    private static final String PIRATE_VOLUME = "pirate";
    private static final String FLUX_COST_NODE = "pirate_weapon_flux_cost_1";
    private static final float TACTICAL_BEAM_OP = 6f;
    private static final float CHEAP_BEAM_OP = 3f;
    private static final float TREE_SMALL_ENERGY_DISCOUNT = 2f;
    private static final int TREE_OP = 3;
    private static final float TREE_DISSIPATION_CUT = 0.25f;
    private static final String TREE_SMALL_ENERGY_DISCOUNT_STAT = "test_tree_small_energy_discount";
    private static final String PHANTOM_MOD = "phantom";
    private static final float DISTRIBUTOR_DISSIPATION = 20f;

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private final NpcFluxWeapons weapons = new NpcFluxWeapons();

    @BeforeEach
    void setUp() throws Exception {
        TestCsv.serve(game.settings(), "role", NpcRoles.DATA_PATH, ProjectFiles.csvRows(NpcRoles.DATA_PATH));
        TestCsv.serve(game.settings(), NpcJobs.JOB_COLUMN, NpcJobs.DATA_PATH, ProjectFiles.csvRows(NpcJobs.DATA_PATH));
        TestCsv.serve(game.settings(), NpcAxisTags.AXIS_COLUMN, NpcAxisTags.DATA_PATH, ProjectFiles.csvRows(NpcAxisTags.DATA_PATH));
        NpcRoles.load();
        NpcJobs.load();
        NpcAxisTags.load();
        game.weapons(weapons.all().toArray(new WeaponSpecAPI[0]));
        when(game.settings().getFloat("qualityPerDMod")).thenReturn(0.25f);
        when(game.settings().getFloat(NpcFluxMeter.DISSIPATION_PER_VENT_SETTING)).thenReturn(DISSIPATION_PER_VENT);
        when(game.settings().createEmptyVariant(anyString(), any()))
                .thenAnswer(call -> TestVariant.variant().hullSpec(call.getArgument(1)).hullVariantId(call.getArgument(0)).build());
        ListenerManagerAPI listenerManager = mock(ListenerManagerAPI.class);
        when(game.sector().getListenerManager()).thenReturn(listenerManager);
        List.of(HullMods.FLUX_COIL, HullMods.FLUX_DISTRIBUTOR).forEach(this::hullMod);
    }

    private void hullMod(String hullModId) {
        HullModSpecAPI spec = game.hullMod(hullModId);
        when(spec.getCostFor(any())).thenReturn(HULL_MOD_COST);
        HullModEffect effect = mock(HullModEffect.class);
        when(spec.getEffect()).thenReturn(effect);
    }

    private static ShipHullSpecAPI destroyerHull(int ordnancePoints) {
        return destroyerHull(TestHullSpec.hullSpec(), ordnancePoints);
    }

    private static ShipHullSpecAPI destroyerHull(TestHullSpec hullSpec, int ordnancePoints) {
        return hullSpec.hullSize(HullSize.DESTROYER).ordnancePoints(ordnancePoints).weaponSlots(
                slot(MEDIUM_LEFT, WeaponType.BALLISTIC, WeaponSize.MEDIUM, 20f, 15f),
                slot(MEDIUM_RIGHT, WeaponType.BALLISTIC, WeaponSize.MEDIUM, 20f, -15f),
                slot(SMALL_LEFT, WeaponType.ENERGY, WeaponSize.SMALL, -10f, 10f),
                slot(SMALL_RIGHT, WeaponType.ENERGY, WeaponSize.SMALL, -10f, -10f)).build();
    }

    private FleetMemberAPI lineDestroyer(float hullDissipation) {
        return lineDestroyer(destroyerHull(TEMPLATE_WEAPON_OP + SPARE_ORDNANCE), hullDissipation);
    }

    private FleetMemberAPI lineDestroyer(ShipHullSpecAPI hullSpec, float hullDissipation) {
        ShipVariantAPI template = TestVariant.variant().hullSpec(hullSpec).weapon(MEDIUM_LEFT, weapons.autocannon).weapon(MEDIUM_RIGHT, weapons.autocannon)
                .weapon(SMALL_LEFT, weapons.tacticalBeam).weapon(SMALL_RIGHT, weapons.tacticalBeam).build();
        FleetMemberAPI member = TestMember.member(MEMBER_ID).shipName("ISS Steady").hullSize(HullSize.DESTROYER).hullSpec(hullSpec)
                .stats(TestStats.create()).variant(template).flagship().build();
        member.getStats().getFluxDissipation().setBaseValue(hullDissipation);
        return member;
    }

    private CampaignFleetAPI lineFleet(String fleetId, FleetMemberAPI member) {
        CampaignFleetAPI fleet = TestFleet.of(member);
        when(fleet.getId()).thenReturn(fleetId);
        when(fleet.getFaction().getKnownHullMods()).thenReturn(new LinkedHashSet<>());
        Set<String> knownWeapons = new LinkedHashSet<>(List.of(weapons.autocannon.getWeaponId(), weapons.lightAutocannon.getWeaponId(),
                weapons.tacticalBeam.getWeaponId(), weapons.cheapBeam.getWeaponId()));
        when(fleet.getFaction().getKnownWeapons()).thenReturn(knownWeapons);
        when(fleet.getFaction().isWeaponKnownAt(anyString(), any())).thenReturn(true);
        FactionDoctrineAPI doctrine = mock(FactionDoctrineAPI.class);
        when(fleet.getFaction().getDoctrine()).thenReturn(doctrine);
        fleet.getMemoryWithoutUpdate().set(NpcShipJobs.MEMORY_KEY, new HashMap<>(Map.of(MEMBER_ID, NpcShipJobs.LINE)));
        fleet.getMemoryWithoutUpdate().set(NpcFitRoles.MEMORY_KEY, new HashMap<>(Map.of(MEMBER_ID, "artillery")));
        return fleet;
    }

    private static DefaultFleetInflaterParams params(long seed) {
        DefaultFleetInflaterParams params = new DefaultFleetInflaterParams();
        params.seed = seed;
        params.quality = 2f;
        params.persistent = true;
        return params;
    }

    private static float weaponFlux(ShipVariantAPI variant) {
        NpcFluxMeter meter = new NpcFluxMeter(TestStats.create().getFluxDissipation(), DISSIPATION_PER_VENT, 1f, NpcFluxCosts.UNCHANGED);
        float flux = 0f;
        for (String slotId : variant.getFittedWeaponSlots()) {
            flux += meter.fluxPerSecond(variant.getWeaponSpec(slotId));
        }
        return flux;
    }

    private static float bandLimit(ShipVariantAPI variant, float hullDissipation, float treeMult) {
        return NpcFluxBand.STEADY_LIMIT * (hullDissipation + variant.getNumFluxVents() * DISSIPATION_PER_VENT) * treeMult;
    }

    private static Map<String, String> fitOf(ShipVariantAPI variant) {
        Map<String, String> fit = new TreeMap<>();
        for (String slotId : variant.getFittedWeaponSlots()) {
            fit.put(slotId, variant.getWeaponId(slotId));
        }
        fit.put("vents", String.valueOf(variant.getNumFluxVents()));
        fit.put("capacitors", String.valueOf(variant.getNumFluxCapacitors()));
        return fit;
    }

    private CampaignFleetAPI inflated(FleetMemberAPI member, String fleetId) {
        CampaignFleetAPI fleet = lineFleet(fleetId, member);
        NpcFleetInflater inflater = new NpcFleetInflater(params(SEED));
        when(fleet.getInflater()).thenReturn(inflater);
        inflater.inflate(fleet);
        return fleet;
    }

    private static void settleWithTree(CampaignFleetAPI fleet, FleetMemberAPI member, float treeDissipationMult, int treeOp) {
        NpcFluxSettling settling = NpcFluxBalance.settlingFor(fleet, member);
        assertNotNull(settling);
        NpcTreeRecords.of(fleet.getMemoryWithoutUpdate()).put(member.getId(), TREE_RECORD);
        member.getStats().getFluxDissipation().modifyMult(TREE_MOD, treeDissipationMult);
        settling.afterTree(true, treeOp);
    }

    @Test
    void theFirstInflationLeavesTheAutofitResultForTheTree() {
        FleetMemberAPI member = lineDestroyer(10f);

        CampaignFleetAPI fleet = inflated(member, "fleet-first");

        assertTrue(weaponFlux(member.getVariant()) > bandLimit(member.getVariant(), 10f, 1f), fitOf(member.getVariant()).toString());
        assertNull(NpcFluxImprint.stored(fleet.getMemoryWithoutUpdate(), member.getId()));
    }

    @Test
    void theTreesRealDissipationBalancesTheShipIntoItsBand() {
        FleetMemberAPI member = lineDestroyer(10f);
        CampaignFleetAPI fleet = inflated(member, "fleet-tree");

        settleWithTree(fleet, member, 1.5f, 0);

        ShipVariantAPI fitted = member.getVariant();
        assertTrue(weaponFlux(fitted) <= bandLimit(fitted, 10f, 1.5f), fitOf(fitted).toString());
        assertEquals(fitted.getWeaponId(MEDIUM_LEFT), fitted.getWeaponId(MEDIUM_RIGHT), fitOf(fitted).toString());
        assertEquals(fitted.getWeaponId(SMALL_LEFT), fitted.getWeaponId(SMALL_RIGHT), fitOf(fitted).toString());
        NpcFluxImprint imprint = NpcFluxImprint.stored(fleet.getMemoryWithoutUpdate(), member.getId());
        assertNotNull(imprint);
        assertEquals(1.5f, imprint.dissipationMult(), 0.0001f);
    }

    @Test
    void reinflatingALevelledMemberReproducesThePostTreeFit() {
        FleetMemberAPI levelled = lineDestroyer(10f);
        CampaignFleetAPI firstFleet = inflated(levelled, "fleet-levelled");
        settleWithTree(firstFleet, levelled, 1.5f, 2);
        Map<String, String> postTreeFit = fitOf(levelled.getVariant());

        FleetMemberAPI reinflated = lineDestroyer(10f);
        CampaignFleetAPI secondFleet = lineFleet("fleet-levelled", reinflated);
        MemoryAPI firstMemory = firstFleet.getMemoryWithoutUpdate();
        secondFleet.getMemoryWithoutUpdate().set(NpcFluxImprint.MEMORY_KEY, new HashMap<>((Map<?, ?>) firstMemory.get(NpcFluxImprint.MEMORY_KEY)));
        NpcTreeRecords.of(secondFleet.getMemoryWithoutUpdate()).put(reinflated.getId(), TREE_RECORD);
        new NpcFleetInflater(params(SEED)).inflate(secondFleet);
        settleWithTree(secondFleet, reinflated, 1.5f, 2);

        FleetMemberAPI unlevelled = lineDestroyer(10f);
        inflated(unlevelled, "fleet-levelled");

        assertEquals(postTreeFit, fitOf(reinflated.getVariant()));
        assertNotEquals(postTreeFit, fitOf(unlevelled.getVariant()));
    }

    @Test
    void aPhaseShipSettlesWithTheVentsItWasGivenMovedIntoCapacitors() {
        FleetMemberAPI member = lineDestroyer(destroyerHull(TestHullSpec.hullSpec().phase(), TEMPLATE_WEAPON_OP + SPARE_ORDNANCE), 1000f);
        CampaignFleetAPI fleet = inflated(member, "fleet-phase");
        member.getVariant().setNumFluxCapacitors(0);
        member.getVariant().setNumFluxVents(SPARE_ORDNANCE);

        NpcFluxBalance.settlingFor(fleet, member).afterTree(false, 0);

        ShipVariantAPI fitted = member.getVariant();
        assertEquals(0, fitted.getNumFluxVents(), fitOf(fitted).toString());
        assertTrue(fitted.getNumFluxCapacitors() >= SPARE_ORDNANCE, fitOf(fitted).toString());
    }

    @Test
    void aShipWithoutATreeIsBalancedOnItsOwnStats() {
        FleetMemberAPI member = lineDestroyer(10f);
        CampaignFleetAPI fleet = inflated(member, "fleet-treeless");

        NpcFluxBalance.settlingFor(fleet, member).afterTree(false, 0);

        ShipVariantAPI fitted = member.getVariant();
        assertTrue(weaponFlux(fitted) <= bandLimit(fitted, 10f, 1f), fitOf(fitted).toString());
        assertEquals(NpcFluxImprint.NEUTRAL, NpcFluxImprint.stored(fleet.getMemoryWithoutUpdate(), member.getId()));
    }

    @Test
    void aFitForgottenByALoadIsRebuiltFromTheFittedShipSoItsFluxStillSettlesWhenItsTreeArrives() {
        FleetMemberAPI member = lineDestroyer(10f);
        CampaignFleetAPI fleet = inflated(member, "fleet-loaded");

        new SkillTreeDomain().onGameLoad(false, List.of());
        settleWithTree(fleet, member, 1.5f, 0);

        ShipVariantAPI fitted = member.getVariant();
        assertTrue(weaponFlux(fitted) <= bandLimit(fitted, 10f, 1.5f), fitOf(fitted).toString());
        assertNotNull(NpcFluxImprint.stored(fleet.getMemoryWithoutUpdate(), member.getId()));
    }

    @Test
    void aForgottenFitIsNotRebuiltForAShipWhoseFluxAlreadySettled() {
        FleetMemberAPI member = lineDestroyer(10f);
        CampaignFleetAPI fleet = inflated(member, "fleet-settled-load");
        settleWithTree(fleet, member, 1f, 0);

        new SkillTreeDomain().onGameLoad(false, List.of());

        assertNull(NpcFluxBalance.settlingFor(fleet, member));
    }

    @Test
    void aSettledShipIsNotSettledAgain() {
        FleetMemberAPI member = lineDestroyer(10f);
        CampaignFleetAPI fleet = inflated(member, "fleet-once");

        settleWithTree(fleet, member, 1f, 0);

        assertNull(NpcFluxBalance.settlingFor(fleet, member));
    }

    private static void statsFollowTheTreeAndGrants(FleetMemberAPI member, float treeDissipationMult) {
        doAnswer(call -> {
            ShipVariantAPI variant = member.getVariant();
            boolean skillTreeHullMod = variant.hasHullMod(SkillTreeHullMod.ID);
            StatBonus ballisticCost = member.getStats().getBallisticWeaponFluxCostMod();
            if (skillTreeHullMod) {
                ballisticCost.modifyMult(GRANT_MOD, GRANTED_BALLISTIC_COST_MULT);
            } else {
                ballisticCost.unmodify(GRANT_MOD);
            }
            if (variant.hasTag(APPLIED_TREE_TAG)) {
                member.getStats().getFluxDissipation().modifyMult(TREE_MOD, treeDissipationMult);
            } else {
                member.getStats().getFluxDissipation().unmodify(TREE_MOD);
            }
            return null;
        }).when(member).updateStats();
    }

    private static void grantFluxCostVolumeNodeAndAura(CampaignFleetAPI fleet) {
        NpcGrants.writer(NpcVolumeGrants.originFor(PIRATE_VOLUME)).memberNodes(MEMBER_ID, List.of(FLUX_COST_NODE)).writeTo(fleet);
        NpcGrants.writer(NpcEliteShips.ORIGIN).memberAura(MEMBER_ID, TestEliteAuras.DISCIPLINE).writeTo(fleet);
    }

    private static void levelLikeTheLeveller(CampaignFleetAPI fleet, FleetMemberAPI member, int treeOp) {
        NpcFluxSettling settling = NpcFluxBalance.settlingFor(fleet, member);
        assertNotNull(settling);
        NpcTreeRecords.of(fleet.getMemoryWithoutUpdate()).put(member.getId(), TREE_RECORD);
        member.getVariant().addTag(APPLIED_TREE_TAG);
        settling.afterTree(true, treeOp);
    }

    @Test
    void aShipWithAFluxCostVolumeGrantAndAnAuraEliteGrantIsRebuiltIdenticallyAfterASave() throws Exception {
        TestEliteAuras.register();
        FleetMemberAPI member = lineDestroyer(10f);
        statsFollowTheTreeAndGrants(member, 1.5f);
        ShipVariantAPI stock = member.getVariant();
        CampaignFleetAPI fleet = inflated(member, "fleet-granted");
        grantFluxCostVolumeNodeAndAura(fleet);
        assertTrue(member.getVariant().hasHullMod(SkillTreeHullMod.ID));
        levelLikeTheLeveller(fleet, member, 1);
        Map<String, String> firstFit = fitOf(member.getVariant());

        member.setVariant(stock, false, false);
        new NpcFleetInflater(params(SEED)).inflate(fleet);
        levelLikeTheLeveller(fleet, member, 1);

        assertEquals(firstFit, fitOf(member.getVariant()));
        FleetMemberAPI ungranted = lineDestroyer(10f);
        statsFollowTheTreeAndGrants(ungranted, 1.5f);
        CampaignFleetAPI ungrantedFleet = inflated(ungranted, "fleet-granted");
        levelLikeTheLeveller(ungrantedFleet, ungranted, 1);
        assertNotEquals(fitOf(ungranted.getVariant()), firstFit);
    }

    @Test
    void theBaselineLeavesTheGrantsOutAndTheImprintCarriesThemWithTheTree() throws Exception {
        TestEliteAuras.register();
        FleetMemberAPI member = lineDestroyer(10f);
        statsFollowTheTreeAndGrants(member, 1.5f);
        CampaignFleetAPI fleet = inflated(member, "fleet-imprint");
        grantFluxCostVolumeNodeAndAura(fleet);
        ShipVariantAPI granted = member.getVariant();

        levelLikeTheLeveller(fleet, member, 0);

        NpcFluxImprint imprint = NpcFluxImprint.stored(fleet.getMemoryWithoutUpdate(), member.getId());
        assertEquals(1.5f, imprint.dissipationMult(), 0.0001f);
        assertEquals(GRANTED_BALLISTIC_COST_MULT, imprint.costMults().ballistic(), 0.0001f);
        assertSame(granted, member.getVariant());
        assertTrue(granted.hasHullMod(SkillTreeHullMod.ID));
    }

    @Test
    void anUnlevelledShipsImprintKeepsItsGrants() throws Exception {
        TestEliteAuras.register();
        FleetMemberAPI member = lineDestroyer(10f);
        statsFollowTheTreeAndGrants(member, 1.5f);
        CampaignFleetAPI fleet = inflated(member, "fleet-unlevelled");
        grantFluxCostVolumeNodeAndAura(fleet);

        NpcFluxBalance.settlingFor(fleet, member).afterTree(false, 0);

        NpcFluxImprint imprint = NpcFluxImprint.stored(fleet.getMemoryWithoutUpdate(), member.getId());
        assertEquals(1f, imprint.dissipationMult(), 0.0001f);
        assertEquals(GRANTED_BALLISTIC_COST_MULT, imprint.costMults().ballistic(), 0.0001f);
    }

    private static void costsLessUnderTheTree(WeaponSpecAPI weapon, float ordnancePoints) {
        when(weapon.getOrdnancePointCost(any(), any())).thenAnswer(call -> {
            MutableShipStatsAPI statsForOpCosts = call.getArgument(1);
            ShipVariantAPI priced = statsForOpCosts == null ? null : statsForOpCosts.getVariant();
            boolean underTheTree = priced != null && priced.hasHullMod(SkillTreeHullMod.ID) && priced.hasTag(APPLIED_TREE_TAG);
            return underTheTree ? ordnancePoints - TREE_SMALL_ENERGY_DISCOUNT : ordnancePoints;
        });
    }

    private static void dissipationDropsUnderTheTree(FleetMemberAPI member) {
        doAnswer(call -> {
            if (member.getVariant().hasTag(APPLIED_TREE_TAG)) {
                member.getStats().getFluxDissipation().modifyMult(TREE_MOD, TREE_DISSIPATION_CUT);
            } else {
                member.getStats().getFluxDissipation().unmodify(TREE_MOD);
            }
            return null;
        }).when(member).updateStats();
    }

    private static void levelWithACostCuttingTree(CampaignFleetAPI fleet, FleetMemberAPI member, int treeOp) {
        NpcFluxSettling settling = NpcFluxBalance.settlingFor(fleet, member);
        assertNotNull(settling);
        NpcTreeRecords.of(fleet.getMemoryWithoutUpdate()).put(member.getId(), TREE_RECORD);
        member.getVariant().addMod(SkillTreeHullMod.ID);
        member.getVariant().addTag(APPLIED_TREE_TAG);
        settling.afterTree(true, treeOp);
    }

    @Test
    void aShipWhoseTreeCutsTheCostOfWeaponsTheFluxLoopRemovesIsRebuiltIdenticallyAfterASave() {
        costsLessUnderTheTree(weapons.tacticalBeam, TACTICAL_BEAM_OP);
        costsLessUnderTheTree(weapons.cheapBeam, CHEAP_BEAM_OP);
        FleetMemberAPI member = lineDestroyer(10f);
        dissipationDropsUnderTheTree(member);
        ShipVariantAPI stock = member.getVariant();
        CampaignFleetAPI fleet = inflated(member, "fleet-op-node");
        levelWithACostCuttingTree(fleet, member, TREE_OP);
        Map<String, String> firstFit = fitOf(member.getVariant());
        assertNull(firstFit.get(SMALL_LEFT), firstFit.toString());

        member.setVariant(stock, false, false);
        new NpcFleetInflater(params(SEED)).inflate(fleet);
        levelWithACostCuttingTree(fleet, member, TREE_OP);

        assertEquals(firstFit, fitOf(member.getVariant()));
        ShipVariantAPI rebuilt = member.getVariant();
        assertTrue(NpcFleetInflater.ordnanceOf(fleet).spareOrdnance(rebuilt) >= 0f, firstFit.toString());
    }

    @Test
    void measuringTheBareStatsPutsTheFittedVariantBackEvenWhenTheStatsUpdateFails() {
        ShipVariantAPI fitted = TestVariant.variant().hullSpec(destroyerHull(TEMPLATE_WEAPON_OP)).mods(SkillTreeHullMod.ID).build();
        FleetMemberAPI member = TestMember.member(MEMBER_ID).hullSpec(fitted.getHullSpec()).stats(TestStats.create()).variant(fitted).build();
        CampaignFleetAPI fleet = TestFleet.of(member);
        doThrow(new IllegalStateException("stats update failed")).when(member).updateStats();

        assertThrows(IllegalStateException.class, () -> NpcFluxBaseline.of(fleet.getMemoryWithoutUpdate(), member));

        assertSame(fitted, member.getVariant());
        assertTrue(fitted.hasHullMod(SkillTreeHullMod.ID));
        verify(member).setStatUpdateNeeded(true);
    }

    @Test
    void theBalancedVariantStaysWithinItsOrdnance() {
        FleetMemberAPI member = lineDestroyer(10f);
        CampaignFleetAPI fleet = inflated(member, "fleet-budget");

        settleWithTree(fleet, member, 1f, 3);

        ShipVariantAPI fitted = member.getVariant();
        assertTrue(fitted.getHullSpec().getOrdnancePoints(null) - fitted.computeOPCost(null) >= 3, fitOf(fitted).toString());
    }

    private void skillTreeHullModCutsSmallEnergyCostsUnderTheTree() {
        HullModSpecAPI spec = game.hullMod(SkillTreeHullMod.ID);
        HullModEffect effect = mock(HullModEffect.class);
        when(effect.affectsOPCosts()).thenReturn(true);
        doAnswer(call -> {
            MutableShipStatsAPI statsForOpCosts = call.getArgument(1);
            if (statsForOpCosts.getVariant() != null && statsForOpCosts.getVariant().hasTag(APPLIED_TREE_TAG)) {
                statsForOpCosts.getDynamic().getMod(TREE_SMALL_ENERGY_DISCOUNT_STAT).modifyFlat(TREE_MOD, TREE_SMALL_ENERGY_DISCOUNT);
            }
            return null;
        }).when(effect).applyEffectsBeforeShipCreation(any(), any(), anyString());
        when(spec.getEffect()).thenReturn(effect);
    }

    private static void costsLessByTheDiscountInItsOpCostStats(WeaponSpecAPI weapon, float ordnancePoints) {
        when(weapon.getOrdnancePointCost(any(), any())).thenAnswer(call -> {
            MutableShipStatsAPI statsForOpCosts = call.getArgument(1);
            return statsForOpCosts == null ? ordnancePoints
                    : ordnancePoints - statsForOpCosts.getDynamic().getMod(TREE_SMALL_ENERGY_DISCOUNT_STAT).getFlatBonus();
        });
    }

    private static void levelWithTheTreeTagOnly(CampaignFleetAPI fleet, FleetMemberAPI member, int treeOp) {
        NpcFluxSettling settling = NpcFluxBalance.settlingFor(fleet, member);
        assertNotNull(settling);
        NpcTreeRecords.of(fleet.getMemoryWithoutUpdate()).put(member.getId(), TREE_RECORD);
        member.getVariant().addTag(APPLIED_TREE_TAG);
        settling.afterTree(true, treeOp);
    }

    @Test
    void aShipThatCarriedTheSkillTreeHullModBeforeItsTreePricesWeaponsWithTheTreesCostCutsLikeAShipThatDidNot() {
        skillTreeHullModCutsSmallEnergyCostsUnderTheTree();
        costsLessByTheDiscountInItsOpCostStats(weapons.tacticalBeam, TACTICAL_BEAM_OP);
        costsLessByTheDiscountInItsOpCostStats(weapons.cheapBeam, CHEAP_BEAM_OP);
        when(game.settings().createEmptyVariant(anyString(), any())).thenAnswer(call -> TestVariant.variant().hullSpec(call.getArgument(1))
                .hullVariantId(call.getArgument(0)).cachesOpCostStats().build());
        FleetMemberAPI treeAddsTheHullMod = lineDestroyer(1000f);
        CampaignFleetAPI firstFleet = inflated(treeAddsTheHullMod, "fleet-cached-op");
        FleetMemberAPI alreadyCarried = lineDestroyer(1000f);
        CampaignFleetAPI secondFleet = inflated(alreadyCarried, "fleet-cached-op");
        alreadyCarried.getVariant().addMod(SkillTreeHullMod.ID);
        alreadyCarried.getVariant().computeOPCost(null);

        levelWithACostCuttingTree(firstFleet, treeAddsTheHullMod, TREE_OP);
        levelWithTheTreeTagOnly(secondFleet, alreadyCarried, TREE_OP);

        ShipVariantAPI carried = alreadyCarried.getVariant();
        assertEquals(fitOf(treeAddsTheHullMod.getVariant()), fitOf(carried));
        assertEquals(TACTICAL_BEAM_OP - TREE_SMALL_ENERGY_DISCOUNT, weapons.tacticalBeam.getOrdnancePointCost(null, carried.getStatsForOpCosts()), 0.0001f);
    }

    private static void statsFollowTheTreeAndPhantoms(FleetMemberAPI member) {
        doAnswer(call -> {
            ShipVariantAPI variant = member.getVariant();
            MutableStat dissipation = member.getStats().getFluxDissipation();
            if (variant.hasTag(APPLIED_TREE_TAG)) {
                dissipation.modifyMult(TREE_MOD, 1.5f);
            } else {
                dissipation.unmodify(TREE_MOD);
            }
            boolean phantom = InstalledHullMods.isInstalledBySkillTree(variant, HullMods.FLUX_DISTRIBUTOR);
            if (variant.hasHullMod(HullMods.FLUX_DISTRIBUTOR) && (!phantom || variant.hasHullMod(SkillTreeHullMod.ID))) {
                dissipation.modifyFlat(PHANTOM_MOD, DISTRIBUTOR_DISSIPATION);
            } else {
                dissipation.unmodify(PHANTOM_MOD);
            }
            return null;
        }).when(member).updateStats();
    }

    private static void installPhantoms(ShipVariantAPI variant) {
        variant.addMod(SkillTreeHullMod.ID);
        for (String hullModId : List.of(HullMods.FLUX_DISTRIBUTOR, HullMods.SAFETYOVERRIDES)) {
            variant.addPermaMod(hullModId);
            variant.addTag(InstalledHullMods.tag(hullModId));
        }
    }

    @Test
    void phantomHullModsAlreadyOnTheShipWhenItsBaselineIsMeasuredLeaveTheBaselineAndImprintAsOnAReinflatedShip() {
        FleetMemberAPI phantomsFirst = lineDestroyer(10f);
        statsFollowTheTreeAndPhantoms(phantomsFirst);
        CampaignFleetAPI firstFleet = inflated(phantomsFirst, "fleet-phantoms");
        installPhantoms(phantomsFirst.getVariant());
        FleetMemberAPI phantomsWithTheTree = lineDestroyer(10f);
        statsFollowTheTreeAndPhantoms(phantomsWithTheTree);
        CampaignFleetAPI secondFleet = inflated(phantomsWithTheTree, "fleet-phantoms");

        NpcFluxBaseline measuredWithPhantoms = NpcFluxBaseline.of(firstFleet.getMemoryWithoutUpdate(), phantomsFirst);
        NpcFluxBaseline measuredBare = NpcFluxBaseline.of(secondFleet.getMemoryWithoutUpdate(), phantomsWithTheTree);
        levelWithTheTreeTagOnly(firstFleet, phantomsFirst, 0);
        NpcFluxSettling settling = NpcFluxBalance.settlingFor(secondFleet, phantomsWithTheTree);
        NpcTreeRecords.of(secondFleet.getMemoryWithoutUpdate()).put(phantomsWithTheTree.getId(), TREE_RECORD);
        installPhantoms(phantomsWithTheTree.getVariant());
        phantomsWithTheTree.getVariant().addTag(APPLIED_TREE_TAG);
        settling.afterTree(true, 0);

        assertEquals(measuredBare.band(), measuredWithPhantoms.band());
        assertEquals(measuredBare.dissipation().getModifiedValue(), measuredWithPhantoms.dissipation().getModifiedValue(), 0.0001f);
        assertEquals(NpcFluxImprint.stored(secondFleet.getMemoryWithoutUpdate(), MEMBER_ID),
                NpcFluxImprint.stored(firstFleet.getMemoryWithoutUpdate(), MEMBER_ID));
        assertEquals(fitOf(phantomsWithTheTree.getVariant()), fitOf(phantomsFirst.getVariant()));
        assertTrue(phantomsFirst.getVariant().hasHullMod(HullMods.SAFETYOVERRIDES));
    }
}
