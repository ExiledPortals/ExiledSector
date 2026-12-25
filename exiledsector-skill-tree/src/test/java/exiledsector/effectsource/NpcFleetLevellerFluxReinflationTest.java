package exiledsector.effectsource;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FactionDoctrineAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.listeners.FleetInflationListener;
import com.fs.starfarer.api.campaign.listeners.ListenerManagerAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.characters.MutableCharacterStatsAPI;
import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.HullModEffect;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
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
import exiledsector.skills.npc.flux.NpcFluxBalance;
import exiledsector.skills.npc.inflate.NpcFleetInflater;
import exiledsector.skills.npc.inflate.NpcShipJobs;
import exiledsector.skills.npc.level.NpcTreeConfig;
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
import exiledsector.skills.npc.fleet.NpcFleetInflationListener;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class NpcFleetLevellerFluxReinflationTest {

    private static final int HULL_MOD_COST = 5;
    private static final int TREE_NODES = 40;
    private static final float HULL_DISSIPATION = 40f;
    private static final int HULL_ORDNANCE = 60;
    private static final int OTHER_SHIP_CHANCE_PERCENT = 50;
    private static final List<String> MEDIUM_SLOTS = List.of("slot_1", "slot_2", "slot_3");
    private static final List<String> SMALL_SLOTS = List.of("pd_left", "pd_right");
    private static final String FLEET_ID = "fleet-reinflate";

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private final WeaponSpecAPI arbalest = autofitWeapon(TestWeaponSpec.weapon("arbalest").size(WeaponSize.MEDIUM).range(700f).ordnancePoints(10f)
            .damagePerShot(200f).dps(133f).fluxPerDamage(0.875f), "kinetic");
    private final WeaponSpecAPI mortar = autofitWeapon(TestWeaponSpec.weapon("mortar").size(WeaponSize.MEDIUM).range(700f).ordnancePoints(10f)
            .damageType(DamageType.HIGH_EXPLOSIVE).damagePerShot(150f).dps(120f).fluxPerDamage(0.9f), "he");
    private final WeaponSpecAPI shortCannon = autofitWeapon(TestWeaponSpec.weapon("shortcannon").size(WeaponSize.MEDIUM).range(400f).ordnancePoints(8f)
            .damagePerShot(60f).dps(140f).fluxPerDamage(0.9f), "kinetic");
    private final WeaponSpecAPI pointDefenseGun = autofitWeapon(TestWeaponSpec.weapon("pdgun").size(WeaponSize.SMALL).range(400f).ordnancePoints(4f)
            .damageType(DamageType.FRAGMENTATION).hints(AIHints.PD).damagePerShot(20f).dps(80f).fluxPerDamage(0.5f), "pd");
    private final Map<FleetMemberAPI, ShipVariantAPI> stockByMember = new LinkedHashMap<>();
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
        game.luna().set(NpcTreeConfig.OTHER_SHIP_CHANCE_FIELD_ID, OTHER_SHIP_CHANCE_PERCENT);
        TestCsv.serve(game.settings(), "role", NpcRoles.DATA_PATH, ProjectFiles.csvRows(NpcRoles.DATA_PATH));
        TestCsv.serve(game.settings(), NpcJobs.JOB_COLUMN, NpcJobs.DATA_PATH, ProjectFiles.csvRows(NpcJobs.DATA_PATH));
        TestCsv.serve(game.settings(), NpcAxisTags.AXIS_COLUMN, NpcAxisTags.DATA_PATH, ProjectFiles.csvRows(NpcAxisTags.DATA_PATH));
        NpcRoles.load();
        NpcJobs.load();
        NpcAxisTags.load();
        game.weapons(arbalest, mortar, shortCannon, pointDefenseGun);
        when(game.settings().getFloat("qualityPerDMod")).thenReturn(0.25f);
        when(game.settings().getFloat("dissipationPerVent")).thenReturn(10f);
        when(game.settings().createEmptyVariant(anyString(), any()))
                .thenAnswer(call -> TestVariant.variant().hullSpec(call.getArgument(1)).hullVariantId(call.getArgument(0)).build());
        List.of(HullMods.HEAVYARMOR, HullMods.FLUX_COIL, HullMods.FLUX_DISTRIBUTOR).forEach(this::hullMod);
        ListenerManagerAPI listenerManager = mock(ListenerManagerAPI.class);
        when(game.sector().getListenerManager()).thenReturn(listenerManager);
        ShipHullSpecAPI hullSpec = destroyerHull();
        lineStock = stock(hullSpec, "reinflate_destroyer_Line", arbalest, arbalest, mortar);
        brawlerStock = stock(hullSpec, "reinflate_destroyer_Brawler", shortCannon, shortCannon, shortCannon);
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
        TestHullSpec hull = TestHullSpec.hullSpec().hullId("reinflate_destroyer").hullSize(HullSize.DESTROYER).ordnancePoints(HULL_ORDNANCE);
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

    private static DefaultFleetInflaterParams params() {
        DefaultFleetInflaterParams params = new DefaultFleetInflaterParams();
        params.seed = 1L;
        params.quality = 2f;
        params.persistent = true;
        return params;
    }

    private CampaignFleetAPI levelledFleet() {
        Map<String, ShipVariantAPI> stockByMemberId = new LinkedHashMap<>();
        stockByMemberId.put(FLEET_ID + "_flag", lineStock);
        stockByMemberId.put(FLEET_ID + "_line", lineStock);
        stockByMemberId.put(FLEET_ID + "_brawler", brawlerStock);
        stockByMemberId.put(FLEET_ID + "_escort", brawlerStock);
        List<FleetMemberAPI> members = new ArrayList<>();
        stockByMemberId.forEach((memberId, stock) -> {
            TestMember member = TestMember.member(memberId).shipName("ISS " + memberId).hullSize(HullSize.DESTROYER).hullSpec(stock.getHullSpec())
                    .stats(TestStats.create()).variant(stock);
            FleetMemberAPI built = members.isEmpty() ? member.flagship().build() : member.build();
            built.getStats().getFluxDissipation().setBaseValue(HULL_DISSIPATION);
            members.add(built);
            stockByMember.put(built, stock);
        });
        CampaignFleetAPI fleet = TestFleet.of(members.toArray(FleetMemberAPI[]::new));
        when(fleet.getId()).thenReturn(FLEET_ID);
        LocationAPI location = mock(LocationAPI.class);
        when(fleet.getContainingLocation()).thenReturn(location);
        when(fleet.getLocation()).thenReturn(new Vector2f(100f, 0f));
        fleet.getMemoryWithoutUpdate().set(NpcShipJobs.MEMORY_KEY, new HashMap<>(Map.of(FLEET_ID + "_flag", NpcShipJobs.ANCHOR,
                FLEET_ID + "_line", NpcShipJobs.LINE, FLEET_ID + "_brawler", NpcShipJobs.LINE, FLEET_ID + "_escort", NpcShipJobs.ESCORT)));
        when(fleet.getFaction().getKnownHullMods()).thenReturn(new LinkedHashSet<>(List.of(HullMods.HEAVYARMOR)));
        Set<String> knownWeapons = new LinkedHashSet<>(List.of("arbalest", "mortar", "shortcannon", "pdgun"));
        when(fleet.getFaction().getKnownWeapons()).thenReturn(knownWeapons);
        when(fleet.getFaction().isWeaponKnownAt(anyString(), any())).thenReturn(true);
        FactionDoctrineAPI doctrine = mock(FactionDoctrineAPI.class);
        when(fleet.getFaction().getDoctrine()).thenReturn(doctrine);
        TestFleet.inflatesThrough(fleet, new NpcFleetInflater(params()));
        fleet.inflateIfNeeded();
        new NpcFleetLeveller.FleetLevelling(fleet).levelFittedMembers(() -> true, true);
        MemoryAPI fleetMemory = fleet.getMemoryWithoutUpdate();
        Map<String, String> records = NpcTreeRecords.peek(fleetMemory);
        assertTrue(records.values().stream().anyMatch(NpcTreeRecords::isLevelled), records.toString());
        assertTrue(records.values().stream().anyMatch(treeRecord -> !NpcTreeRecords.isLevelled(treeRecord)), records.toString());
        for (FleetMemberAPI member : members) {
            assertTrue(NpcFluxBalance.hasSettled(fleet, member), member.getId());
        }
        return fleet;
    }

    private void deflate(CampaignFleetAPI fleet, FleetInflationListener... listeners) {
        stockByMember.forEach((member, stock) -> member.setVariant(stock, false, false));
        TestFleet.inflatesThrough(fleet, new NpcFleetInflater(params()), listeners);
    }

    private static Map<String, Map<String, String>> fitsOf(CampaignFleetAPI fleet) {
        Map<String, Map<String, String>> fitsByMember = new TreeMap<>();
        for (FleetMemberAPI member : fleet.getFleetData().getMembersListCopy()) {
            ShipVariantAPI variant = member.getVariant();
            Map<String, String> fit = new TreeMap<>();
            for (String slotId : variant.getFittedWeaponSlots()) {
                fit.put(slotId, variant.getWeaponId(slotId));
            }
            fit.put("vents", String.valueOf(variant.getNumFluxVents()));
            fit.put("capacitors", String.valueOf(variant.getNumFluxCapacitors()));
            fitsByMember.put(member.getId(), fit);
        }
        return fitsByMember;
    }

    @Test
    void aReinflatedFleetWithStoredImprintsIsRebuiltAsFirstBalancedThroughTheInflationListener() {
        CampaignFleetAPI fleet = levelledFleet();
        Map<String, Map<String, String>> firstFits = fitsOf(fleet);

        deflate(fleet, new NpcFleetInflationListener());
        fleet.inflateIfNeeded();

        assertEquals(firstFits, fitsOf(fleet));
    }

    @Test
    void aFleetInflatedByAnotherModBeforeOurLoadForgetsItsFitsStillBalancesWhenItsTreesAreApplied() {
        CampaignFleetAPI fleet = levelledFleet();
        Map<String, Map<String, String>> firstFits = fitsOf(fleet);

        deflate(fleet);
        fleet.inflateIfNeeded();
        Map<String, Map<String, String>> rawAutofits = fitsOf(fleet);
        NpcFluxBalance.forgetPendingFits();
        NpcFleetLeveller.applyGrownTrees(fleet);

        assertNotEquals(firstFits, rawAutofits);
        assertEquals(firstFits, fitsOf(fleet));
    }

    @Test
    void aFleetWhoseVariantsAnotherInflationListenerReplacedIsStillBalanced() {
        CampaignFleetAPI fleet = levelledFleet();
        Map<String, Map<String, String>> firstFits = fitsOf(fleet);
        FleetInflationListener replacesVariants = (inflated, inflater) -> inflated.getFleetData().getMembersListCopy()
                .forEach(member -> member.setVariant(member.getVariant().clone(), false, false));

        deflate(fleet, replacesVariants, new NpcFleetInflationListener());
        fleet.inflateIfNeeded();

        assertEquals(firstFits, fitsOf(fleet));
    }
}
