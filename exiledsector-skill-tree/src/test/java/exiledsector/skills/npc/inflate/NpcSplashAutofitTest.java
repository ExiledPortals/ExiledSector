package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FactionDoctrineAPI;
import com.fs.starfarer.api.campaign.FleetInflater;
import com.fs.starfarer.api.campaign.listeners.ListenerManagerAPI;
import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.HullModEffect;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.fleets.DefaultFleetInflater;
import com.fs.starfarer.api.impl.campaign.fleets.DefaultFleetInflaterParams;
import com.fs.starfarer.api.impl.campaign.ids.Factions;
import com.fs.starfarer.api.impl.campaign.ids.FleetTypes;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import com.fs.starfarer.api.loading.HullModSpecAPI;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.ProjectFiles;
import exiledsector.TestCsv;
import exiledsector.skills.npc.level.NpcBuildQuality;
import exiledsector.skills.npc.role.NpcRoles;
import exiledsector.skills.npc.splash.NpcAutofitWeapons;
import exiledsector.skills.npc.splash.NpcKindredWeapons;
import exiledsector.skills.npc.splash.NpcOutlierWeapons;
import exiledsector.skills.npc.splash.NpcSplashPool;
import exiledsector.skills.npc.splash.NpcSplashRates;
import exiledsector.skills.npc.splash.NpcSplashStops;
import exiledsector.skills.npc.splash.NpcSplashes;
import exiledsector.skills.npc.weapon.NpcAxisTags;
import exiledsector.skills.npc.weapon.NpcJobs;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestVariant;
import exiledsector.testkit.TestWeaponSpec;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

class NpcSplashAutofitTest {

    private static final String RUN_PROPERTY = "exiledsector.npcReports";
    private static final int SEEDS = 30;
    private static final int MULTI_SHIP_SEEDS = 6;
    private static final int KINDRED_SEEDS = 80;
    private static final int RATE_SEEDS = 300;
    private static final float RATE_TOLERANCE = 0.07f;
    private static final int HULL_MOD_COST = 5;
    private static final List<String> KNOWN_HULL_MODS = List.of(HullMods.HEAVYARMOR, HullMods.REINFORCEDHULL, HullMods.FLUX_COIL,
            HullMods.FLUX_DISTRIBUTOR);
    private static final String ALWAYS_SPLASH = "alwaysSplash";
    private static final String NEVER_SPLASH = "neverSplash";
    private static final String NO_SPLASH_ROW = "noSplashRow";
    private static final String LOW_TECH = "Low Tech";
    private static final float OUTLIER_ORDNANCE_POINTS = 1f;
    private static final float OUTLIER_DPS = 300f;

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private final WeaponSpecAPI heavyAutocannon = kineticGun("heavyac", 14, 1);
    private final WeaponSpecAPI arbalest = kineticGun("arbalest", 12, 0);
    private final WeaponSpecAPI shortTemplate = kineticGun("shorttemplate", 14, 1, "SR");
    private final WeaponSpecAPI splashSlug = kineticGun("splashslug", 14, 1);
    private final WeaponSpecAPI shortSlug = kineticGun("shortslug", 14, 1, "SR");
    private final WeaponSpecAPI beamTaggedSlug = kineticGun("beamtaggedslug", 14, 1, "beam14");
    private final WeaponSpecAPI pointDefenseLaser = pointDefenseBeam("pdlaser", 8);
    private final WeaponSpecAPI pointDefenseSplash = pointDefenseBeam("pdsplash", 7);
    private final WeaponSpecAPI attackBeam = TestWeaponSpec.weapon("attackbeam").size(WeaponSize.SMALL).type(WeaponType.ENERGY)
            .damageType(DamageType.ENERGY).beam().range(450f).dps(110f).fluxPerDamage(0.6f).tier(1).manufacturer(LOW_TECH).tags("beam8").build();
    private final WeaponSpecAPI knownMissile = missile("knownmissile", 11, AIHints.DO_NOT_AIM);
    private final WeaponSpecAPI guidedMissile = missile("guidedmissile", 10, AIHints.DO_NOT_AIM);
    private final WeaponSpecAPI rocket = missile("unguidedrocket", 10);
    private final WeaponSpecAPI closeSlug = kineticGun("closeslug", 13, 1, "no_drop");
    private final WeaponSpecAPI outlierSlug = kineticGunBuilder("outlierslug", 14, 1).dps(OUTLIER_DPS).ordnancePoints(OUTLIER_ORDNANCE_POINTS)
            .build();
    private final List<WeaponSpecAPI> stopped = List.of(kineticGun("restrictedslug", 14, 1, "restricted"),
            kineticGun("omegaslug", 14, 1, "omega"), kineticGunBuilder("systemslug", 14, 1).hints(AIHints.SYSTEM).build());

    @BeforeEach
    void setUp() throws Exception {
        TestCsv.serve(game.settings(), "role", NpcRoles.DATA_PATH, ProjectFiles.csvRows(NpcRoles.DATA_PATH));
        TestCsv.serve(game.settings(), NpcJobs.JOB_COLUMN, NpcJobs.DATA_PATH, ProjectFiles.csvRows(NpcJobs.DATA_PATH));
        TestCsv.serve(game.settings(), NpcAxisTags.AXIS_COLUMN, NpcAxisTags.DATA_PATH, ProjectFiles.csvRows(NpcAxisTags.DATA_PATH));
        TestCsv.serve(game.settings(), NpcSplashRates.SOURCE_COLUMN, NpcSplashRates.DATA_PATH, new JSONArray()
                .put(rate(NpcSplashRates.DEFAULT_SOURCE, "0.05", ""))
                .put(rate(NpcSplashRates.FACTION_PREFIX + Factions.PIRATES, "0.35", "1"))
                .put(rate(NpcSplashRates.FLEET_TYPE_PREFIX + ALWAYS_SPLASH, "1", ""))
                .put(rate(NpcSplashRates.FLEET_TYPE_PREFIX + NEVER_SPLASH, "0", "")));
        TestCsv.serve(game.settings(), NpcSplashStops.WEAPON_COLUMN, NpcSplashStops.DATA_PATH, new JSONArray());
        TestCsv.serve(game.settings(), NpcOutlierWeapons.WEAPON_COLUMN, NpcOutlierWeapons.DATA_PATH, new JSONArray());
        NpcRoles.load();
        NpcJobs.load();
        NpcAxisTags.load();
        NpcSplashes.load();
        game.weapons(heavyAutocannon, arbalest, shortTemplate, splashSlug, shortSlug, beamTaggedSlug, pointDefenseLaser, pointDefenseSplash,
                attackBeam, knownMissile, guidedMissile, rocket, outlierSlug, closeSlug);
        game.weapons(stopped.toArray(WeaponSpecAPI[]::new));
        when(game.settings().getFloat("qualityPerDMod")).thenReturn(0.25f);
        when(game.settings().createEmptyVariant(anyString(), any()))
                .thenAnswer(call -> TestVariant.variant().hullSpec(call.getArgument(1)).hullVariantId(call.getArgument(0)).build());
        KNOWN_HULL_MODS.forEach(this::hullMod);
        ListenerManagerAPI listenerManager = mock(ListenerManagerAPI.class);
        when(game.sector().getListenerManager()).thenReturn(listenerManager);
    }

    private static JSONObject rate(String source, String shipChance, String maxTier) throws Exception {
        return new JSONObject().put(NpcSplashRates.SOURCE_COLUMN, source).put("ship_chance", shipChance).put("max_tier", maxTier);
    }

    private void hullMod(String hullModId) {
        HullModSpecAPI spec = game.hullMod(hullModId);
        when(spec.getCostFor(any())).thenReturn(HULL_MOD_COST);
        HullModEffect effect = mock(HullModEffect.class);
        when(spec.getEffect()).thenReturn(effect);
    }

    private static TestWeaponSpec kineticGunBuilder(String weaponId, int level, int tier) {
        return TestWeaponSpec.weapon(weaponId).size(WeaponSize.MEDIUM).range(800f).damagePerShot(40f).dps(120f).burst(80f, 0.1f)
                .fluxPerDamage(0.9f).tier(tier).manufacturer(LOW_TECH).tags("kinetic" + level);
    }

    private static WeaponSpecAPI kineticGun(String weaponId, int level, int tier, String... extraTags) {
        return kineticGunBuilder(weaponId, level, tier).tags(extraTags).build();
    }

    private static WeaponSpecAPI pointDefenseBeam(String weaponId, int level) {
        return TestWeaponSpec.weapon(weaponId).size(WeaponSize.SMALL).type(WeaponType.ENERGY).damageType(DamageType.FRAGMENTATION).beam()
                .range(400f).dps(100f).fluxPerDamage(0.5f).tier(1).manufacturer(LOW_TECH).hints(AIHints.PD)
                .tags("pd" + level, "beam" + level, "SR").build();
    }

    private static WeaponSpecAPI missile(String weaponId, int level, AIHints... hints) {
        return TestWeaponSpec.weapon(weaponId).size(WeaponSize.MEDIUM).type(WeaponType.MISSILE).damageType(DamageType.HIGH_EXPLOSIVE).range(1500f)
                .missile(500f).dps(200f).ammo(10, 0f).tier(1).manufacturer(LOW_TECH).hints(hints).tags("missile" + level).build();
    }

    private static List<WeaponSlotAPI> frontSlots(WeaponType slotType, WeaponSize slotSize) {
        List<WeaponSlotAPI> slots = new ArrayList<>();
        for (int index = 1; index <= 4; index++) {
            slots.add(NpcAutofitWeapons.slot("WS" + index, slotType, slotSize, 10f * index));
        }
        return slots;
    }

    private static List<WeaponSlotAPI> sideSlots(WeaponType slotType, WeaponSize slotSize, float angle) {
        return List.of(NpcAutofitWeapons.slot("WS1", slotType, slotSize, 10f, 20f, angle, NpcAutofitWeapons.FRONT_ARC),
                NpcAutofitWeapons.slot("WS2", slotType, slotSize, 10f, -20f, -angle, NpcAutofitWeapons.FRONT_ARC));
    }

    private static FleetMemberAPI ship(String memberId, WeaponSpecAPI templateWeapon, List<WeaponSlotAPI> slots) {
        TestHullSpec hull = TestHullSpec.hullSpec().hullSize(HullSize.DESTROYER).ordnancePoints(100);
        slots.forEach(hull::weaponSlots);
        ShipHullSpecAPI hullSpec = hull.build();
        TestVariant template = TestVariant.variant().hullSpec(hullSpec);
        slots.forEach(slot -> template.weapon(slot.getId(), templateWeapon));
        return TestMember.member(memberId).shipName("ISS " + memberId).hullSize(HullSize.DESTROYER).hullSpec(hullSpec).variant(template.build())
                .flagship().build();
    }

    private CampaignFleetAPI fleet(String fleetId, String factionId, String fleetType, FleetMemberAPI member, WeaponSpecAPI... knownWeapons) {
        return fleet(fleetId, factionId, fleetType, List.of(member), knownWeapons);
    }

    private CampaignFleetAPI fleet(String fleetId, String factionId, String fleetType, List<FleetMemberAPI> members, WeaponSpecAPI... knownWeapons) {
        CampaignFleetAPI fleet = TestFleet.fleet().faction(factionId).members(members.toArray(FleetMemberAPI[]::new)).build();
        when(fleet.getId()).thenReturn(fleetId);
        fleet.getMemoryWithoutUpdate().set(MemFlags.MEMORY_KEY_FLEET_TYPE, fleetType);
        Set<String> knownHullModIds = new LinkedHashSet<>(KNOWN_HULL_MODS);
        when(fleet.getFaction().getKnownHullMods()).thenReturn(knownHullModIds);
        Set<String> knownWeaponIds = new LinkedHashSet<>();
        for (WeaponSpecAPI known : knownWeapons) {
            knownWeaponIds.add(known.getWeaponId());
        }
        when(fleet.getFaction().getKnownWeapons()).thenReturn(knownWeaponIds);
        when(fleet.getFaction().isWeaponKnownAt(anyString(), any())).thenAnswer(call -> knownWeaponIds.contains(call.<String>getArgument(0)));
        FactionDoctrineAPI doctrine = mock(FactionDoctrineAPI.class);
        when(fleet.getFaction().getDoctrine()).thenReturn(doctrine);
        return fleet;
    }

    private static DefaultFleetInflaterParams params(long seed) {
        DefaultFleetInflaterParams params = new DefaultFleetInflaterParams();
        params.seed = seed;
        params.quality = 2f;
        params.persistent = true;
        return params;
    }

    private record Loadout(WeaponSpecAPI templateWeapon, Function<Long, List<WeaponSlotAPI>> slots, WeaponSpecAPI... knownWeapons) {
    }

    private Loadout gunships() {
        return new Loadout(heavyAutocannon, seed -> frontSlots(WeaponType.BALLISTIC, WeaponSize.MEDIUM), heavyAutocannon, arbalest);
    }

    private Map<String, String> fittedWeapons(Function<DefaultFleetInflaterParams, FleetInflater> inflaterFor, long seed, String factionId,
                                              String fleetType, Loadout loadout) {
        List<WeaponSlotAPI> slots = loadout.slots().apply(seed);
        FleetMemberAPI member = ship("m" + seed, loadout.templateWeapon(), slots);
        CampaignFleetAPI fleet = fleet("fleet-" + seed, factionId, fleetType, member, loadout.knownWeapons());
        inflaterFor.apply(params(seed)).inflate(fleet);
        Map<String, String> weaponIdsBySlot = new LinkedHashMap<>();
        slots.forEach(slot -> weaponIdsBySlot.put(slot.getId(), member.getVariant().getWeaponId(slot.getId())));
        return weaponIdsBySlot;
    }

    private int shipsCarrying(String weaponId, Function<DefaultFleetInflaterParams, FleetInflater> inflaterFor, String factionId, String fleetType) {
        int carrying = 0;
        for (long seed = 1; seed <= SEEDS; seed++) {
            carrying += fittedWeapons(inflaterFor, seed, factionId, fleetType, gunships()).containsValue(weaponId) ? 1 : 0;
        }
        return carrying;
    }

    private Set<String> allFitted(String fleetType, Loadout loadout) {
        Set<String> fitted = new LinkedHashSet<>();
        for (long seed = 1; seed <= SEEDS; seed++) {
            fitted.addAll(fittedWeapons(NpcFleetInflater::new, seed, Factions.HEGEMONY, fleetType, loadout).values());
        }
        return fitted;
    }

    @Test
    void aFleetThatAlwaysSplashesFieldsTheSplashOnEveryShipAndVanillaNever() {
        int ours = shipsCarrying(splashSlug.getWeaponId(), NpcFleetInflater::new, Factions.HEGEMONY, ALWAYS_SPLASH);
        int vanilla = shipsCarrying(splashSlug.getWeaponId(), DefaultFleetInflater::new, Factions.HEGEMONY, ALWAYS_SPLASH);

        assertEquals(0, vanilla);
        assertEquals(SEEDS, ours);
        assertEquals(0, shipsCarrying(splashSlug.getWeaponId(), NpcFleetInflater::new, Factions.HEGEMONY, NEVER_SPLASH));
    }

    @Test
    void hardStopsMistaggedAndShortRangeWeaponsAreNeverFittedNextToALongerTemplate() {
        Set<String> fitted = allFitted(ALWAYS_SPLASH, gunships());

        assertTrue(fitted.contains(splashSlug.getWeaponId()), fitted.toString());
        stopped.forEach(weapon -> assertFalse(fitted.contains(weapon.getWeaponId()), weapon.getWeaponId() + " in " + fitted));
        assertFalse(fitted.contains(beamTaggedSlug.getWeaponId()), fitted.toString());
        assertFalse(fitted.contains(shortSlug.getWeaponId()), fitted.toString());
    }

    @Test
    void anOutlierIsNeverSplashedButAFactionThatKnowsItFieldsIt() {
        Set<String> splashed = allFitted(ALWAYS_SPLASH, gunships());
        Set<String> fieldedNatively = allFitted(NEVER_SPLASH, new Loadout(outlierSlug, seed -> frontSlots(WeaponType.BALLISTIC, WeaponSize.MEDIUM),
                outlierSlug, heavyAutocannon, arbalest));

        assertFalse(splashed.contains(outlierSlug.getWeaponId()), splashed.toString());
        assertTrue(fieldedNatively.contains(outlierSlug.getWeaponId()), fieldedNatively.toString());
    }

    @Test
    void aShortRangeTemplateTakesAShortRangeSplash() {
        Set<String> fitted = allFitted(ALWAYS_SPLASH, new Loadout(shortTemplate, seed -> frontSlots(WeaponType.BALLISTIC, WeaponSize.MEDIUM),
                shortTemplate, heavyAutocannon, arbalest));

        assertTrue(fitted.contains(shortSlug.getWeaponId()), fitted.toString());
    }

    @Test
    void aPointDefenseLaserSlotTakesAPointDefenseSplashNotABeam() {
        Set<String> fitted = allFitted(ALWAYS_SPLASH, new Loadout(pointDefenseLaser, seed -> frontSlots(WeaponType.ENERGY, WeaponSize.SMALL),
                pointDefenseLaser, heavyAutocannon));

        assertTrue(fitted.contains(pointDefenseSplash.getWeaponId()), fitted.toString());
        assertFalse(fitted.contains(attackBeam.getWeaponId()), fitted.toString());
    }

    @Test
    void anUnguidedMissileIsNeverSplashedIntoASideSlot() {
        Set<String> side = allFitted(ALWAYS_SPLASH, new Loadout(knownMissile, seed -> sideSlots(WeaponType.MISSILE, WeaponSize.MEDIUM, 90f),
                knownMissile, heavyAutocannon));
        Set<String> front = allFitted(ALWAYS_SPLASH, new Loadout(knownMissile, seed -> frontSlots(WeaponType.MISSILE, WeaponSize.MEDIUM),
                knownMissile, heavyAutocannon));

        assertTrue(side.contains(guidedMissile.getWeaponId()), side.toString());
        assertFalse(side.contains(rocket.getWeaponId()), side.toString());
        assertTrue(front.contains(rocket.getWeaponId()), front.toString());
    }

    @Test
    void aMirroredPairTakesTheSplashTogether() {
        Loadout pair = new Loadout(heavyAutocannon, seed -> sideSlots(WeaponType.BALLISTIC, WeaponSize.MEDIUM, 0f), heavyAutocannon, arbalest);
        int together = 0;
        int alone = 0;
        for (long seed = 1; seed <= SEEDS; seed++) {
            Map<String, String> fitted = fittedWeapons(NpcFleetInflater::new, seed, Factions.HEGEMONY, ALWAYS_SPLASH, pair);
            boolean first = splashSlug.getWeaponId().equals(fitted.get("WS1"));
            boolean second = splashSlug.getWeaponId().equals(fitted.get("WS2"));
            together += first && second ? 1 : 0;
            alone += first != second ? 1 : 0;
        }

        assertTrue(together > SEEDS * 0.85f, "together " + together + " alone " + alone);
        assertTrue(alone <= SEEDS * (NpcSymmetry.ASYMMETRIC_SHIP_CHANCE * 3f), "together " + together + " alone " + alone);
    }

    @Test
    void theRealSplashRatePerFleetTypeMatchesTheTable() throws Exception {
        assumeTrue(Boolean.getBoolean(RUN_PROPERTY), "runs only with -D" + RUN_PROPERTY + "=true");
        try (MockedStatic<NpcKindredWeapons> noKindred = Mockito.mockStatic(NpcKindredWeapons.class, withSettings().defaultAnswer(CALLS_REAL_METHODS))) {
            noKindred.when(() -> NpcKindredWeapons.closest(any())).thenReturn(List.of());
            measureTheRealSplashRate();
        }
    }

    private void measureTheRealSplashRate() throws Exception {
        TestCsv.serve(game.settings(), NpcSplashRates.SOURCE_COLUMN, NpcSplashRates.DATA_PATH, ProjectFiles.csvRows(NpcSplashRates.DATA_PATH));
        NpcSplashRates.load();
        StringBuilder report = new StringBuilder("Splash rate through the real inflater, gunships with a slot for a splash:\n");
        for (String[] fleet : List.of(new String[]{Factions.HEGEMONY, FleetTypes.PATROL_MEDIUM}, new String[]{Factions.INDEPENDENT,
                FleetTypes.PATROL_MEDIUM}, new String[]{Factions.INDEPENDENT, FleetTypes.MERC_PRIVATEER}, new String[]{Factions.PIRATES,
                FleetTypes.PATROL_MEDIUM}, new String[]{Factions.INDEPENDENT, FleetTypes.SCAVENGER_MEDIUM}, new String[]{Factions.REMNANTS,
                FleetTypes.PATROL_MEDIUM})) {
            float table = NpcSplashRates.of(new NpcSplashRates.FleetToSplash(fleet[0], fleet[1], null, false, NpcBuildQuality.FACTION, 1f, null))
                    .shipChance();
            int carrying = 0;
            for (long seed = 1; seed <= RATE_SEEDS; seed++) {
                Map<String, String> fitted = fittedWeapons(NpcFleetInflater::new, seed, fleet[0], fleet[1], gunships());
                carrying += fitted.values().stream().anyMatch(weaponId -> !Set.of(heavyAutocannon.getWeaponId(), arbalest.getWeaponId())
                        .contains(weaponId)) ? 1 : 0;
            }
            float measured = carrying / (float) RATE_SEEDS;
            report.append(String.format(Locale.ROOT, "  %s %s: table %.1f%%, measured %.1f%%%n", fleet[0], fleet[1], 100f * table, 100f * measured));
            assertEquals(table, measured, RATE_TOLERANCE, fleet[0] + " " + fleet[1]);
        }
        System.out.println(report);
    }

    @Test
    void shipsOfOneHullTakeTurnsAmongCloseWeaponsWhereVanillaRepeatsOne() {
        int vanillaIdenticalNeighbours = 0;
        for (long seed = 1; seed <= MULTI_SHIP_SEEDS; seed++) {
            vanillaIdenticalNeighbours += neighboursVanillaRepeats(seed);
        }
        assertTrue(vanillaIdenticalNeighbours > 0, "vanilla never repeats a loadout, so the comparison proves nothing");
    }

    @ParameterizedTest
    @ValueSource(longs = {69, 95, 111, 124, 151, 178})
    void shipsOfOneHullRepeatALoadoutOnlyWhereTheirTierRollLeftNoCloseWeapon(long seed) {
        assertTrue(neighboursVanillaRepeats(seed) > 0, "seed " + seed + " no longer rolls a low-tier pair, so it proves nothing");
    }

    private int neighboursVanillaRepeats(long seed) {
        List<Map<String, String>> ours = weaponsOf(inflatedSameHullFleet(new NpcFleetInflater(params(seed)), seed, NEVER_SPLASH));
        List<Map<String, String>> vanilla = weaponsOf(inflatedSameHullFleet(new DefaultFleetInflater(params(seed)), seed, NEVER_SPLASH));
        int vanillaIdenticalNeighbours = 0;
        for (int index = 1; index < ours.size(); index++) {
            if (ours.get(index - 1).equals(ours.get(index))) {
                Map<String, String> onlyLowTier = allOf(arbalest, ours.get(index).keySet());
                assertEquals(onlyLowTier, ours.get(index), "seed " + seed + " ship " + index);
                assertEquals(List.of(onlyLowTier, onlyLowTier), vanilla.subList(index - 1, index + 1), "seed " + seed + " ship " + index);
            }
            vanillaIdenticalNeighbours += vanilla.get(index - 1).equals(vanilla.get(index)) ? 1 : 0;
        }
        return vanillaIdenticalNeighbours;
    }

    private static Map<String, String> allOf(WeaponSpecAPI weapon, Set<String> slotIds) {
        Map<String, String> weaponIdsBySlot = new LinkedHashMap<>();
        slotIds.forEach(slotId -> weaponIdsBySlot.put(slotId, weapon.getWeaponId()));
        return weaponIdsBySlot;
    }

    @Test
    void kindredWeaponsReachFleetsThatMaySplashAndNoOthers() throws Exception {
        TestCsv.serve(game.settings(), NpcSplashRates.SOURCE_COLUMN, NpcSplashRates.DATA_PATH, new JSONArray()
                .put(rate(NpcSplashRates.FLEET_TYPE_PREFIX + NEVER_SPLASH, "0", "")));
        NpcSplashRates.load();
        Loadout gunships = new Loadout(heavyAutocannon, seed -> frontSlots(WeaponType.BALLISTIC, WeaponSize.MEDIUM), heavyAutocannon, arbalest,
                closeSlug);
        Set<String> kindredIds = new LinkedHashSet<>();
        NpcSplashPool.forFaction(fleet("probe", Factions.HEGEMONY, NO_SPLASH_ROW, ship("probe", heavyAutocannon, List.of()), heavyAutocannon,
                arbalest, closeSlug).getFaction(), null).kindred().forEach(kindred -> kindredIds.add(kindred.weaponId()));
        Set<String> knownIds = Set.of(heavyAutocannon.getWeaponId(), arbalest.getWeaponId(), closeSlug.getWeaponId());
        Set<String> mayAdopt = new LinkedHashSet<>();
        Set<String> forbidden = new LinkedHashSet<>();
        for (long seed = 1; seed <= KINDRED_SEEDS; seed++) {
            mayAdopt.addAll(fittedWeapons(NpcFleetInflater::new, seed, Factions.HEGEMONY, NO_SPLASH_ROW, gunships).values());
            forbidden.addAll(fittedWeapons(NpcFleetInflater::new, seed, Factions.HEGEMONY, NEVER_SPLASH, gunships).values());
        }
        mayAdopt.removeAll(knownIds);
        forbidden.removeAll(knownIds);

        assertFalse(kindredIds.isEmpty());
        assertFalse(mayAdopt.isEmpty(), "no kindred weapon was ever fitted");
        assertTrue(kindredIds.containsAll(mayAdopt), mayAdopt + " outside kindred " + kindredIds);
        assertTrue(forbidden.isEmpty(), forbidden.toString());
    }

    @Test
    void kindredWeaponsAndTurnsAmongCloseWeaponsAreTheSameOnRespawnAndWhenFittedMemberByMember() {
        int variedNeighbours = 0;
        for (long seed = 1; seed <= MULTI_SHIP_SEEDS; seed++) {
            List<Map<String, String>> whole = weaponsOf(inflatedSameHullFleet(new NpcFleetInflater(params(seed)), seed, FleetTypes.PATROL_MEDIUM));
            List<Map<String, String>> respawned = weaponsOf(inflatedSameHullFleet(new NpcFleetInflater(params(seed)), seed, FleetTypes.PATROL_MEDIUM));
            List<FleetMemberAPI> batchedMembers = sameHullMembers(seed);
            CampaignFleetAPI batchedFleet = fleet("fleet-" + seed, Factions.HEGEMONY, FleetTypes.PATROL_MEDIUM, batchedMembers, heavyAutocannon,
                    arbalest, closeSlug);
            NpcFleetInflater inflater = new NpcFleetInflater(params(seed));
            TestFleet.inflatesThrough(batchedFleet, inflater);
            int fitCalls = 0;
            while (!inflater.fitNextMember(batchedFleet)) {
                fitCalls++;
            }

            assertTrue(fitCalls > 0, "seed " + seed + " was never fitted member by member");
            assertEquals(whole, respawned, "seed " + seed);
            assertEquals(whole, weaponsOf(batchedMembers), "seed " + seed);
            for (int index = 1; index < whole.size(); index++) {
                variedNeighbours += whole.get(index - 1).equals(whole.get(index)) ? 0 : 1;
            }
        }
        assertTrue(variedNeighbours > 0, "no ship varied, so the comparison proves nothing");
    }

    private List<FleetMemberAPI> sameHullMembers(long seed) {
        List<FleetMemberAPI> members = new ArrayList<>();
        for (int memberIndex = 0; memberIndex < 4; memberIndex++) {
            members.add(ship("s" + seed + "_" + memberIndex, heavyAutocannon, frontSlots(WeaponType.BALLISTIC, WeaponSize.MEDIUM)));
        }
        return members;
    }

    private List<FleetMemberAPI> inflatedSameHullFleet(FleetInflater inflater, long seed, String fleetType) {
        List<FleetMemberAPI> members = sameHullMembers(seed);
        CampaignFleetAPI fleet = fleet("fleet-" + seed, Factions.HEGEMONY, fleetType, members, heavyAutocannon, arbalest, closeSlug);
        TestFleet.inflatesThrough(fleet, inflater);
        fleet.inflateIfNeeded();
        return members;
    }

    @Test
    void aRespawnedFleetWithTheSameSeedSplashesTheSameWeapons() {
        for (long seed = 1; seed <= MULTI_SHIP_SEEDS; seed++) {
            Map<String, String> first = fittedWeapons(NpcFleetInflater::new, seed, Factions.HEGEMONY, ALWAYS_SPLASH, gunships());
            Map<String, String> respawned = fittedWeapons(NpcFleetInflater::new, seed, Factions.HEGEMONY, ALWAYS_SPLASH, gunships());
            assertEquals(first, respawned, "seed " + seed);
        }
    }

    @Test
    void aFleetFittedMemberByMemberSplashesTheSameWeaponsAsTheFleetFittedWhole() {
        int splashedShips = 0;
        for (long seed = 1; seed <= MULTI_SHIP_SEEDS; seed++) {
            List<FleetMemberAPI> wholeMembers = mixedRoomMembers(seed);
            CampaignFleetAPI wholeFleet = fleet("fleet-" + seed, Factions.PIRATES, FleetTypes.PATROL_MEDIUM, wholeMembers, heavyAutocannon, arbalest);
            TestFleet.inflatesThrough(wholeFleet, new NpcFleetInflater(params(seed)));
            wholeFleet.inflateIfNeeded();

            List<FleetMemberAPI> batchedMembers = mixedRoomMembers(seed);
            CampaignFleetAPI batchedFleet = fleet("fleet-" + seed, Factions.PIRATES, FleetTypes.PATROL_MEDIUM, batchedMembers, heavyAutocannon,
                    arbalest);
            NpcFleetInflater inflater = new NpcFleetInflater(params(seed));
            TestFleet.inflatesThrough(batchedFleet, inflater);
            int fitCalls = 0;
            while (!inflater.fitNextMember(batchedFleet)) {
                fitCalls++;
            }

            assertTrue(fitCalls > 0, "seed " + seed + " was never fitted member by member");
            List<Map<String, String>> whole = weaponsOf(wholeMembers);
            assertEquals(whole, weaponsOf(batchedMembers), "seed " + seed);
            splashedShips += (int) whole.stream().filter(weapons -> weapons.containsValue(splashSlug.getWeaponId())).count();
        }
        assertTrue(splashedShips > 0, "no ship splashed, so the comparison proves nothing");
    }

    private List<FleetMemberAPI> mixedRoomMembers(long seed) {
        List<FleetMemberAPI> members = new ArrayList<>();
        for (int memberIndex = 0; memberIndex < 6; memberIndex++) {
            WeaponSpecAPI templateWeapon = memberIndex % 2 == 0 ? arbalest : heavyAutocannon;
            members.add(ship("m" + seed + "_" + memberIndex, templateWeapon, frontSlots(WeaponType.BALLISTIC, WeaponSize.MEDIUM)));
        }
        return members;
    }

    private static List<Map<String, String>> weaponsOf(List<FleetMemberAPI> members) {
        List<Map<String, String>> weapons = new ArrayList<>();
        for (FleetMemberAPI member : members) {
            Map<String, String> weaponIdsBySlot = new LinkedHashMap<>();
            member.getVariant().getFittedWeaponSlots().stream().sorted()
                    .forEach(slotId -> weaponIdsBySlot.put(slotId, member.getVariant().getWeaponId(slotId)));
            weapons.add(weaponIdsBySlot);
        }
        return weapons;
    }
}
