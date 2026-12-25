package exiledsector.effectsource;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FactionDoctrineAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.listeners.ListenerManagerAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.characters.MutableCharacterStatsAPI;
import com.fs.starfarer.api.combat.HullModEffect;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.fleets.DefaultFleetInflaterParams;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;
import com.fs.starfarer.api.loading.HullModSpecAPI;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.ProjectFiles;
import exiledsector.TestCsv;
import exiledsector.skills.TestTrees;
import exiledsector.skills.npc.audit.NpcAuditFacts;
import exiledsector.skills.npc.audit.NpcFleetAudit;
import exiledsector.skills.npc.audit.NpcFleetAudits;
import exiledsector.skills.npc.flux.NpcFluxBalance;
import exiledsector.skills.npc.inflate.NpcFleetInflater;
import exiledsector.skills.npc.inflate.NpcShipJobs;
import exiledsector.skills.npc.level.NpcTreeConfig;
import exiledsector.skills.npc.officer.NpcOfficerFits;
import exiledsector.skills.npc.record.NpcTreeRecords;
import exiledsector.skills.npc.role.NpcRoles;
import exiledsector.skills.npc.weapon.NpcAxisTags;
import exiledsector.skills.npc.weapon.NpcJobs;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestStats;
import exiledsector.testkit.TestVariant;
import exiledsector.testkit.TestWeaponSlot;
import exiledsector.testkit.TestWeaponSpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class NpcFleetLevellerAuditTest {

    private static final int HULL_MOD_COST = 5;
    private static final int MAX_CALLS = 60;
    private static final int TREE_NODES = 40;
    private static final int SAMPLE_FLEETS = 30;
    private static final float HULL_DISSIPATION = 2000f;
    private static final List<String> MEDIUM_SLOTS = List.of("slot_1", "slot_2", "slot_3");
    private static final List<String> SMALL_SLOTS = List.of("pd_left", "pd_right");

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private final WeaponSpecAPI arbalest = autofitWeapon(TestWeaponSpec.weapon("arbalest").size(WeaponSize.MEDIUM).range(700f)
            .damagePerShot(200f).dps(133f).fluxPerDamage(0.875f), "kinetic");
    private final WeaponSpecAPI mortar = autofitWeapon(TestWeaponSpec.weapon("mortar").size(WeaponSize.MEDIUM).range(700f)
            .damageType(DamageType.HIGH_EXPLOSIVE).damagePerShot(150f).dps(120f).fluxPerDamage(0.9f), "he");
    private final WeaponSpecAPI shortCannon = autofitWeapon(TestWeaponSpec.weapon("shortcannon").size(WeaponSize.MEDIUM).range(400f)
            .damagePerShot(60f).dps(140f).fluxPerDamage(0.9f), "kinetic");
    private final WeaponSpecAPI midCannon = autofitWeapon(TestWeaponSpec.weapon("midcannon").size(WeaponSize.MEDIUM).range(550f)
            .damagePerShot(60f).dps(140f).fluxPerDamage(0.9f), "midkinetic");
    private final WeaponSpecAPI shortMortar = autofitWeapon(TestWeaponSpec.weapon("shortmortar").size(WeaponSize.MEDIUM).range(400f)
            .damageType(DamageType.HIGH_EXPLOSIVE).damagePerShot(150f).dps(120f).fluxPerDamage(0.9f), "shorthe");
    private final WeaponSpecAPI pointDefenseGun = autofitWeapon(TestWeaponSpec.weapon("pdgun").size(WeaponSize.SMALL).range(400f)
            .damageType(DamageType.FRAGMENTATION).hints(AIHints.PD).damagePerShot(20f).dps(80f).fluxPerDamage(0.5f), "pd");
    private ShipVariantAPI lineStock;
    private ShipVariantAPI brawlerStock;

    @BeforeEach
    void setUp() throws Exception {
        TestTrees.root("root_1", "Root");
        String parentId = "root_1";
        for (int nodeIndex = 1; nodeIndex <= TREE_NODES; nodeIndex++) {
            String nodeId = "node_" + nodeIndex;
            TestTrees.small(nodeId, parentId);
            parentId = nodeId;
        }
        MutableCharacterStatsAPI playerStats = mock(MutableCharacterStatsAPI.class);
        when(playerStats.getLevel()).thenReturn(15);
        when(game.sector().getPlayerStats()).thenReturn(playerStats);
        when(game.sector().getSeedString()).thenReturn("SEED-1");
        game.luna().set(NpcTreeConfig.OTHER_SHIP_CHANCE_FIELD_ID, 100);
        TestCsv.serve(game.settings(), "role", NpcRoles.DATA_PATH, ProjectFiles.csvRows(NpcRoles.DATA_PATH));
        TestCsv.serve(game.settings(), NpcJobs.JOB_COLUMN, NpcJobs.DATA_PATH, ProjectFiles.csvRows(NpcJobs.DATA_PATH));
        TestCsv.serve(game.settings(), NpcAxisTags.AXIS_COLUMN, NpcAxisTags.DATA_PATH, ProjectFiles.csvRows(NpcAxisTags.DATA_PATH));
        NpcRoles.load();
        NpcJobs.load();
        NpcAxisTags.load();
        game.weapons(arbalest, mortar, shortCannon, midCannon, shortMortar, pointDefenseGun);
        when(game.settings().getFloat("qualityPerDMod")).thenReturn(0.25f);
        when(game.settings().getFloat("dissipationPerVent")).thenReturn(10f);
        when(game.settings().createEmptyVariant(anyString(), any()))
                .thenAnswer(call -> TestVariant.variant().hullSpec(call.getArgument(1)).hullVariantId(call.getArgument(0)).build());
        List.of(HullMods.HEAVYARMOR, HullMods.FLUX_COIL, HullMods.FLUX_DISTRIBUTOR).forEach(this::hullMod);
        ListenerManagerAPI listenerManager = mock(ListenerManagerAPI.class);
        when(game.sector().getListenerManager()).thenReturn(listenerManager);
        ShipHullSpecAPI hullSpec = destroyerHull();
        lineStock = stock(hullSpec, "audit_destroyer_Line", arbalest, arbalest, mortar);
        brawlerStock = stock(hullSpec, "audit_destroyer_Brawler", shortCannon, shortCannon, shortCannon);
        game.variants(lineStock, brawlerStock);
    }

    private void hullMod(String hullModId) {
        HullModSpecAPI spec = game.hullMod(hullModId);
        when(spec.getCostFor(any())).thenReturn(HULL_MOD_COST);
        HullModEffect effect = mock(HullModEffect.class);
        when(spec.getEffect()).thenReturn(effect);
    }

    private static WeaponSpecAPI autofitWeapon(TestWeaponSpec builder, String category) {
        WeaponSpecAPI spec = builder.tags(category + "10").build();
        when(spec.getAutofitCategory()).thenReturn(category);
        when(spec.getAutofitCategoriesInPriorityOrder()).thenReturn(List.of(category));
        return spec;
    }

    private static ShipHullSpecAPI destroyerHull() {
        TestHullSpec hull = TestHullSpec.hullSpec().hullId("audit_destroyer").hullSize(HullSize.DESTROYER).ordnancePoints(100);
        float lengthwise = 10f;
        for (String slotId : MEDIUM_SLOTS) {
            hull.weaponSlots(ballisticSlot(TestWeaponSlot.slot(slotId).size(WeaponSize.MEDIUM).at(lengthwise, 0f)));
            lengthwise += 10f;
        }
        hull.weaponSlots(ballisticSlot(TestWeaponSlot.slot(SMALL_SLOTS.get(0)).size(WeaponSize.SMALL).at(0f, 10f)),
                ballisticSlot(TestWeaponSlot.slot(SMALL_SLOTS.get(1)).size(WeaponSize.SMALL).at(0f, -10f)));
        return hull.build();
    }

    private static WeaponSlotAPI ballisticSlot(TestWeaponSlot builder) {
        WeaponSlotAPI slot = builder.type(WeaponType.BALLISTIC).build();
        when(slot.weaponFits(any())).thenAnswer(call -> call.<WeaponSpecAPI>getArgument(0).getType() == WeaponType.BALLISTIC
                && call.<WeaponSpecAPI>getArgument(0).getSize() == slot.getSlotSize());
        return slot;
    }

    private ShipVariantAPI stock(ShipHullSpecAPI hullSpec, String variantId, WeaponSpecAPI... mediumWeapons) {
        TestVariant template = TestVariant.variant().hullSpec(hullSpec).hullVariantId(variantId);
        for (int slotIndex = 0; slotIndex < MEDIUM_SLOTS.size(); slotIndex++) {
            template.weapon(MEDIUM_SLOTS.get(slotIndex), mediumWeapons[slotIndex]);
        }
        SMALL_SLOTS.forEach(slotId -> template.weapon(slotId, pointDefenseGun));
        ShipVariantAPI stock = template.build();
        when(stock.isStockVariant()).thenReturn(true);
        return stock;
    }

    private CampaignFleetAPI inflatedFleet(String fleetId) {
        Map<String, ShipVariantAPI> stockByMember = new LinkedHashMap<>();
        stockByMember.put(fleetId + "_flag", lineStock);
        stockByMember.put(fleetId + "_line", lineStock);
        stockByMember.put(fleetId + "_brawler", brawlerStock);
        stockByMember.put(fleetId + "_escort", brawlerStock);
        List<FleetMemberAPI> members = new ArrayList<>();
        stockByMember.forEach((memberId, stock) -> {
            TestMember member = TestMember.member(memberId).shipName("ISS " + memberId).hullSize(HullSize.DESTROYER).hullSpec(stock.getHullSpec())
                    .stats(TestStats.create()).variant(stock);
            FleetMemberAPI built = members.isEmpty() ? member.flagship().build() : member.build();
            built.getStats().getFluxDissipation().setBaseValue(HULL_DISSIPATION);
            members.add(built);
        });
        CampaignFleetAPI fleet = TestFleet.of(members.toArray(FleetMemberAPI[]::new));
        when(fleet.getId()).thenReturn(fleetId);
        LocationAPI location = mock(LocationAPI.class);
        when(fleet.getContainingLocation()).thenReturn(location);
        when(fleet.getLocation()).thenReturn(new Vector2f(100f, 0f));
        fleet.getMemoryWithoutUpdate().set(NpcShipJobs.MEMORY_KEY, new HashMap<>(Map.of(fleetId + "_flag", NpcShipJobs.ANCHOR,
                fleetId + "_line", NpcShipJobs.LINE, fleetId + "_brawler", NpcShipJobs.LINE, fleetId + "_escort", NpcShipJobs.ESCORT)));
        when(fleet.getFaction().getKnownHullMods()).thenReturn(new LinkedHashSet<>(List.of(HullMods.HEAVYARMOR)));
        Set<String> knownWeapons = new LinkedHashSet<>(List.of("arbalest", "mortar", "shortcannon", "midcannon", "shortmortar", "pdgun"));
        when(fleet.getFaction().getKnownWeapons()).thenReturn(knownWeapons);
        when(fleet.getFaction().isWeaponKnownAt(anyString(), any())).thenReturn(true);
        FactionDoctrineAPI doctrine = mock(FactionDoctrineAPI.class);
        when(fleet.getFaction().getDoctrine()).thenReturn(doctrine);
        DefaultFleetInflaterParams params = new DefaultFleetInflaterParams();
        params.seed = 1L;
        params.quality = 2f;
        params.persistent = true;
        NpcFleetInflater inflater = new NpcFleetInflater(params);
        when(fleet.getInflater()).thenReturn(inflater);
        inflater.inflate(fleet);
        when(fleet.isInflated()).thenReturn(true);
        return fleet;
    }

    @Test
    void noAuditStartsWhileAnyTreeIsStillGrowing() {
        CampaignFleetAPI fleet = inflatedFleet("fleet-growing");
        MemoryAPI fleetMemory = fleet.getMemoryWithoutUpdate();

        assertFalse(new NpcFleetLeveller.FleetLevelling(fleet).levelMembers(() -> false));

        assertNull(fleetMemory.get(NpcFleetAudits.MEMORY_KEY));
        assertTrue(NpcFleetAudit.isDue(fleet));
    }

    private static int levelToTheEnd(NpcFleetLeveller.FleetLevelling levelling, CampaignFleetAPI fleet) {
        MemoryAPI fleetMemory = fleet.getMemoryWithoutUpdate();
        int previousAttempts = attemptsOf(fleetMemory, 0);
        for (int call = 1; call <= MAX_CALLS; call++) {
            boolean done = levelling.levelMembers(() -> true);
            int attempts = attemptsOf(fleetMemory, previousAttempts);
            assertTrue(attempts - previousAttempts <= 1, "more than one refit in one call");
            previousAttempts = attempts;
            if (done) {
                return call;
            }
        }
        throw new AssertionError("the audit never finished");
    }

    private static int attemptsOf(MemoryAPI fleetMemory, int lastKnown) {
        return fleetMemory.get(NpcFleetAudits.PROGRESS_MEMORY_KEY) instanceof Map<?, ?> progress && progress.get("attempts") instanceof String attempts
                ? Integer.parseInt(attempts) : lastKnown;
    }

    private CampaignFleetAPI firstFleetWithAKeptRepair(String prefix) {
        for (int fleetIndex = 0; fleetIndex < SAMPLE_FLEETS; fleetIndex++) {
            CampaignFleetAPI fleet = inflatedFleet(prefix + fleetIndex);
            int calls = levelToTheEnd(new NpcFleetLeveller.FleetLevelling(fleet), fleet);
            if (!NpcAuditFacts.repairsOf(fleet.getMemoryWithoutUpdate()).isEmpty()) {
                assertTrue(calls >= 2, "a trial refit and its check take separate calls");
                return fleet;
            }
        }
        throw new AssertionError("no sample fleet kept a repair");
    }

    @Test
    void theAuditWaitsForBudgetBeforeItsFirstRefit() {
        CampaignFleetAPI fleet = inflatedFleet("fleet-budget");
        MemoryAPI fleetMemory = fleet.getMemoryWithoutUpdate();
        NpcFleetLeveller.FleetLevelling levelling = new NpcFleetLeveller.FleetLevelling(fleet);
        BooleanSupplier treesOnly = () -> NpcTreeRecords.peek(fleetMemory).size() < fleet.getFleetData().getMembersListCopy().size();

        assertFalse(levelling.levelMembers(treesOnly));

        assertEquals(fleet.getFleetData().getMembersListCopy().size(), NpcTreeRecords.peek(fleetMemory).size());
        assertNull(fleetMemory.get(NpcFleetAudits.MEMORY_KEY));
        assertTrue(NpcFleetAudit.isDue(fleet));
    }

    @Test
    void aRebuiltShipRegrowsItsTreeGetsItsOfficerFitAndSettlesItsFluxOneRefitPerCall() {
        CampaignFleetAPI fleet = firstFleetWithAKeptRepair("fleet-regrow-");
        MemoryAPI fleetMemory = fleet.getMemoryWithoutUpdate();

        assertTrue(NpcFleetAudits.isAudited(fleetMemory));
        for (FleetMemberAPI member : fleet.getFleetData().getMembersListCopy()) {
            assertTrue(NpcTreeRecords.peek(fleetMemory).containsKey(member.getId()), member.getId());
            assertNotNull(NpcOfficerFits.stored(fleetMemory, member), member.getId());
            assertTrue(NpcFluxBalance.hasSettled(fleet, member), member.getId());
        }
    }

    @Test
    void aLoadInTheMiddleOfAnAuditStillSettlesTheRebuiltShipsFlux() {
        for (int fleetIndex = 0; fleetIndex < SAMPLE_FLEETS; fleetIndex++) {
            CampaignFleetAPI fleet = inflatedFleet("fleet-load-" + fleetIndex);
            MemoryAPI fleetMemory = fleet.getMemoryWithoutUpdate();
            NpcFleetLeveller.FleetLevelling levelling = new NpcFleetLeveller.FleetLevelling(fleet);
            while (fleetMemory.get(NpcFleetAudits.PROGRESS_MEMORY_KEY) == null && !NpcFleetAudits.isAudited(fleetMemory)) {
                levelling.levelMembers(() -> true);
            }
            if (NpcFleetAudits.isAudited(fleetMemory)) {
                continue;
            }

            NpcFluxBalance.forgetPendingFits();
            levelToTheEnd(new NpcFleetLeveller.FleetLevelling(fleet), fleet);

            for (FleetMemberAPI member : fleet.getFleetData().getMembersListCopy()) {
                assertTrue(NpcFluxBalance.hasSettled(fleet, member), member.getId());
            }
            return;
        }
        throw new AssertionError("no sample fleet started an audit trial");
    }

    @Test
    void levellingAsTheSweepWouldKeepsTheSameRepairsAndTreesAsTheSweep() {
        CampaignFleetAPI swept = firstFleetWithAKeptRepair("fleet-at-once-");
        CampaignFleetAPI levelledAtOnce = inflatedFleet(swept.getId());

        NpcFleetLeveller.levelAsTheSweepWould(levelledAtOnce);

        MemoryAPI levelledMemory = levelledAtOnce.getMemoryWithoutUpdate();
        assertTrue(NpcFleetAudits.isAudited(levelledMemory));
        assertEquals(NpcAuditFacts.repairsOf(swept.getMemoryWithoutUpdate()), NpcAuditFacts.repairsOf(levelledMemory));
        assertEquals(NpcTreeRecords.peek(swept.getMemoryWithoutUpdate()), NpcTreeRecords.peek(levelledMemory));
    }

    @Test
    void aBattleFinishesTheAuditWithoutStartingNewRepairs() {
        CampaignFleetAPI fleet = inflatedFleet("fleet-battle");
        MemoryAPI fleetMemory = fleet.getMemoryWithoutUpdate();

        new NpcFleetLeveller.FleetLevelling(fleet).levelFittedMembers(() -> true, true);

        assertTrue(NpcFleetAudits.isAudited(fleetMemory));
        assertEquals(List.of(), NpcAuditFacts.repairsOf(fleetMemory));
    }
}
