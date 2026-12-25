package exiledsector.skills.npc.audit;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FactionDoctrineAPI;
import com.fs.starfarer.api.campaign.listeners.ListenerManagerAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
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
import exiledsector.effectsource.SkillTreeHullMod;
import exiledsector.skills.npc.grant.NpcGrants;
import exiledsector.skills.npc.elite.NpcEliteShips;
import exiledsector.skills.npc.identity.NpcBuildIdentity;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.npc.inflate.NpcFleetInflater;
import exiledsector.skills.npc.inflate.NpcOrdnance;
import exiledsector.skills.npc.inflate.NpcShipJobs;
import exiledsector.skills.npc.inflate.NpcSlotSwap;
import exiledsector.skills.npc.inflate.NpcTemplateHullMods;
import exiledsector.skills.npc.level.NpcBuildQuality;
import exiledsector.skills.npc.record.NpcTreeRecords;
import exiledsector.skills.npc.role.NpcRoles;
import exiledsector.skills.npc.ship.NpcHullFrame;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.npc.weapon.NpcAxisTags;
import exiledsector.skills.npc.weapon.NpcJobs;
import exiledsector.skills.npc.weapon.NpcWeaponProfiles;
import exiledsector.skills.skilleffect.weapon.WeaponSkillEffect;
import exiledsector.skills.tags.ShipProfile;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestVariant;
import exiledsector.testkit.TestWeaponSlot;
import exiledsector.testkit.TestWeaponSpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.mockito.MockedConstruction;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class NpcFleetAuditRefitTest {

    private static final String SHIP_VARIETY_CLASS = "exiledsector.skills.npc.inflate.NpcShipVariety";
    private static final int HULL_MOD_COST = 5;
    private static final int MAX_STEPS = 20;
    private static final List<String> KNOWN_HULL_MODS = List.of(HullMods.HEAVYARMOR, HullMods.FLUX_COIL, HullMods.FLUX_DISTRIBUTOR);
    private static final List<String> MEDIUM_SLOTS = List.of("slot_1", "slot_2", "slot_3");
    private static final List<String> SMALL_SLOTS = List.of("pd_left", "pd_right");
    private static final String LINE_STOCK_ID = "audit_destroyer_Line";
    private static final String BRAWLER_STOCK_ID = "audit_destroyer_Brawler";
    private static final String TREE_RECORD = "grown";
    private static final float SHORT_CANNON_OP = 4f;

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
        TestCsv.serve(game.settings(), "role", NpcRoles.DATA_PATH, ProjectFiles.csvRows(NpcRoles.DATA_PATH));
        TestCsv.serve(game.settings(), NpcJobs.JOB_COLUMN, NpcJobs.DATA_PATH, ProjectFiles.csvRows(NpcJobs.DATA_PATH));
        TestCsv.serve(game.settings(), NpcAxisTags.AXIS_COLUMN, NpcAxisTags.DATA_PATH, ProjectFiles.csvRows(NpcAxisTags.DATA_PATH));
        NpcRoles.load();
        NpcJobs.load();
        NpcAxisTags.load();
        game.weapons(arbalest, mortar, shortCannon, midCannon, shortMortar, pointDefenseGun);
        when(game.settings().getFloat("qualityPerDMod")).thenReturn(0.25f);
        when(game.settings().createEmptyVariant(anyString(), any()))
                .thenAnswer(call -> TestVariant.variant().hullSpec(call.getArgument(1)).hullVariantId(call.getArgument(0)).build());
        KNOWN_HULL_MODS.forEach(this::hullMod);
        ListenerManagerAPI listenerManager = mock(ListenerManagerAPI.class);
        when(game.sector().getListenerManager()).thenReturn(listenerManager);
        ShipHullSpecAPI hullSpec = destroyerHull();
        lineStock = stock(hullSpec, LINE_STOCK_ID, arbalest, arbalest, mortar);
        brawlerStock = stock(hullSpec, BRAWLER_STOCK_ID, shortCannon, shortCannon, shortCannon);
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

    private record Ship(String suffix, ShipVariantAPI stock, String jobId) {
    }

    private List<Ship> anchorFleetShape() {
        return List.of(new Ship("flag", lineStock, NpcShipJobs.ANCHOR), new Ship("line", lineStock, NpcShipJobs.LINE),
                new Ship("brawler", brawlerStock, NpcShipJobs.LINE), new Ship("escort", brawlerStock, NpcShipJobs.ESCORT));
    }

    private CampaignFleetAPI inflatedFleet(String fleetId, long seed, List<Ship> shape, List<WeaponSpecAPI> known) {
        List<FleetMemberAPI> members = new ArrayList<>();
        Map<String, String> jobsByMemberId = new HashMap<>();
        for (Ship ship : shape) {
            String memberId = fleetId + "_" + ship.suffix();
            TestMember member = TestMember.member(memberId).shipName("ISS " + memberId).hullSize(HullSize.DESTROYER)
                    .hullSpec(ship.stock().getHullSpec()).variant(ship.stock());
            members.add(members.isEmpty() ? member.flagship().build() : member.build());
            jobsByMemberId.put(memberId, ship.jobId());
        }
        CampaignFleetAPI fleet = TestFleet.of(members.toArray(FleetMemberAPI[]::new));
        when(fleet.getId()).thenReturn(fleetId);
        fleet.getMemoryWithoutUpdate().set(NpcShipJobs.MEMORY_KEY, jobsByMemberId);
        Set<String> knownHullMods = new LinkedHashSet<>(KNOWN_HULL_MODS);
        when(fleet.getFaction().getKnownHullMods()).thenReturn(knownHullMods);
        Set<String> knownWeapons = new LinkedHashSet<>(known.stream().map(WeaponSpecAPI::getWeaponId).toList());
        when(fleet.getFaction().getKnownWeapons()).thenReturn(knownWeapons);
        when(fleet.getFaction().isWeaponKnownAt(anyString(), any())).thenReturn(true);
        FactionDoctrineAPI doctrine = mock(FactionDoctrineAPI.class);
        when(fleet.getFaction().getDoctrine()).thenReturn(doctrine);
        NpcFleetInflater inflater = new NpcFleetInflater(params(seed));
        when(fleet.getInflater()).thenReturn(inflater);
        inflater.inflate(fleet);
        when(fleet.isInflated()).thenReturn(true);
        fleet.getFleetData().getMembersListCopy().forEach(member -> NpcTreeRecords.of(fleet.getMemoryWithoutUpdate()).put(member.getId(), TREE_RECORD));
        return fleet;
    }

    private CampaignFleetAPI inflatedFleet(String fleetId, long seed) {
        return inflatedFleet(fleetId, seed, anchorFleetShape(), List.of(arbalest, mortar, shortCannon, midCannon, shortMortar, pointDefenseGun));
    }

    private static DefaultFleetInflaterParams params(long seed) {
        DefaultFleetInflaterParams params = new DefaultFleetInflaterParams();
        params.seed = seed;
        params.quality = 2f;
        params.persistent = true;
        return params;
    }

    private static NpcFleetAudit.Step audit(CampaignFleetAPI fleet, NpcBuildQuality quality) {
        for (int step = 0; step < MAX_STEPS; step++) {
            NpcFleetAudit.Step result = NpcFleetAudit.step(fleet, quality, true);
            if (result.finished()) {
                return result;
            }
        }
        throw new AssertionError("the audit never finished");
    }

    private static Map<String, Map<String, String>> weaponsByMember(CampaignFleetAPI fleet) {
        Map<String, Map<String, String>> weaponsByMember = new LinkedHashMap<>();
        for (FleetMemberAPI member : fleet.getFleetData().getMembersListCopy()) {
            weaponsByMember.put(member.getId(), weaponsOf(member.getVariant()));
        }
        return weaponsByMember;
    }

    private static Map<String, String> weaponsOf(ShipVariantAPI variant) {
        Map<String, String> weaponsBySlot = new TreeMap<>();
        for (String slotId : variant.getFittedWeaponSlots()) {
            weaponsBySlot.put(slotId, variant.getWeaponId(slotId));
        }
        return weaponsBySlot;
    }

    private static Map<String, Float> shortfalls(CampaignFleetAPI fleet) {
        return NpcAuditFacts.shortfalls(NpcFleetAudit.snapshot(fleet, (NpcFleetInflater) fleet.getInflater()));
    }

    private static FleetMemberAPI memberWithId(CampaignFleetAPI fleet, String memberId) {
        return fleet.getFleetData().getMembersListCopy().stream().filter(member -> member.getId().equals(memberId)).findFirst().orElseThrow();
    }

    @Test
    void anAnchorAndEscortFleetGetsWeaponSwapsThatImproveTheCheckTheyRepairWithoutBreakingAnother() {
        CampaignFleetAPI fleet = inflatedFleet("fleet-shape", 1L);
        Map<String, Map<String, String>> weaponsBefore = weaponsByMember(fleet);
        Map<String, Float> shortfallsBefore = shortfalls(fleet);
        assertTrue(shortfallsBefore.get(NpcRangeBandCheck.ID) > 0f, shortfallsBefore.toString());

        NpcFleetAudit.Step result = audit(fleet, NpcBuildQuality.FACTION);

        List<NpcAuditRepair> repairs = NpcAuditFacts.repairsOf(fleet.getMemoryWithoutUpdate());
        Map<String, Float> shortfallsAfter = shortfalls(fleet);
        assertEquals(result.kept(), repairs.size());
        assertTrue(repairs.stream().anyMatch(repair -> repair.kind() == NpcAuditRepair.Kind.WEAPONS), repairs.toString());
        for (NpcAuditRepair repair : repairs.stream().filter(repair -> repair.kind() == NpcAuditRepair.Kind.WEAPONS).toList()) {
            Map<String, String> fitted = weaponsOf(memberWithId(fleet, repair.memberId()).getVariant());
            repair.weaponIdsBySlot().forEach((slotId, weaponId) -> assertEquals(weaponId, fitted.get(slotId), repair.toString()));
            assertNotEquals(weaponsBefore.get(repair.memberId()), fitted, repair.toString());
            assertTrue(shortfallsAfter.get(repair.value()) < shortfallsBefore.get(repair.value()), shortfallsBefore + " -> " + shortfallsAfter);
        }
        shortfallsBefore.forEach((checkId, before) -> {
            if (before <= NpcFleetAuditor.EPSILON) {
                assertTrue(shortfallsAfter.get(checkId) <= NpcFleetAuditor.EPSILON, checkId + ": " + shortfallsAfter);
            }
        });
        assertFalse(repairs.stream().anyMatch(repair -> memberWithId(fleet, repair.memberId()).isFlagship()));
        assertFalse(NpcFleetAudit.isDue(fleet));
    }

    @Test
    void aRepairRefitsOnlyTheRepairedShipAndResetsItsStoredBuild() {
        CampaignFleetAPI fleet = inflatedFleet("fleet-shape", 1L);
        MemoryAPI fleetMemory = fleet.getMemoryWithoutUpdate();
        Map<FleetMemberAPI, ShipVariantAPI> variantsBefore = new IdentityHashMap<>();
        fleet.getFleetData().getMembersListCopy().forEach(member -> variantsBefore.put(member, member.getVariant()));

        NpcFleetAudit.Step first = NpcFleetAudit.step(fleet, NpcBuildQuality.FACTION, true);

        assertFalse(first.finished());
        NpcAuditProgress progress = NpcFleetAudits.progressOf(fleetMemory);
        String trialMemberId = progress.trial().memberId();
        for (FleetMemberAPI member : fleet.getFleetData().getMembersListCopy()) {
            if (member.getId().equals(trialMemberId)) {
                assertFalse(NpcTreeRecords.peek(fleetMemory).containsKey(member.getId()));
            } else {
                assertSame(variantsBefore.get(member), member.getVariant(), member.getId());
                assertEquals(TREE_RECORD, NpcTreeRecords.peek(fleetMemory).get(member.getId()), member.getId());
            }
        }
        assertTrue(NpcFleetAudit.isDue(fleet));
    }

    @Test
    void reinflatingAnAuditedFleetReappliesItsSlotSwapsWithoutAuditingAgain() {
        CampaignFleetAPI fleet = inflatedFleet("fleet-reinflate", 1L);
        audit(fleet, NpcBuildQuality.FACTION);
        Map<String, Map<String, String>> repairedWeapons = weaponsByMember(fleet);
        Map<String, String> storedAudit = new HashMap<>(storedAudit(fleet));

        fleet.getFleetData().getMembersListCopy().forEach(member -> member.setVariant(
                member.getVariant().getOriginalVariant().equals(LINE_STOCK_ID) ? lineStock : brawlerStock, false, false));
        new NpcFleetInflater(params(1L)).inflate(fleet);

        assertEquals(repairedWeapons, weaponsByMember(fleet));
        assertEquals(storedAudit, storedAudit(fleet));
        assertFalse(NpcFleetAudit.isDue(fleet));
    }

    @Test
    void theSameFleetSeedChoosesTheSameRepairs() {
        CampaignFleetAPI first = inflatedFleet("fleet-same", 3L);
        audit(first, NpcBuildQuality.FACTION);
        CampaignFleetAPI second = inflatedFleet("fleet-same", 3L);
        audit(second, NpcBuildQuality.FACTION);

        assertEquals(storedAudit(first), storedAudit(second));
        assertEquals(weaponsByMember(first), weaponsByMember(second));
    }

    @Test
    void aRepairThatDoesNotHelpIsUndoneAndRestoresTheShip() {
        List<Ship> lineOnly = List.of(new Ship("flag", lineStock, NpcShipJobs.ANCHOR), new Ship("a", lineStock, NpcShipJobs.LINE),
                new Ship("b", lineStock, NpcShipJobs.LINE));
        CampaignFleetAPI fleet = inflatedFleet("fleet-undo", 1L, lineOnly, List.of(arbalest, mortar));
        Map<String, Map<String, String>> weaponsBefore = weaponsByMember(fleet);
        assertTrue(shortfalls(fleet).get(NpcPointDefenseCheck.ID) > 0f);

        NpcFleetAudit.Step result = audit(fleet, NpcBuildQuality.FACTION);

        assertTrue(result.attempts() > result.kept(), result.toString());
        MemoryAPI fleetMemory = fleet.getMemoryWithoutUpdate();
        assertTrue(NpcAuditFacts.repairsOf(fleetMemory).stream().noneMatch(repair -> repair.kind() == NpcAuditRepair.Kind.JOB));
        for (FleetMemberAPI member : fleet.getFleetData().getMembersListCopy().subList(1, 3)) {
            if (NpcFleetAudits.repairOf(fleetMemory, member) == null) {
                assertEquals(NpcShipJobs.LINE, NpcShipJobs.stored(fleetMemory, member));
                assertEquals(weaponsBefore.get(member.getId()), weaponsOf(member.getVariant()), member.getId());
            }
        }
    }

    @Test
    void lowQualityFleetsAreAuditedOnceWithoutRepairs() {
        CampaignFleetAPI fleet = inflatedFleet("fleet-low", 1L);
        Map<String, Map<String, String>> weaponsBefore = weaponsByMember(fleet);

        NpcFleetAudit.Step result = audit(fleet, NpcBuildQuality.LOW);

        assertEquals(0, result.attempts());
        assertTrue(NpcFleetAudits.isAudited(fleet.getMemoryWithoutUpdate()));
        assertEquals(Map.of(), storedAudit(fleet));
        assertEquals(weaponsBefore, weaponsByMember(fleet));
    }

    @Test
    void aBattleFinishesAnOpenAuditWithoutStartingNewRepairs() {
        CampaignFleetAPI fleet = inflatedFleet("fleet-battle", 1L);
        Map<String, Map<String, String>> weaponsBefore = weaponsByMember(fleet);

        NpcFleetAudit.Step result = NpcFleetAudit.step(fleet, NpcBuildQuality.FACTION, false);

        assertTrue(result.finished());
        assertEquals(0, result.attempts());
        assertEquals(weaponsBefore, weaponsByMember(fleet));
        assertFalse(NpcFleetAudit.isDue(fleet));
    }

    @Test
    void refittingAShipThatHoldsOnlyEliteGrantsGivesItTheSkillTreeHullModBack() {
        CampaignFleetAPI fleet = inflatedFleet("fleet-elite", 1L);
        FleetMemberAPI eliteEscort = memberWithId(fleet, "fleet-elite_escort");
        NpcTreeRecords.of(fleet.getMemoryWithoutUpdate()).put(eliteEscort.getId(), NpcTreeRecords.NOT_LEVELLED);
        NpcGrants.writer(NpcEliteShips.ORIGIN).memberEffects(eliteEscort.getId(),
                Map.of(WeaponSkillEffect.CRITICAL_STRIKE_CHANCE_FLAT, NpcEliteShips.CRITICAL_STRIKE_CHANCE)).writeTo(fleet);
        ShipVariantAPI grantedVariant = eliteEscort.getVariant();
        assertTrue(grantedVariant.hasHullMod(SkillTreeHullMod.ID));

        ((NpcFleetInflater) fleet.getInflater()).refit(fleet, eliteEscort);

        assertNotSame(grantedVariant, eliteEscort.getVariant());
        assertTrue(eliteEscort.getVariant().hasHullMod(SkillTreeHullMod.ID));
        assertFalse(memberWithId(fleet, "fleet-elite_line").getVariant().hasHullMod(SkillTreeHullMod.ID));
    }

    @Test
    void theSwapPlannerNeverSpendsTheOrdnanceTheTreeReserved() throws Exception {
        CampaignFleetAPI fleet;
        try (MockedConstruction<?> noVariety = Mockito.mockConstruction(Class.forName(SHIP_VARIETY_CLASS))) {
            fleet = inflatedFleet("fleet-shape", 1L);
        }
        when(shortCannon.getOrdnancePointCost(any(), any())).thenReturn(SHORT_CANNON_OP);
        when(midCannon.getOrdnancePointCost(any(), any())).thenReturn(SHORT_CANNON_OP + 1f);
        when(shortMortar.getOrdnancePointCost(any(), any())).thenReturn(SHORT_CANNON_OP + 1f);
        FleetMemberAPI line = memberWithId(fleet, "fleet-shape_line");
        NpcAuditedFleet audited = NpcFleetAudit.snapshot(fleet, (NpcFleetInflater) fleet.getInflater());
        NpcAuditCheck rangeBand = NpcFleetAuditor.check(NpcRangeBandCheck.ID);
        List<NpcAuditCheck> keptPassing = NpcFleetAuditor.CHECKS.stream().filter(check -> check != rangeBand && !check.fails(audited)).toList();
        ShipVariantAPI variant = line.getVariant();
        int rawSpare = (int) Math.floor(NpcFleetInflater.ordnanceOf(fleet).spareOrdnance(variant)) + variant.getNumFluxVents()
                + variant.getNumFluxCapacitors();
        int reserveLeavingRoomForIt = rawSpare - Math.round(SHORT_CANNON_OP);
        assertTrue(reserveLeavingRoomForIt >= 0, "the swap must fit the raw spare ordnance: " + rawSpare);

        Map<String, String> withRoom = NpcAuditSwapPlanner.plan(audited, line.getId(), rangeBand, keptPassing,
                shipToPlan(fleet, line, reserveLeavingRoomForIt));
        Map<String, String> oneShort = NpcAuditSwapPlanner.plan(audited, line.getId(), rangeBand, keptPassing,
                shipToPlan(fleet, line, reserveLeavingRoomForIt + 1));

        assertEquals(Map.of(MEDIUM_SLOTS.get(0), shortCannon.getWeaponId()), withRoom);
        assertEquals(Map.of(), oneShort);
    }

    @Test
    void amongSwapsThatRepairEquallyThePlannerTakesTheOneClosestInCostToTheWeaponItReplaces() throws Exception {
        CampaignFleetAPI fleet;
        try (MockedConstruction<?> noVariety = Mockito.mockConstruction(Class.forName(SHIP_VARIETY_CLASS))) {
            fleet = inflatedFleet("fleet-cost", 1L);
        }
        WeaponSpecAPI cheapShortCannon = autofitWeapon(TestWeaponSpec.weapon("cheapshortcannon").size(WeaponSize.MEDIUM).range(400f)
                .damagePerShot(60f).dps(140f).fluxPerDamage(0.9f), "kinetic");
        game.weapons(cheapShortCannon);
        NpcWeaponProfiles.clearCache();
        when(arbalest.getOrdnancePointCost(any(), any())).thenReturn(SHORT_CANNON_OP);
        when(shortCannon.getOrdnancePointCost(any(), any())).thenReturn(SHORT_CANNON_OP);
        when(cheapShortCannon.getOrdnancePointCost(any(), any())).thenReturn(1f);
        FleetMemberAPI line = memberWithId(fleet, "fleet-cost_line");
        NpcAuditedFleet audited = NpcFleetAudit.snapshot(fleet, (NpcFleetInflater) fleet.getInflater());
        NpcAuditCheck rangeBand = NpcFleetAuditor.check(NpcRangeBandCheck.ID);
        List<NpcAuditCheck> keptPassing = NpcFleetAuditor.CHECKS.stream().filter(check -> check != rangeBand && !check.fails(audited)).toList();
        NpcAuditSwapPlanner.ShipToPlan ship = shipToPlan(fleet, line, 0);
        NpcAuditSwapPlanner.ShipToPlan withCheapTwin = new NpcAuditSwapPlanner.ShipToPlan(ship.variant(), ship.template(), ship.asymmetric(),
                ship.focusFamilies(), ship.ordnance(), List.of(cheapShortCannon, shortCannon), 0);

        Map<String, String> planned = NpcAuditSwapPlanner.plan(audited, line.getId(), rangeBand, keptPassing, withCheapTwin);

        assertEquals(Map.of(MEDIUM_SLOTS.get(0), shortCannon.getWeaponId()), planned);
    }

    @Test
    void aFittedWeaponWithoutAProfileNeverCountsAsTheShipsLastFocusWeapon() throws Exception {
        CampaignFleetAPI fleet;
        try (MockedConstruction<?> noVariety = Mockito.mockConstruction(Class.forName(SHIP_VARIETY_CLASS))) {
            fleet = inflatedFleet("fleet-unprofiled", 1L);
        }
        WeaponSpecAPI unprofiledGun = TestWeaponSpec.weapon("unprofiledgun").size(WeaponSize.SMALL).range(400f).damagePerShot(20f).dps(80f)
                .fluxPerDamage(0.5f).build();
        when(game.settings().getWeaponSpec(unprofiledGun.getWeaponId())).thenReturn(unprofiledGun);
        FleetMemberAPI line = memberWithId(fleet, "fleet-unprofiled_line");
        line.getVariant().addWeapon(SMALL_SLOTS.get(0), unprofiledGun.getWeaponId());
        NpcAuditedFleet audited = NpcFleetAudit.snapshot(fleet, (NpcFleetInflater) fleet.getInflater());
        NpcAuditCheck rangeBand = NpcFleetAuditor.check(NpcRangeBandCheck.ID);
        List<NpcAuditCheck> keptPassing = NpcFleetAuditor.CHECKS.stream().filter(check -> check != rangeBand && !check.fails(audited)).toList();
        NpcAuditSwapPlanner.ShipToPlan ship = shipToPlan(fleet, line, 0);
        NpcAuditSwapPlanner.ShipToPlan missileFocused = new NpcAuditSwapPlanner.ShipToPlan(ship.variant(), ship.template(), ship.asymmetric(),
                Set.of(NpcWeaponFamily.MISSILE), ship.ordnance(), ship.knownWeapons(), 0);
        assertNull(NpcWeaponProfiles.of(unprofiledGun.getWeaponId()));

        Map<String, String> planned = NpcAuditSwapPlanner.plan(audited, line.getId(), rangeBand, keptPassing, missileFocused);

        assertEquals(Map.of(MEDIUM_SLOTS.get(0), shortCannon.getWeaponId(), MEDIUM_SLOTS.get(1), shortCannon.getWeaponId()), planned);
    }

    @Test
    void aRepairWhoseRebuiltShipLostAMountOutsideItsSwapsIsUndone() {
        CampaignFleetAPI fleet = inflatedFleet("fleet-shape", 1L);
        MemoryAPI fleetMemory = fleet.getMemoryWithoutUpdate();
        Map<String, Map<String, String>> weaponsBefore = weaponsByMember(fleet);

        NpcFleetAudit.step(fleet, NpcBuildQuality.UNCAPPED, true);

        NpcAuditProgress.Trial trial = NpcFleetAudits.progressOf(fleetMemory).trial();
        Map<String, String> otherMountsBefore = new TreeMap<>(weaponsBefore.get(trial.memberId()));
        otherMountsBefore.keySet().removeAll(trial.swappedSlotIds());
        assertEquals(otherMountsBefore.size(), trial.otherFilledMounts());
        FleetMemberAPI rebuilt = memberWithId(fleet, trial.memberId());
        String strayCleared = rebuilt.getVariant().getFittedWeaponSlots().stream().filter(slotId -> !trial.swappedSlotIds().contains(slotId))
                .findFirst().orElseThrow();
        rebuilt.getVariant().clearSlot(strayCleared);

        NpcFleetAudit.Step judged = NpcFleetAudit.step(fleet, NpcBuildQuality.UNCAPPED, true);

        assertEquals(0, judged.kept());
        assertNull(NpcFleetAudits.repairOf(fleetMemory, rebuilt));
    }

    @Test
    void aSwapIsAffordableOnlyFromTheOrdnanceLeftAfterTheTreesReserve() {
        CampaignFleetAPI fleet = inflatedFleet("fleet-afford", 1L);
        FleetMemberAPI line = memberWithId(fleet, "fleet-afford_line");
        ShipVariantAPI variant = line.getVariant();
        NpcOrdnance ordnance = NpcFleetInflater.ordnanceOf(fleet);
        when(shortCannon.getOrdnancePointCost(any(), any())).thenReturn(10f);
        List<WeaponSlotAPI> slots = List.of(variant.getHullSpec().getWeaponSlotAPI(MEDIUM_SLOTS.get(0)));
        variant.clearSlot(MEDIUM_SLOTS.get(0));
        int available = Math.round(ordnance.spareOrdnance(variant)) + variant.getNumFluxVents() + variant.getNumFluxCapacitors();

        assertTrue(NpcSlotSwap.affordable(ordnance, variant, shortCannon, slots, available - 10));
        assertFalse(NpcSlotSwap.affordable(ordnance, variant, shortCannon, slots, available - 9));
    }

    @Test
    void aStoredSwapTheShipCanNoLongerAffordIsSkippedAndAnAffordableOneTrimsVentsAndCapacitorsFirst() {
        CampaignFleetAPI fleet = inflatedFleet("fleet-unaffordable", 1L);
        ShipVariantAPI variant = memberWithId(fleet, "fleet-unaffordable_line").getVariant();
        NpcOrdnance ordnance = NpcFleetInflater.ordnanceOf(fleet);
        String slotId = MEDIUM_SLOTS.get(0);
        variant.clearSlot(slotId);
        int available = (int) Math.floor(ordnance.spareOrdnance(variant)) + variant.getNumFluxVents() + variant.getNumFluxCapacitors();
        assertTrue(variant.getNumFluxVents() + variant.getNumFluxCapacitors() > 0);

        when(shortCannon.getOrdnancePointCost(any(), any())).thenReturn(available + 1f);
        Set<String> unaffordable = NpcSlotSwap.applyAll(ordnance, variant, Map.of(slotId, shortCannon.getWeaponId()));
        assertEquals(Set.of(), unaffordable);
        assertNull(variant.getWeaponId(slotId));

        when(shortCannon.getOrdnancePointCost(any(), any())).thenReturn((float) available);
        Set<String> affordable = NpcSlotSwap.applyAll(ordnance, variant, Map.of(slotId, shortCannon.getWeaponId()));
        assertEquals(Set.of(slotId), affordable);
        assertEquals(shortCannon.getWeaponId(), variant.getWeaponId(slotId));
        assertTrue(ordnance.spareOrdnance(variant) >= 0f);
    }

    private static NpcAuditSwapPlanner.ShipToPlan shipToPlan(CampaignFleetAPI fleet, FleetMemberAPI member, int reservedTreeOp) {
        NpcFleetInflater inflater = (NpcFleetInflater) fleet.getInflater();
        NpcBuildIdentity focus = NpcBuildIdentity.focusOf(NpcWeaponShare.of(member.getVariant()), NpcHullFrame.of(member, ShipProfile.of(member)));
        return new NpcAuditSwapPlanner.ShipToPlan(member.getVariant(), NpcTemplateHullMods.templateOf(member), NpcFleetInflater.fitsAsymmetric(fleet, member),
                focus.focusFamilies(), NpcFleetInflater.ordnanceOf(fleet), inflater.knownWeapons(fleet), reservedTreeOp);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, String> storedAudit(CampaignFleetAPI fleet) {
        return (Map<String, String>) fleet.getMemoryWithoutUpdate().get(NpcFleetAudits.MEMORY_KEY);
    }
}
