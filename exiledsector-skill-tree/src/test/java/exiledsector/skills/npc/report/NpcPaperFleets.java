package exiledsector.skills.npc.report;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FactionDoctrineAPI;
import com.fs.starfarer.api.campaign.FactionSpecAPI;
import com.fs.starfarer.api.campaign.listeners.ListenerManagerAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.characters.MutableCharacterStatsAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.fleets.DefaultFleetInflater;
import com.fs.starfarer.api.impl.campaign.fleets.DefaultFleetInflaterParams;
import com.fs.starfarer.api.impl.campaign.ids.Factions;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import com.fs.starfarer.api.loading.HullModSpecAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.GameSpecs;
import exiledsector.ExiledSector;
import exiledsector.ProjectFiles;
import exiledsector.Seeds;
import exiledsector.TestCsv;
import exiledsector.effectsource.NpcFleetLeveller;
import exiledsector.effectsource.PaperFleetLevelling;
import exiledsector.effectsource.SkillTreeHullMod;
import exiledsector.items.anchor.WormholeAnchorLinks;
import exiledsector.testkit.paper.PaperShip;
import exiledsector.testkit.paper.PaperWeapon;
import exiledsector.skills.npc.grant.NpcGrants;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTree;
import exiledsector.skills.npc.audit.NpcAuditFacts;
import exiledsector.skills.npc.audit.NpcAuditRepair;
import exiledsector.skills.npc.audit.NpcFleetAuditReport;
import exiledsector.skills.npc.audit.NpcFleetAudits;
import exiledsector.skills.npc.build.NpcCohesionData;
import exiledsector.skills.npc.build.RealSkillData;
import exiledsector.testkit.paper.PaperStatSheet;
import exiledsector.testkit.paper.VanillaCombatData;
import exiledsector.testkit.paper.VanillaHullModEffects;
import exiledsector.skills.npc.elite.NpcEliteAuraTable;
import exiledsector.skills.npc.elite.TestEliteAuras;
import exiledsector.skills.npc.faction.TestFactionVolumes;
import exiledsector.skills.npc.flux.NpcFluxBalance;
import exiledsector.skills.npc.identity.NpcConvertedHangar;
import exiledsector.skills.npc.inflate.NpcFleetInflater;
import exiledsector.skills.npc.inflate.VanillaShipData;
import exiledsector.skills.npc.level.NpcBuildQuality;
import exiledsector.skills.npc.level.NpcFleetCategory;
import exiledsector.skills.npc.level.NpcFleetRules;
import exiledsector.skills.npc.level.NpcTreeConfig;
import exiledsector.skills.npc.level.TestFleetRules;
import exiledsector.skills.npc.modpool.GameContent;
import exiledsector.skills.npc.officer.NpcOfficerSkills;
import exiledsector.skills.npc.plan.NpcBuildPlan;
import exiledsector.skills.npc.plan.NpcBuildaroundFit;
import exiledsector.skills.npc.plan.NpcBuildPlans;
import exiledsector.skills.npc.plan.NpcBuildarounds;
import exiledsector.skills.npc.plan.NpcFleetPlan;
import exiledsector.skills.npc.plan.NpcPlanHull;
import exiledsector.skills.npc.plan.NpcPlanSwaps;
import exiledsector.skills.npc.plan.NpcShipBuilds;
import exiledsector.skills.npc.plan.NpcSlots;
import exiledsector.skills.npc.plan.NpcShipSlot;
import exiledsector.skills.npc.record.NpcTreeTag;
import exiledsector.skills.npc.role.NpcRole;
import exiledsector.skills.npc.role.NpcRoles;
import exiledsector.skills.npc.scoring.NpcFocus;
import exiledsector.skills.npc.splash.NpcAutomatedWings;
import exiledsector.skills.npc.splash.NpcOutlierWeapons;
import exiledsector.skills.npc.splash.NpcSplashPool;
import exiledsector.skills.npc.splash.NpcSplashRates;
import exiledsector.skills.npc.splash.NpcSplashStops;
import exiledsector.skills.npc.splash.NpcSplashes;
import exiledsector.skills.npc.elitefleet.NpcElitePlan;
import exiledsector.skills.npc.elitefleet.NpcElitePlanRecord;
import exiledsector.skills.npc.elitefleet.NpcElitePlans;
import exiledsector.skills.npc.weapon.NpcArmamentRules;
import exiledsector.skills.npc.weapon.VanillaWeaponData;
import exiledsector.skills.progression.ShipLevelConfig;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestPerson;
import exiledsector.testkit.TestStats;
import exiledsector.testkit.TestVariant;
import exiledsector.skills.npc.faction.NpcFactionTech;
import exiledsector.skills.npc.faction.NpcPersonalities;
import exiledsector.skills.npc.ship.NpcFastHulls;
import exiledsector.skills.npc.fleet.NpcFleetSeeds;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.mockito.Mockito;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.atomic.AtomicReference;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

public final class NpcPaperFleets implements AutoCloseable {

    public static final List<String> FACTIONS = List.of(Factions.HEGEMONY, Factions.TRITACHYON, Factions.LUDDIC_CHURCH, Factions.DIKTAT,
            Factions.PERSEAN, Factions.INDEPENDENT, Factions.PIRATES);

    public enum Part {
        FLUX_BALANCE,
        AUDIT,
        SPLASHES,
        TREE_AND_GRANTS,
        OFFICER_REPICK,
        WEAPON_STEP;

        public static final List<Part> SWITCHED_ONE_AT_A_TIME = List.of(FLUX_BALANCE, AUDIT, SPLASHES, TREE_AND_GRANTS, OFFICER_REPICK);
        public static final List<Part> REFITTING = List.of(WEAPON_STEP, SPLASHES, FLUX_BALANCE, AUDIT);
    }

    public enum Switch {
        RANGE_SPREAD,
        DAMAGE_MIX,
        MAIN_FAMILY,
        SHIELD_FIRST,
        PHASE_ZERO,
        SPLIT_LAYER,
        GRANTS,
        ELITE_MODIFIERS,
        KINDRED,
        VARIETY,
        FAST_HULLS
    }

    public interface ShipEdit {
        ShipEdit NONE = (shipName, member, options) -> options;

        PaperStatSheet.Options edit(String shipName, FleetMemberAPI member, PaperStatSheet.Options options);
    }

    public record Build(NpcBuildQuality quality, Set<Part> partsOff, Integer nodeCount, Float fluxLimit, Set<Switch> switchesOff, Float paidOpShare,
                        String elitePlanId) {

        public static Build of(NpcBuildQuality quality) {
            return new Build(quality, EnumSet.noneOf(Part.class), null, null, EnumSet.noneOf(Switch.class), null, null);
        }

        public static Build rolledLikeTheGame() {
            return of(null);
        }

        public Build(NpcBuildQuality quality, Set<Part> partsOff, Integer nodeCount, Float fluxLimit) {
            this(quality, partsOff, nodeCount, fluxLimit, EnumSet.noneOf(Switch.class), null, null);
        }

        public Build without(Part part) {
            Set<Part> off = EnumSet.noneOf(Part.class);
            off.addAll(partsOff);
            off.add(part);
            return new Build(quality, off, nodeCount, fluxLimit, switchesOff, paidOpShare, elitePlanId);
        }

        public Build without(Switch rule) {
            Set<Switch> off = EnumSet.noneOf(Switch.class);
            off.addAll(switchesOff);
            off.add(rule);
            return new Build(quality, partsOff, nodeCount, fluxLimit, off, paidOpShare, elitePlanId);
        }

        public Build withPaidOpShare(float share) {
            return new Build(quality, partsOff, nodeCount, fluxLimit, switchesOff, share, elitePlanId);
        }

        public Build withElitePlan(String planId) {
            return new Build(quality, partsOff, nodeCount, fluxLimit, switchesOff, paidOpShare, planId);
        }

        public Build refitOnly() {
            Build build = this;
            for (Part part : Part.REFITTING) {
                build = build.without(part);
            }
            return build;
        }

        public Build withNodes(int nodes) {
            return new Build(quality, partsOff, nodes, fluxLimit, switchesOff, paidOpShare, elitePlanId);
        }

        public Build withFluxLimit(float limit) {
            return new Build(quality, partsOff, nodeCount, limit, switchesOff, paidOpShare, elitePlanId);
        }
    }

    public record ShipOrdnance(Set<String> hullMods, float spent, float total, int treeOp, Set<String> treeNodeIds, int ventsAndCapacitors,
                               NpcHardRuleCheck hardRules, NpcCohesionFacts cohesion, NpcPlanFacts plan,
                               Map<String, String> weaponIdsBySlot, NpcPlanHull planHull, List<PaperWeapon> moduleWeapons) {

        public float unspent() {
            return total - spent;
        }
    }

    public record SpeedFacts(float baseSpeed, boolean fastHull, String officerlessPersonality) {
    }

    public record PipelineFleet(List<PaperShip> ships, Map<String, String> fitsByShip, Map<String, ShipOrdnance> ordnanceByShip, int auditRepairs,
                                int splashRolls, int splashedShips, String elitePlanId, String doctrineJobId, Map<String, List<String>> weaponIdsByShip,
                                Set<String> kindredWeaponIds, List<String> auditRepairKinds, Map<String, SpeedFacts> speedByShip) {

        public int shipsFittedDifferentlyFrom(PipelineFleet other) {
            int differing = 0;
            for (Map.Entry<String, String> fit : fitsByShip.entrySet()) {
                if (!fit.getValue().equals(other.fitsByShip().get(fit.getKey()))) {
                    differing++;
                }
            }
            return differing;
        }
    }

    public record OldFleet(List<PaperShip> ships, int keyMismatches, int fitMismatches, int skillMismatches) {
    }

    public record StockShip(String variantId, String hullId, ShipHullSpecAPI hullSpec, int fleetPoints) {
    }

    public record RosterShip(String variantId, boolean officered, String planId, String slotId) {

        public static RosterShip of(String variantId, boolean officered) {
            return new RosterShip(variantId, officered, null, null);
        }
    }

    public record Roster(List<RosterShip> ships, String fleetType, String memberIdPrefix) {

        public Roster {
            ships = List.copyOf(ships);
        }
    }

    private record Candidate(String variantId, VanillaShipData.Hull hull, VanillaShipData.StockVariant stock, Map<String, Candidate> modulesBySlot) {

        long mountedWeapons(VanillaCombatData data) {
            long mounted = stock.weaponIdsBySlot().entrySet().stream().filter(slotWeapon -> data.weapon(slotWeapon.getValue()) != null
                    && hull.spec().getWeaponSlotAPI(slotWeapon.getKey()) != null).count();
            return mounted + modulesBySlot.values().stream().mapToLong(module -> module.mountedWeapons(data)).sum();
        }
    }

    private record ComposedMember(FleetMemberAPI member, String name) {
    }

    static final int MAX_MOD_FACTIONS = 4;
    private static final int MIN_OTHER_SHIPS = 3;
    private static final int MAX_ROSTER_SHIPS = 30;
    private static final int MAX_OTHER_SHIPS = 6;
    private static final int MIN_MOUNTED_WEAPONS = 2;
    private static final int OFFICER_LEVEL = 5;
    private static final float ELITE_SKILL_LEVEL = 2f;
    private static final float PLAIN_SKILL_LEVEL = 1f;
    private static final int PLAYER_LEVEL = 15;
    private static final Map<NpcFleetCategory, Integer> LEVEL_BY_CATEGORY = Map.of(NpcFleetCategory.PIRATE, 15, NpcFleetCategory.FACTION, 25,
            NpcFleetCategory.AI, 35);
    private static final String SPLASH_PURPOSE = "splash";
    private static final String D_HULL_SUFFIX = "_default_D";
    private static final String LEVELS_PATH = ExiledSector.configPath("npc_fleet_rules.csv");
    private static final String ELITE_COLUMN = "elite";
    private static final String FULL_ELITE_PERCENT = "100";
    private static final Set<HullSize> FLAGSHIP_SIZES = EnumSet.of(HullSize.CRUISER, HullSize.CAPITAL_SHIP);
    private static final Set<HullSize> OTHER_SIZES = EnumSet.of(HullSize.FRIGATE, HullSize.DESTROYER, HullSize.CRUISER);
    private static final Set<String> SKIPPED_HINTS = Set.of("CIVILIAN", "STATION", "MODULE", "HIDE_IN_CODEX", "UNBOARDABLE");
    private static final Set<String> NON_COMBAT_HINTS = Set.of("CIVILIAN", "STATION", "MODULE");
    private static final List<String> SKIPPED_HULL_MOD_IDS = List.of(SkillTreeHullMod.ID);
    private static final List<String> SERVED_GAME_SETTINGS = List.of("dissipationPerVent", "fluxPerCapacitor");
    private static final Path OLD_BASELINE_FOLDER = Path.of("exiledsector-skill-tree/src/test/resources/npc/old_baseline");

    private final TestGame game;
    private final VanillaCombatData data;
    private final PaperStatSheet sheet;
    private final Map<String, List<Candidate>> candidatesByFaction = new TreeMap<>();
    private final Map<String, Set<String>> paletteByFaction = new TreeMap<>();
    private final Map<String, Set<String>> knownHullModsByFaction = new TreeMap<>();
    private final Map<String, Set<String>> knownHullsByFaction = new TreeMap<>();
    private final Map<String, Set<String>> knownWingsByFaction = new TreeMap<>();
    private final Map<String, Integer> aggressionByFaction = new TreeMap<>();
    private final List<String> factionIds = new ArrayList<>(FACTIONS);
    private final List<Object> sharedSpecs = new ArrayList<>();
    private final Map<String, ShipHullSpecAPI> hullSpecsById = new HashMap<>();
    private final List<ShipHullSpecAPI> allCombatHullSpecs = new ArrayList<>();
    private final Map<String, ShipHullSpecAPI> techHullSpecsById = new HashMap<>();
    private final Set<String> registeredStockVariantIds = new HashSet<>();
    private final Map<String, Map<String, JSONObject>> oldFleetsByFile = new HashMap<>();
    private Integer servedNodeCount;
    private int defaultMaxLevel;
    private int defaultMaxAllocatedNodes;
    private final JSONArray splashRates;
    private final JSONArray splashStops;
    private final JSONArray outlierAllowList;
    private final JSONArray wingSplashStops;
    private final JSONArray automatedWingAllowList;

    private NpcPaperFleets(TestGame game, VanillaCombatData data, PaperStatSheet sheet, JSONArray splashRates, JSONArray splashStops,
                           JSONArray outlierAllowList) throws IOException, JSONException {
        this.game = game;
        this.data = data;
        this.sheet = sheet;
        this.splashRates = splashRates;
        this.splashStops = splashStops;
        this.outlierAllowList = outlierAllowList;
        this.wingSplashStops = NpcCohesionData.rows(NpcSplashStops.WING_DATA_PATH);
        this.automatedWingAllowList = NpcCohesionData.rows(NpcAutomatedWings.DATA_PATH);
    }

    public static boolean available() {
        return VanillaWeaponData.available();
    }

    public static NpcPaperFleets open() throws Exception {
        RealSkillData.load();
        NpcCohesionData.load();
        TestGame game = TestGame.openInCampaign();
        try {
            return openIn(game);
        } catch (Exception | Error e) {
            game.close();
            throw e;
        }
    }

    private static NpcPaperFleets openIn(TestGame game) throws Exception {
        VanillaWeaponData weapons = VanillaWeaponData.load();
        weapons.install(game);
        Set<String> autofitWeaponIds = NpcFleetAuditReport.giveAutofitCategories(weapons.specs());
        NpcFleetAuditReport.loadTables(game);
        TestCsv.serve(game.settings(), "faction", "data/config/exiledSector/npc_faction_focus.csv",
                NpcCohesionData.rows("data/config/exiledSector/npc_faction_focus.csv"));
        TestCsv.serve(game.settings(), "system", "data/config/exiledSector/npc_ship_system_focus.csv",
                NpcCohesionData.rows("data/config/exiledSector/npc_ship_system_focus.csv"));
        TestCsv.serve(game.settings(), "personality", NpcFocus.PERSONALITY_PATH, NpcCohesionData.rows(NpcFocus.PERSONALITY_PATH));
        NpcFocus.load();
        TestFleetRules.load(game.settings(), ProjectFiles.csvRows(LEVELS_PATH));
        TestFactionVolumes.load(game.settings(), NpcCohesionData.rows("data/config/exiledSector/npc_faction_volumes.csv"));
        TestCsv.serve(game.settings(), NpcFactionTech.FACTION_COLUMN, NpcFactionTech.DATA_PATH, NpcCohesionData.rows(NpcFactionTech.DATA_PATH));
        NpcFactionTech.load();
        TestCsv.serve(game.settings(), NpcEliteAuraTable.SOURCE_COLUMN, NpcEliteAuraTable.DATA_PATH, NpcCohesionData.rows(NpcEliteAuraTable.DATA_PATH));
        NpcEliteAuraTable.load();
        TestEliteAuras.register();
        WormholeAnchorLinks.install();
        TestCsv.serve(game.settings(), NpcConvertedHangar.HULL_SIZE_COLUMN, NpcConvertedHangar.DATA_PATH,
                NpcCohesionData.rows(NpcConvertedHangar.DATA_PATH));
        NpcConvertedHangar.load();
        NpcShipBuilds.register(ProjectFiles.csvRows(NpcShipBuilds.DATA_PATH));
        NpcBuildarounds.register(ProjectFiles.csvRows(NpcBuildarounds.DATA_PATH));
        NpcSlots.register(ProjectFiles.csvRows(NpcSlots.DATA_PATH));
        NpcBuildPlans.register(ProjectFiles.csvRows(NpcBuildPlans.DATA_PATH));
        when(game.settings().getFloat("qualityPerDMod")).thenReturn(0.25f);
        for (String settingId : SERVED_GAME_SETTINGS) {
            float value = VanillaCombatData.setting(settingId);
            when(game.settings().getFloat(settingId)).thenReturn(value);
        }
        when(game.settings().createEmptyVariant(anyString(), any()))
                .thenAnswer(call -> TestVariant.variant().hullSpec(call.getArgument(1)).hullVariantId(call.getArgument(0)).build());
        when(game.sector().getListenerManager()).thenReturn(mock(ListenerManagerAPI.class));
        MutableCharacterStatsAPI playerStats = mock(MutableCharacterStatsAPI.class);
        when(playerStats.getLevel()).thenReturn(PLAYER_LEVEL);
        when(game.sector().getPlayerStats()).thenReturn(playerStats);
        when(game.sector().getSeedString()).thenReturn("PAPER-COMBAT");
        game.luna().set(NpcTreeConfig.OTHER_SHIP_CHANCE_FIELD_ID, 100);

        VanillaCombatData data = VanillaCombatData.load();
        VanillaHullModEffects hullModEffects = VanillaHullModEffects.load(data);
        installHullMods(game, data, hullModEffects);
        NpcPaperFleets fleets = new NpcPaperFleets(game, data, new PaperStatSheet(data, hullModEffects),
                NpcCohesionData.rows(NpcSplashRates.DATA_PATH), NpcCohesionData.rows(NpcSplashStops.DATA_PATH),
                NpcCohesionData.rows(NpcOutlierWeapons.DATA_PATH));
        fleets.findCandidates(weapons, autofitWeaponIds);
        fleets.knownHullModsByFaction.putAll(data.knownHullModIdsByFaction());
        fleets.knownWingsByFaction.putAll(weapons.knownWingIdsByFaction());
        serveFactionSpecs(game, fleets.knownWingsByFaction);
        fleets.sharedSpecs.addAll(weapons.specs());
        fleets.sharedSpecs.addAll(game.settings().getAllFighterWingSpecs());
        for (String variantId : game.settings().getAllVariantIds()) {
            ShipVariantAPI registeredVariant = game.settings().getVariant(variantId);
            if (registeredVariant != null) {
                fleets.sharedSpecs.add(registeredVariant);
            }
        }
        for (VanillaCombatData.HullModRow row : data.hullMods().values()) {
            HullModSpecAPI hullModSpec = game.settings().getHullModSpec(row.id());
            if (hullModSpec != null) {
                fleets.sharedSpecs.add(hullModSpec);
            }
        }
        when(game.settings().getHullSpec(anyString())).thenAnswer(call -> fleets.hullSpecOrItsBase(call.getArgument(0)));
        when(game.settings().getAllShipHullSpecs()).thenReturn(fleets.allCombatHullSpecs);
        fleets.defaultMaxLevel = ShipLevelConfig.maxLevel();
        fleets.defaultMaxAllocatedNodes = ShipLevelConfig.maxAllocatedNodes();
        return fleets;
    }

    private static void serveFactionSpecs(TestGame game, Map<String, Set<String>> knownWingsByFaction) {
        List<FactionSpecAPI> factionSpecs = new ArrayList<>();
        knownWingsByFaction.forEach((factionId, knownWingIds) -> {
            FactionSpecAPI factionSpec = mock(FactionSpecAPI.class, withSettings().stubOnly());
            when(factionSpec.getId()).thenReturn(factionId);
            when(factionSpec.getKnownFighters()).thenReturn(knownWingIds);
            factionSpecs.add(factionSpec);
        });
        when(game.settings().getAllFactionSpecs()).thenReturn(factionSpecs);
    }

    private static void installHullMods(TestGame game, VanillaCombatData data, VanillaHullModEffects hullModEffects) {
        for (VanillaCombatData.HullModRow row : data.hullMods().values()) {
            if (SKIPPED_HULL_MOD_IDS.contains(row.id())) {
                continue;
            }
            HullModSpecAPI spec = game.hullMod(row.id());
            int[] costs = row.costsBySize();
            when(spec.getCostFor(HullSize.FRIGATE)).thenReturn(costs[0]);
            when(spec.getCostFor(HullSize.DESTROYER)).thenReturn(costs[1]);
            when(spec.getCostFor(HullSize.CRUISER)).thenReturn(costs[2]);
            when(spec.getCostFor(HullSize.CAPITAL_SHIP)).thenReturn(costs[3]);
            when(spec.getTags()).thenReturn(row.tags());
            when(spec.hasTag(anyString())).thenAnswer(call -> row.tags().contains(call.<String>getArgument(0)));
            if (hullModEffects.effect(row.id()) != null) {
                when(spec.getEffect()).thenReturn(hullModEffects.effect(row.id()));
            }
        }
    }

    private static boolean skipped(VanillaShipData.Hull hull) {
        return !Collections.disjoint(hull.hints(), SKIPPED_HINTS);
    }

    private void findCandidates(VanillaWeaponData weapons, Set<String> autofitWeaponIds) throws Exception {
        VanillaShipData ships = VanillaShipData.load();
        Map<String, VanillaShipData.StockVariant> stocksById = new HashMap<>();
        ships.variants().forEach(stock -> stocksById.put(stock.variantId(), stock));
        List<Candidate> candidates = new ArrayList<>();
        for (VanillaShipData.StockVariant stock : ships.variants()) {
            VanillaShipData.Hull hull = ships.hullsById().get(stock.hullId());
            if (hull == null || skipped(hull) || data.hull(stock.hullId()) == null) {
                continue;
            }
            Candidate candidate = candidate(stock, hull, ships, stocksById);
            HullSize size = hull.spec().getHullSize();
            if (candidate != null && candidate.mountedWeapons(data) >= MIN_MOUNTED_WEAPONS && (FLAGSHIP_SIZES.contains(size) || OTHER_SIZES.contains(size))) {
                share(candidate);
                candidates.add(candidate);
            }
        }
        for (VanillaShipData.Hull hull : ships.hullsById().values()) {
            if (data.hull(hull.hullId()) == null || !Collections.disjoint(hull.hints(), NON_COMBAT_HINTS)) {
                continue;
            }
            if (!hullSpecsById.containsKey(hull.hullId())) {
                describeHull(hull.spec(), data.hull(hull.hullId()));
                sharedSpecs.add(hull.spec());
            }
            techHullSpecsById.put(hull.hullId(), hull.spec());
            if (!skipped(hull)) {
                allCombatHullSpecs.add(hull.spec());
            }
        }
        linkSkinsToBaseHulls(ships);
        Map<String, Set<String>> knownHulls = ships.knownHullIdsByFaction();
        Map<String, Set<String>> knownWeapons = weapons.knownWeaponIdsByFaction();
        List<String> candidateFactionIds = new ArrayList<>(FACTIONS);
        knownHulls.keySet().stream().filter(factionId -> !FACTIONS.contains(factionId)).forEach(candidateFactionIds::add);
        for (String factionId : candidateFactionIds) {
            Set<String> hulls = knownHulls.getOrDefault(factionId, Set.of());
            candidatesByFaction.put(factionId, candidates.stream().filter(candidate -> hulls.contains(candidate.hull().hullId())).toList());
            Set<String> palette = new LinkedHashSet<>(knownWeapons.getOrDefault(factionId, Set.of()));
            palette.retainAll(autofitWeaponIds);
            paletteByFaction.put(factionId, palette);
            knownHullsByFaction.put(factionId, hulls);
        }
        for (JSONObject faction : GameContent.current().factions()) {
            JSONObject doctrine = faction.optJSONObject("factionDoctrine");
            if (doctrine != null && doctrine.has("aggression")) {
                aggressionByFaction.put(faction.optString("id"), doctrine.optInt("aggression", NpcPersonalities.STEADY_AGGRESSION));
            }
        }
        Set<String> vanillaFactionIds = new HashSet<>();
        GameContent.vanilla().factions().forEach(faction -> vanillaFactionIds.add(faction.optString("id")));
        candidateFactionIds.stream().filter(factionId -> !factionId.isEmpty() && !vanillaFactionIds.contains(factionId) && canCompose(factionId)
                        && !paletteByFaction.get(factionId).isEmpty())
                .sorted(Comparator.comparingInt((String factionId) -> -candidatesByFaction.get(factionId).size()).thenComparing(factionId -> factionId))
                .limit(MAX_MOD_FACTIONS).forEach(factionIds::add);
    }

    private void linkSkinsToBaseHulls(VanillaShipData ships) {
        for (VanillaShipData.Hull hull : ships.hullsById().values()) {
            VanillaCombatData.HullRow row = data.hull(hull.hullId());
            VanillaShipData.Hull baseHull = row == null || row.baseHullId() == null ? null : ships.hullsById().get(row.baseHullId());
            if (baseHull != null && baseHull != hull) {
                when(hull.spec().getBaseHull()).thenReturn(baseHull.spec());
                when(hull.spec().getBaseHullId()).thenReturn(baseHull.hullId());
            }
        }
    }

    private Candidate candidate(VanillaShipData.StockVariant stock, VanillaShipData.Hull hull, VanillaShipData ships,
                                Map<String, VanillaShipData.StockVariant> stocksById) {
        Map<String, Candidate> modulesBySlot = new LinkedHashMap<>();
        for (Map.Entry<String, String> module : stock.moduleVariantIdsBySlot().entrySet()) {
            VanillaShipData.StockVariant moduleStock = stocksById.get(module.getValue());
            VanillaShipData.Hull moduleHull = moduleStock == null ? null : ships.hullsById().get(moduleStock.hullId());
            if (moduleHull == null || data.hull(moduleHull.hullId()) == null) {
                return null;
            }
            modulesBySlot.put(module.getKey(), new Candidate(moduleStock.variantId(), moduleHull, moduleStock, Map.of()));
        }
        return new Candidate(stock.variantId(), hull, stock, modulesBySlot);
    }

    private void share(Candidate candidate) {
        if (hullSpecsById.putIfAbsent(candidate.hull().hullId(), candidate.hull().spec()) == null) {
            describeHull(candidate.hull().spec(), data.hull(candidate.hull().hullId()));
            sharedSpecs.add(candidate.hull().spec());
            sharedSpecs.addAll(candidate.hull().spec().getAllWeaponSlotsCopy());
        }
        candidate.modulesBySlot().values().forEach(this::share);
    }

    private boolean canCompose(String factionId) {
        List<Candidate> candidates = candidatesByFaction.getOrDefault(factionId, List.of());
        return candidates.stream().anyMatch(candidate -> FLAGSHIP_SIZES.contains(candidate.hull().spec().getHullSize()))
                && candidates.stream().anyMatch(candidate -> OTHER_SIZES.contains(candidate.hull().spec().getHullSize()));
    }

    public List<String> factionIds() {
        return List.copyOf(factionIds);
    }

    private void forgetInvocations() {
        Mockito.clearInvocations(game.settings(), game.sector());
        Mockito.clearInvocations(sharedSpecs.toArray());
        game.global().clearInvocations();
    }

    private static void describeHull(ShipHullSpecAPI spec, VanillaCombatData.HullRow row) {
        ShipHullSpecAPI.EngineSpecAPI engine = mock(ShipHullSpecAPI.EngineSpecAPI.class);
        when(engine.getMaxSpeed()).thenReturn(row.maxSpeed());
        when(spec.getEngineSpec()).thenReturn(engine);
        ShieldType shieldType = row.shieldType().isEmpty() ? ShieldType.NONE : ShieldType.valueOf(row.shieldType());
        when(spec.getShieldType()).thenReturn(shieldType);
        when(spec.isPhase()).thenReturn(row.phase());
        ShipHullSpecAPI.ShieldSpecAPI shield = mock(ShipHullSpecAPI.ShieldSpecAPI.class, withSettings().stubOnly());
        when(shield.getType()).thenReturn(shieldType);
        when(shield.getArc()).thenReturn(row.shieldArc());
        when(shield.getFluxPerDamageAbsorbed()).thenReturn(row.shieldEfficiency());
        when(spec.getShieldSpec()).thenReturn(shield);
        when(spec.getHitpoints()).thenReturn(row.hitpoints());
        when(spec.getArmorRating()).thenReturn(row.armour());
        when(spec.getFluxCapacity()).thenReturn(row.maxFlux());
        when(spec.getFluxDissipation()).thenReturn(row.dissipation());
        when(spec.getFighterBays()).thenReturn(row.fighterBays());
        when(spec.getManufacturer()).thenReturn(row.manufacturer());
        when(spec.getShipSystemId()).thenReturn(row.systemId());
        when(spec.getShipDefenseId()).thenReturn(row.defenseId());
        when(spec.getSuppliesToRecover()).thenReturn(row.deploymentPoints());
        when(spec.getSuppliesPerMonth()).thenReturn(row.suppliesPerMonth());
        when(spec.getFleetPoints()).thenReturn(row.fleetPoints());
        when(spec.getBuiltInMods()).thenReturn(new ArrayList<>(row.builtInMods()));
        when(spec.getBuiltInWings()).thenReturn(new ArrayList<>(row.builtInWings()));
        when(spec.isBuiltInWing(anyInt())).thenAnswer(call -> call.<Integer>getArgument(0) < row.builtInWings().size());
    }

    public Set<String> failedEffects() {
        return sheet.failedEffects();
    }

    public List<PaperShip> vanilla(String factionId, long seed) {
        return vanilla(factionId, seed, ShipEdit.NONE);
    }

    private List<PaperShip> vanilla(String factionId, long seed, ShipEdit edit) {
        List<ComposedMember> composed = compose(factionId, seed);
        if (composed.isEmpty()) {
            return List.of();
        }
        CampaignFleetAPI fleet = fleet(factionId, seed, composed.stream().map(ComposedMember::member).toList());
        DefaultFleetInflater inflater = new DefaultFleetInflater(params(seed));
        when(fleet.getInflater()).thenReturn(inflater);
        inflater.inflate(fleet);
        forgetInvocations();
        List<PaperShip> ships = new ArrayList<>();
        for (ComposedMember entry : composed) {
            ships.add(sheet.snapshot(entry.member(), entry.name(), edit.edit(entry.name(), entry.member(), new PaperStatSheet.Options(false, null))));
        }
        return ships;
    }

    public List<PaperShip> withTreesFrom(String factionId, long seed, Build weaponsFrom, Build treesFrom) {
        Map<String, String> treeTagsByShip = new HashMap<>();
        pipeline(factionId, seed, treesFrom, (shipName, member, options) -> {
            treeTagsByShip.put(shipName, NpcTreeTag.find(member.getVariant()));
            return options;
        });
        return pipeline(factionId, seed, weaponsFrom, (shipName, member, options) -> {
            String treeTag = treeTagsByShip.get(shipName);
            if (treeTag != null) {
                PaperFleetLevelling.applyTree(fleetMemoryOf(member), member, treeTag);
            }
            return options;
        }).ships();
    }

    private static ShipSkillData withFleetGrants(ShipSkillData treeData, MemoryAPI fleetMemory, String memberId) {
        List<String> grantedNodeIds = NpcGrants.nodeIdsFor(fleetMemory, memberId);
        if (treeData == null || grantedNodeIds.isEmpty()) {
            return treeData;
        }
        ShipSkillData grantedTree = treeData.fullCopy();
        for (String nodeId : grantedNodeIds) {
            SkillNode node = SkillTree.get(nodeId);
            if (node != null && !grantedTree.isAllocated(nodeId) && ShipTrees.isFleetGrantable(node)) {
                ShipTrees.allocateFleetGrant(grantedTree, node);
            }
        }
        return grantedTree;
    }

    private static MemoryAPI fleetMemoryOf(FleetMemberAPI member) {
        CampaignFleetAPI fleet = NpcGrants.sourceFleetOf(member);
        return fleet == null ? null : fleet.getMemoryWithoutUpdate();
    }

    public List<PaperShip> untreedWithVanillaHullMods(String factionId, long seed, Build weaponsFrom) {
        Map<String, List<String>> hullModsByShip = new HashMap<>();
        vanilla(factionId, seed, (shipName, member, options) -> {
            hullModsByShip.put(shipName, new ArrayList<>(member.getVariant().getHullMods()));
            return options;
        });
        return pipeline(factionId, seed, weaponsFrom, (shipName, member, options) -> {
            ShipVariantAPI variant = member.getVariant();
            new ArrayList<>(variant.getHullMods()).forEach(variant::removeMod);
            hullModsByShip.getOrDefault(shipName, List.of()).forEach(variant::addMod);
            return new PaperStatSheet.Options(false, options.captainSkills());
        }).ships();
    }

    public PipelineFleet pipeline(String factionId, long seed, Build build) {
        return pipeline(factionId, seed, build, ShipEdit.NONE);
    }

    public PipelineFleet pipeline(String factionId, long seed, Build build, Roster roster) {
        return pipeline(factionId, seed, build, ShipEdit.NONE, roster);
    }

    private PipelineFleet pipeline(String factionId, long seed, Build build, ShipEdit edit) {
        return pipeline(factionId, seed, build, edit, null);
    }

    private PipelineFleet pipeline(String factionId, long seed, Build build, ShipEdit edit, Roster roster) {
        boolean elite = build.elitePlanId() != null;
        if (elite) {
            serveElitePlans(true);
            serveLevels(factionId);
        }
        try (NpcPaperSwitches switches = NpcPaperSwitches.open(build)) {
            return buildPipeline(factionId, seed, build, edit, roster);
        } finally {
            if (elite) {
                serveElitePlans(false);
                serveLevels(null);
            }
        }
    }

    public List<NpcElitePlan> elitePlansFor(String factionId) {
        serveElitePlans(true);
        List<NpcElitePlan> plans = NpcElitePlans.all().stream().filter(plan -> isWithinReach(plan, factionId)).toList();
        serveElitePlans(false);
        return plans;
    }

    public boolean isWithinReach(NpcElitePlan plan, String factionId) {
        return NpcFactionTech.isMarketFaction(factionId) && plan.reaches(NpcFactionTech.positionOf(factionId, knownCombatHulls(factionId)));
    }

    public List<NpcElitePlan> elitePlans() {
        serveElitePlans(true);
        List<NpcElitePlan> plans = NpcElitePlans.all();
        serveElitePlans(false);
        return plans;
    }

    public List<ShipHullSpecAPI> knownTechHulls(String factionId) {
        return new TreeSet<>(knownHullsByFaction.getOrDefault(factionId, Set.of())).stream().map(techHullSpecsById::get).filter(Objects::nonNull).toList();
    }

    public List<ShipHullSpecAPI> knownCombatHulls(String factionId) {
        return new TreeSet<>(knownHullsByFaction.getOrDefault(factionId, Set.of())).stream().map(hullSpecsById::get).filter(Objects::nonNull)
                .filter(allCombatHullSpecs::contains).toList();
    }

    public NpcElitePlan elitePlan(String elitePlanId) {
        serveElitePlans(true);
        NpcElitePlan plan = NpcElitePlans.byId(elitePlanId);
        serveElitePlans(false);
        return plan;
    }

    private void serveLevels(String eliteFactionId) {
        try {
            JSONArray levelRows = ProjectFiles.csvRows(LEVELS_PATH);
            boolean listed = false;
            for (int index = 0; index < levelRows.length(); index++) {
                JSONObject levelRow = levelRows.getJSONObject(index);
                if (levelRow.optString("id").equals(eliteFactionId)) {
                    levelRow.put(ELITE_COLUMN, FULL_ELITE_PERCENT);
                    listed = true;
                }
            }
            if (eliteFactionId != null && !listed) {
                levelRows.put(new JSONObject().put("id", eliteFactionId).put(ELITE_COLUMN, FULL_ELITE_PERCENT));
            }
            TestFleetRules.load(game.settings(), levelRows);
        } catch (IOException | JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    private void serveElitePlans(boolean on) {
        try {
            TestCsv.serve(game.settings(), NpcElitePlans.PLAN_COLUMN, NpcElitePlans.DATA_PATH,
                    on ? ProjectFiles.csvRows(NpcElitePlans.DATA_PATH) : new JSONArray());
        } catch (IOException | JSONException e) {
            throw new IllegalStateException(e);
        }
        NpcElitePlans.load();
    }

    private PipelineFleet buildPipeline(String factionId, long seed, Build build, ShipEdit edit, Roster roster) {
        serveSplashes(!build.partsOff().contains(Part.SPLASHES));
        serveNodeCount(build.nodeCount());
        List<ComposedMember> composed = roster == null ? compose(factionId, seed) : compose(factionId, seed, roster);
        if (build.elitePlanId() != null) {
            composed = withSlotMinimums(factionId, seed, build.elitePlanId(), composed);
        }
        List<FleetMemberAPI> members = composed.stream().map(ComposedMember::member).toList();
        CampaignFleetAPI fleet = fleet(factionId, seed, members);
        if (roster != null) {
            followRoster(fleet.getMemoryWithoutUpdate(), roster, members);
        }
        NpcBuildQuality quality = build.quality() == null ? NpcBuildQuality.rolled(fleet) : build.quality();
        fleet.getMemoryWithoutUpdate().set(NpcBuildQuality.MEMORY_KEY, quality.name());
        if (build.elitePlanId() != null) {
            fleet.getMemoryWithoutUpdate().set(NpcElitePlanRecord.PLAN_MEMORY_KEY, build.elitePlanId());
            fleet.getMemoryWithoutUpdate().set(NpcElitePlanRecord.SEED_MEMORY_KEY, Long.toString(seed, Character.MAX_RADIX));
        }
        if (build.partsOff().contains(Part.AUDIT)) {
            fleet.getMemoryWithoutUpdate().set(NpcFleetAudits.MEMORY_KEY, new HashMap<String, String>());
        }
        boolean fluxBalanceOff = build.partsOff().contains(Part.FLUX_BALANCE);
        markSettled(members, fluxBalanceOff);
        Map<String, Map<String, Float>> startingSkills = new HashMap<>();
        members.forEach(member -> startingSkills.put(member.getId(), PaperStatSheet.captainSkills(member)));
        DefaultFleetInflater inflater = build.partsOff().contains(Part.WEAPON_STEP) ? new DefaultFleetInflater(params(seed))
                : new NpcFleetInflater(params(seed));
        when(fleet.getInflater()).thenReturn(inflater);
        inflater.inflate(fleet);
        when(fleet.isInflated()).thenReturn(true);
        markSettled(members, fluxBalanceOff);
        PaperFleetLevelling.levelToTheEnd(fleet);
        NpcFluxBalance.forgetPendingFits();
        List<PaperShip> ships = new ArrayList<>();
        boolean tree = !build.partsOff().contains(Part.TREE_AND_GRANTS);
        boolean keepStartingSkills = build.partsOff().contains(Part.OFFICER_REPICK);
        Map<String, PaperStatSheet.Options> optionsByShip = new HashMap<>();
        Map<String, PaperShip> shipsByName = new HashMap<>();
        for (ComposedMember entry : composed) {
            Map<String, Float> skills = keepStartingSkills ? startingSkills.get(entry.member().getId()) : null;
            PaperStatSheet.Options options = edit.edit(entry.name(), entry.member(), new PaperStatSheet.Options(tree, skills));
            PaperShip ship = sheet.snapshot(entry.member(), entry.name(), options);
            ships.add(ship);
            optionsByShip.put(entry.name(), options);
            shipsByName.put(entry.name(), ship);
        }
        Map<String, String> fitsByShip = new LinkedHashMap<>();
        Map<String, ShipOrdnance> ordnanceByShip = new LinkedHashMap<>();
        int splashedShips = 0;
        for (ComposedMember entry : composed) {
            ShipVariantAPI variant = entry.member().getVariant();
            fitsByShip.put(entry.name(), fitOf(variant));
            String treeTag = NpcTreeTag.find(variant);
            ShipSkillData treeData = treeTag == null ? null : NpcTreeTag.decode(treeTag);
            ShipSkillData grantedTreeData = withFleetGrants(treeData, fleet.getMemoryWithoutUpdate(), entry.member().getId());
            ordnanceByShip.put(entry.name(), new ShipOrdnance(new TreeSet<>(variant.getHullMods()), variant.computeOPCost(null),
                    variant.getHullSpec().getOrdnancePoints(null), treeTag == null ? 0 : NpcFleetLeveller.treeOpOf(entry.member(), treeTag),
                    treeData == null ? Set.of() : new TreeSet<>(treeData.getAllocatedNodeIds()), variant.getNumFluxVents() + variant.getNumFluxCapacitors(),
                    NpcHardRuleCheck.of(entry.member(), fleet.getMemoryWithoutUpdate(), treeData),
                    NpcCohesionFacts.of(entry.member(), fleet.getMemoryWithoutUpdate(), treeData),
                    NpcPlanFacts.of(entry.member(), fleet.getMemoryWithoutUpdate(), grantedTreeData, sheet, shipsByName.get(entry.name()),
                            optionsByShip.get(entry.name())),
                    weaponIdsBySlot(variant), NpcPlanHull.of(entry.member()), moduleWeapons(entry.member())));
            if (hasSplash(factionId, entry.member())) {
                splashedShips++;
            }
        }
        List<NpcAuditRepair> repairs = NpcAuditFacts.repairsOf(fleet.getMemoryWithoutUpdate());
        int auditRepairs = repairs.size();
        List<String> auditRepairKinds = repairs.stream().map(NpcPaperFleets::repairKind).toList();
        int splashRolls = splashRolls(fleet, factionId, quality, inflater.getQuality(), members);
        forgetInvocations();
        String elitePlanId = NpcElitePlanRecord.planIdOf(fleet.getMemoryWithoutUpdate());
        String doctrineRoleId = NpcFleetLeveller.doctrineOf(fleet).doctrineRoleId();
        NpcRole doctrineRole = doctrineRoleId == null ? null : NpcRoles.byId(doctrineRoleId);
        Map<String, List<String>> weaponIdsByShip = new LinkedHashMap<>();
        composed.forEach(entry -> weaponIdsByShip.put(entry.name(), fittedWeaponIds(entry.member())));
        Map<String, SpeedFacts> speedByShip = new LinkedHashMap<>();
        composed.forEach(entry -> speedByShip.put(entry.name(), speedFactsOf(entry.member())));
        return new PipelineFleet(ships, fitsByShip, ordnanceByShip, auditRepairs, splashRolls, splashedShips, elitePlanId,
                doctrineRole == null ? null : doctrineRole.jobId(), weaponIdsByShip, kindredWeaponIds(fleet), auditRepairKinds, speedByShip);
    }

    public OldFleet oldBaseline(String factionId, long seed, Integer nodeCount) throws IOException, JSONException {
        serveNodeCount(nodeCount);
        JSONObject recordedFleet = oldFleets(nodeCount).get(factionId + "_" + seed);
        JSONArray shipRecords = recordedFleet == null ? new JSONArray() : recordedFleet.getJSONArray("ships");
        List<ComposedMember> composed = compose(factionId, seed);
        int keyMismatches = Math.max(0, composed.size() - shipRecords.length());
        int fitMismatches = 0;
        int skillMismatches = 0;
        List<FleetMemberAPI> members = new ArrayList<>();
        List<String> names = new ArrayList<>();
        for (int index = 0; index < shipRecords.length(); index++) {
            JSONObject shipRecord = shipRecords.getJSONObject(index);
            ComposedMember twin = index < composed.size() ? composed.get(index) : null;
            FleetMemberAPI member = oldMember(factionId + "_" + seed + "_" + index, shipRecord);
            if (twin == null || !twin.name().equals(shipRecord.getString("name"))) {
                keyMismatches++;
            } else if (!PaperStatSheet.captainSkills(twin.member()).equals(PaperStatSheet.captainSkills(member))) {
                skillMismatches++;
            }
            if (!fitOf(member.getVariant()).equals(shipRecord.getString("fit"))) {
                fitMismatches++;
            }
            members.add(member);
            names.add(shipRecord.getString("name"));
        }
        List<PaperShip> ships = new ArrayList<>();
        if (!members.isEmpty()) {
            CampaignFleetAPI fleet = fleet(factionId, seed, members);
            when(fleet.isInflated()).thenReturn(true);
            for (int index = 0; index < members.size(); index++) {
                ships.add(sheet.snapshot(members.get(index), names.get(index), new PaperStatSheet.Options(true, null)));
            }
        }
        forgetInvocations();
        return new OldFleet(ships, keyMismatches, fitMismatches, skillMismatches);
    }

    private Map<String, JSONObject> oldFleets(Integer nodeCount) throws IOException, JSONException {
        String fileName = nodeCount == null ? "default.json" : "nodes_" + nodeCount + ".json";
        Map<String, JSONObject> fleetsByKey = oldFleetsByFile.get(fileName);
        if (fleetsByKey == null) {
            fleetsByKey = new HashMap<>();
            Path file = ProjectFiles.projectRoot().resolve(OLD_BASELINE_FOLDER).resolve(fileName);
            JSONArray recordedFleets = new JSONObject(Files.readString(file, StandardCharsets.UTF_8)).getJSONArray("fleets");
            for (int index = 0; index < recordedFleets.length(); index++) {
                JSONObject recordedFleet = recordedFleets.getJSONObject(index);
                fleetsByKey.put(recordedFleet.getString("faction") + "_" + recordedFleet.getLong("seed"), recordedFleet);
            }
            oldFleetsByFile.put(fileName, fleetsByKey);
        }
        return fleetsByKey;
    }

    private FleetMemberAPI oldMember(String memberId, JSONObject shipRecord) throws JSONException {
        ShipHullSpecAPI hullSpec = hullSpecsById.get(shipRecord.getString("hullId"));
        TestVariant variantBuilder = TestVariant.variant().hullVariantId(shipRecord.getString("variantId")).hullSpec(hullSpec)
                .flux(shipRecord.getInt("vents"), shipRecord.getInt("capacitors")).mods(strings(shipRecord.getJSONArray("hullMods")))
                .permaMods(strings(shipRecord.getJSONArray("permaMods"))).sMods(strings(shipRecord.getJSONArray("sMods")))
                .wings(strings(shipRecord.getJSONArray("wings"))).tags(strings(shipRecord.getJSONArray("tags")));
        JSONObject weaponsBySlot = shipRecord.getJSONObject("weapons");
        for (String slotId : keys(weaponsBySlot)) {
            variantBuilder.weapon(slotId, game.settings().getWeaponSpec(weaponsBySlot.getString(slotId)));
        }
        PersonAPI captain = null;
        JSONObject captainRecord = shipRecord.optJSONObject("captain");
        if (captainRecord != null) {
            TestPerson officer = TestPerson.officer().id("officer_" + memberId).level(captainRecord.getInt("level"));
            JSONObject skillLevels = captainRecord.getJSONObject("skills");
            for (String skillId : keys(skillLevels)) {
                officer.skill(skillId, (float) skillLevels.getDouble(skillId));
            }
            captain = withOfficerStats(officer.build());
        }
        return fleetMember(memberId, hullSpec, variantBuilder.build(), captain, shipRecord.getBoolean("flagship"));
    }

    private static String[] strings(JSONArray values) throws JSONException {
        String[] strings = new String[values.length()];
        for (int index = 0; index < values.length(); index++) {
            strings[index] = values.getString(index);
        }
        return strings;
    }

    private static Set<String> keys(JSONObject object) {
        Set<String> keys = new TreeSet<>();
        Iterator<?> iterator = object.keys();
        while (iterator.hasNext()) {
            keys.add(String.valueOf(iterator.next()));
        }
        return keys;
    }

    public Map<String, Float> weaponFocus(String factionId, String hullId) {
        VanillaCombatData.HullRow row = data.hull(hullId);
        Map<String, Float> weightsByTag = new TreeMap<>();
        for (Map<String, Float> source : NpcFocus.of(factionId, row == null ? null : row.systemId(), row == null ? null : row.defenseId())) {
            source.forEach((tag, weight) -> weightsByTag.merge(tag, weight, (first, second) -> first * second));
        }
        return weightsByTag;
    }

    private static int splashRolls(CampaignFleetAPI fleet, String factionId, NpcBuildQuality quality, float fleetQuality, List<FleetMemberAPI> members) {
        NpcSplashRates.Rate rate = NpcSplashRates.of(new NpcSplashRates.FleetToSplash(factionId, null,
                NpcElitePlanRecord.planIdOf(fleet.getMemoryWithoutUpdate()), false, quality, fleetQuality, null));
        float shipChance = NpcSplashRates.scaledByLoadedWeapons(rate.shipChance(), NpcSplashPool.eligibleCount());
        int rolls = 0;
        for (FleetMemberAPI member : members) {
            if (NpcFleetSeeds.shipRandom(fleet, member, SPLASH_PURPOSE).nextFloat() < shipChance) {
                rolls++;
            }
        }
        return rolls;
    }

    private void serveNodeCount(Integer nodeCount) {
        servedNodeCount = nodeCount;
        game.luna().set(ShipLevelConfig.MAX_LEVEL_FIELD_ID, nodeCount == null ? defaultMaxLevel : Math.max(defaultMaxLevel, nodeCount));
        game.luna().set(ShipLevelConfig.MAX_ALLOCATED_NODES_FIELD_ID,
                nodeCount == null ? defaultMaxAllocatedNodes : Math.max(defaultMaxAllocatedNodes, nodeCount + 1));
    }

    private static String fitOf(ShipVariantAPI variant) {
        StringBuilder fit = new StringBuilder();
        for (String slotId : new TreeSet<>(variant.getFittedWeaponSlots())) {
            fit.append(slotId).append('=').append(variant.getWeaponId(slotId)).append(' ');
        }
        fit.append("| ").append(String.join(" ", new TreeSet<>(variant.getHullMods())));
        fit.append(" | ").append(String.join(" ", variant.getFittedWings()));
        fit.append(" | ").append(variant.getNumFluxVents()).append('v').append(variant.getNumFluxCapacitors()).append('c');
        return fit.toString();
    }

    private List<PaperWeapon> moduleWeapons(FleetMemberAPI member) {
        ShipVariantAPI variant = member.getVariant();
        List<PaperWeapon> weapons = new ArrayList<>();
        for (String moduleSlotId : variant.getModuleSlots() == null ? List.<String>of() : variant.getModuleSlots()) {
            ShipVariantAPI moduleVariant = variant.getModuleVariant(moduleSlotId);
            for (WeaponSpecAPI weaponSpec : moduleVariant == null ? List.<WeaponSpecAPI>of() : NpcArmamentRules.fittedWeapons(moduleVariant)) {
                PaperWeapon weapon = sheet.probeWeapon(weaponSpec.getWeaponId(), member.getStats());
                if (weapon != null) {
                    weapons.add(weapon);
                }
            }
        }
        return weapons;
    }

    private static Map<String, String> weaponIdsBySlot(ShipVariantAPI variant) {
        Map<String, String> weaponIdsBySlot = new TreeMap<>();
        for (String slotId : variant.getFittedWeaponSlots()) {
            String weaponId = variant.getWeaponId(slotId);
            if (weaponId != null) {
                weaponIdsBySlot.put(slotId, weaponId);
            }
        }
        return weaponIdsBySlot;
    }

    private List<String> fittedWeaponIds(FleetMemberAPI member) {
        ShipVariantAPI variant = member.getVariant();
        Collection<String> builtInWeaponIds = data.hull(member.getHullId()) == null ? Set.of() : data.hull(member.getHullId()).builtInWeapons().values();
        List<String> weaponIds = new ArrayList<>();
        for (String slotId : new TreeSet<>(variant.getFittedWeaponSlots())) {
            String weaponId = variant.getWeaponId(slotId);
            if (weaponId != null && !builtInWeaponIds.contains(weaponId)) {
                weaponIds.add(weaponId);
            }
        }
        return weaponIds;
    }

    private static SpeedFacts speedFactsOf(FleetMemberAPI member) {
        PersonAPI captain = member.getCaptain();
        boolean officerless = captain == null || captain.isDefault();
        return new SpeedFacts(NpcFastHulls.baseMaxSpeed(member.getHullSpec()), NpcFastHulls.fast(member.getHullSpec()),
                officerless ? member.getPersonalityOverride() : null);
    }

    private static String repairKind(NpcAuditRepair repair) {
        return repair.kind() == NpcAuditRepair.Kind.WEAPONS ? "weapons for " + repair.value() : repair.kind().name().toLowerCase(Locale.ROOT);
    }

    private static Set<String> kindredWeaponIds(CampaignFleetAPI fleet) {
        Set<String> kindredWeaponIds = new TreeSet<>();
        NpcSplashPool.forFaction(fleet.getFaction(), null).kindred().forEach(kindred -> kindredWeaponIds.add(kindred.weaponId()));
        return kindredWeaponIds;
    }

    public boolean fromMod(String weaponId) {
        VanillaCombatData.WeaponRow row = data.weapon(weaponId);
        return row != null && row.fromMod();
    }

    public String sourceModOf(String weaponId) {
        return fromMod(weaponId) ? data.weapon(weaponId).sourceModId() : null;
    }

    public boolean scripted(String weaponId) {
        VanillaCombatData.WeaponRow row = data.weapon(weaponId);
        return row != null && row.scripted();
    }

    public List<String> unrunBuiltInHullModNames(String hullId) {
        VanillaCombatData.HullRow hull = data.hull(hullId);
        if (hull == null) {
            return List.of();
        }
        List<String> hullModNames = new ArrayList<>();
        for (String hullModId : hull.builtInMods()) {
            VanillaCombatData.HullModRow row = data.hullMods().get(hullModId);
            HullModSpecAPI hullModSpec = game.settings().getHullModSpec(hullModId);
            if (row != null && !row.script().isEmpty() && (hullModSpec == null || hullModSpec.getEffect() == null)) {
                hullModNames.add(row.name().isEmpty() ? hullModId : row.name());
            }
        }
        return hullModNames;
    }

    public boolean nativeTo(String factionId, String weaponId) {
        return paletteByFaction.getOrDefault(factionId, Set.of()).contains(weaponId);
    }

    private boolean hasSplash(String factionId, FleetMemberAPI member) {
        ShipVariantAPI variant = member.getVariant();
        Set<String> palette = paletteByFaction.getOrDefault(factionId, Set.of());
        Collection<String> builtInWeaponIds = data.hull(member.getHullId()) == null ? Set.of() : data.hull(member.getHullId()).builtInWeapons().values();
        for (String slotId : variant.getFittedWeaponSlots()) {
            String weaponId = variant.getWeaponId(slotId);
            if (weaponId != null && !palette.contains(weaponId) && !builtInWeaponIds.contains(weaponId)) {
                return true;
            }
        }
        return false;
    }

    private static void markSettled(List<FleetMemberAPI> members, boolean fluxBalanceOff) {
        if (fluxBalanceOff) {
            members.forEach(member -> member.getVariant().addTag(NpcFluxBalance.SETTLED_TAG));
        }
    }

    private void serveSplashes(boolean on) {
        TestCsv.serve(game.settings(), NpcSplashRates.SOURCE_COLUMN, NpcSplashRates.DATA_PATH, on ? splashRates : new JSONArray());
        TestCsv.serve(game.settings(), "weapon", NpcSplashStops.DATA_PATH, on ? splashStops : new JSONArray());
        TestCsv.serve(game.settings(), NpcSplashStops.WING_COLUMN, NpcSplashStops.WING_DATA_PATH, on ? wingSplashStops : new JSONArray());
        TestCsv.serve(game.settings(), NpcAutomatedWings.WING_COLUMN, NpcAutomatedWings.DATA_PATH, automatedWingAllowList);
        TestCsv.serve(game.settings(), NpcOutlierWeapons.WEAPON_COLUMN, NpcOutlierWeapons.DATA_PATH, outlierAllowList);
        NpcSplashes.load();
    }

    private List<ComposedMember> compose(String factionId, long seed) {
        List<Candidate> candidates = candidatesByFaction.getOrDefault(factionId, List.of());
        List<Candidate> flagships = candidates.stream().filter(candidate -> FLAGSHIP_SIZES.contains(candidate.hull().spec().getHullSize())).toList();
        List<Candidate> others = candidates.stream().filter(candidate -> OTHER_SIZES.contains(candidate.hull().spec().getHullSize())).toList();
        if (flagships.isEmpty() || others.isEmpty()) {
            return List.of();
        }
        Random random = new Random(seed * 31L + factionId.hashCode());
        List<ComposedMember> composed = new ArrayList<>();
        composed.add(member(memberIdPrefix(factionId, seed), 0, flagships.get(random.nextInt(flagships.size())), true, random));
        int otherShips = MIN_OTHER_SHIPS + random.nextInt(MAX_OTHER_SHIPS - MIN_OTHER_SHIPS + 1);
        for (int index = 1; index <= otherShips; index++) {
            composed.add(member(memberIdPrefix(factionId, seed), index, others.get(random.nextInt(others.size())), false, random));
        }
        return composed;
    }

    private List<ComposedMember> withSlotMinimums(String factionId, long seed, String elitePlanId, List<ComposedMember> composed) {
        NpcBuildPlan buildPlan = NpcFleetPlan.planFor(elitePlanId);
        if (buildPlan == null || composed.isEmpty()) {
            return composed;
        }
        NpcBuildaroundFit.HullCheck hullCheck = buildaroundCheck(factionId);
        Map<String, List<Candidate>> candidatesByHull = new LinkedHashMap<>();
        candidatesByFaction.getOrDefault(factionId, List.of())
                .forEach(candidate -> candidatesByHull.computeIfAbsent(candidate.hull().hullId(), hullId -> new ArrayList<>()).add(candidate));
        List<NpcPlanSwaps.Offer> offers = new ArrayList<>();
        candidatesByHull.forEach((hullId, candidates) -> {
            ShipHullSpecAPI hullSpec = candidates.get(0).hull().spec();
            offers.add(new NpcPlanSwaps.Offer(hullId, NpcPlanHull.of(hullSpec), hullSpec.getSuppliesToRecover(),
                    buildaround -> hullCheck.meets(buildaround, hullSpec)));
        });
        List<FleetMemberAPI> members = composed.stream().map(ComposedMember::member).toList();
        Random random = Seeds.random(seed + "|plan minimums");
        List<NpcPlanSwaps.Swap> swaps = NpcPlanSwaps.swaps(buildPlan, NpcFleetPlan.rosterOf(members, hullCheck), offers,
                Set.of(members.get(0).getId()), random.nextLong());
        Map<String, Integer> indexByMemberId = new HashMap<>();
        for (int index = 0; index < members.size(); index++) {
            indexByMemberId.put(members.get(index).getId(), index);
        }
        List<ComposedMember> swapped = new ArrayList<>(composed);
        for (NpcPlanSwaps.Swap swap : swaps) {
            int index = indexByMemberId.get(swap.shipId());
            List<Candidate> candidates = candidatesByHull.get(swap.hullId());
            swapped.set(index, swappedIn(composed.get(index).member(), index, candidates.get(random.nextInt(candidates.size()))));
        }
        return swapped;
    }

    private ComposedMember swappedIn(FleetMemberAPI replaced, int index, Candidate candidate) {
        ShipVariantAPI variant = stockVariantOf(candidate);
        registerStockVariant(candidate, variant);
        PersonAPI captain = replaced.getCaptain() == null || replaced.getCaptain().isDefault() ? null : replaced.getCaptain();
        return new ComposedMember(fleetMember(replaced.getId(), candidate.hull().spec(), variant, captain, false), candidate.variantId() + "#" + index);
    }

    private List<ComposedMember> compose(String factionId, long seed, Roster roster) {
        Map<String, Candidate> candidatesByVariant = new HashMap<>();
        candidatesByFaction.getOrDefault(factionId, List.of()).forEach(candidate -> candidatesByVariant.put(candidate.variantId(), candidate));
        Random random = new Random(seed * 31L + factionId.hashCode());
        List<ComposedMember> composed = new ArrayList<>();
        for (RosterShip rosterShip : roster.ships()) {
            Candidate candidate = candidatesByVariant.get(rosterShip.variantId());
            if (candidate == null) {
                throw new IllegalArgumentException(factionId + " has no stock variant " + rosterShip.variantId());
            }
            int index = composed.size();
            composed.add(member(roster.memberIdPrefix(), index, candidate, index == 0, rosterShip.officered(), random));
        }
        return composed;
    }

    private static void followRoster(MemoryAPI fleetMemory, Roster roster, List<FleetMemberAPI> members) {
        if (roster.fleetType() != null) {
            fleetMemory.set(MemFlags.MEMORY_KEY_FLEET_TYPE, roster.fleetType());
        }
        for (int index = 0; index < members.size(); index++) {
            RosterShip rosterShip = roster.ships().get(index);
            if (rosterShip.slotId() != null) {
                NpcShipSlot.store(members.get(index).getVariant(), rosterShip.planId(), rosterShip.slotId(), null);
            }
        }
    }

    public List<StockShip> stockShips(String factionId) {
        return candidatesByFaction.getOrDefault(factionId, List.of()).stream()
                .map(candidate -> new StockShip(candidate.variantId(), candidate.hull().hullId(), candidate.hull().spec(),
                        data.hull(candidate.hull().hullId()).fleetPoints()))
                .toList();
    }

    public List<WeaponSpecAPI> palette(String factionId) {
        return new TreeSet<>(paletteByFaction.getOrDefault(factionId, Set.of())).stream().map(GameSpecs::weaponOrNull).filter(Objects::nonNull).toList();
    }

    public Set<String> knownWings(String factionId) {
        return knownWingsByFaction.getOrDefault(factionId, Set.of());
    }

    public NpcBuildaroundFit.HullCheck buildaroundCheck(String factionId) {
        List<WeaponSpecAPI> palette = palette(factionId);
        Set<String> knownWingIds = knownWings(factionId);
        return (buildaround, hullSpec) -> NpcBuildaroundFit.meets(buildaround, hullSpec, palette, knownWingIds);
    }

    public ShipHullSpecAPI hullSpec(String hullId) {
        return hullSpecsById.get(hullId);
    }

    private ShipHullSpecAPI hullSpecOrItsBase(String hullId) {
        ShipHullSpecAPI hullSpec = hullSpecsById.get(hullId);
        if (hullSpec == null && hullId.endsWith(D_HULL_SUFFIX)) {
            return hullSpecsById.get(hullId.substring(0, hullId.length() - D_HULL_SUFFIX.length()));
        }
        return hullSpec;
    }

    public Roster rosterOf(String factionId, long seed, int fleetPoints, String fleetType) {
        List<StockShip> stockShips = stockShips(factionId);
        List<StockShip> flagships = stockShips.stream().filter(stockShip -> FLAGSHIP_SIZES.contains(stockShip.hullSpec().getHullSize())).toList();
        Random random = new Random(seed * 31L + factionId.hashCode());
        List<RosterShip> rosterShips = new ArrayList<>();
        int remainingPoints = fleetPoints;
        List<StockShip> flagshipPool = flagships.isEmpty() ? stockShips : flagships;
        List<StockShip> affordableFlagships = flagshipPool.stream().filter(stockShip -> stockShip.fleetPoints() <= fleetPoints).toList();
        if (!flagshipPool.isEmpty()) {
            List<StockShip> picks = affordableFlagships.isEmpty() ? flagshipPool : affordableFlagships;
            StockShip flagship = picks.get(random.nextInt(picks.size()));
            rosterShips.add(RosterShip.of(flagship.variantId(), true));
            remainingPoints -= flagship.fleetPoints();
        }
        while (rosterShips.size() < MAX_ROSTER_SHIPS) {
            int budget = remainingPoints;
            List<StockShip> affordable = stockShips.stream().filter(stockShip -> stockShip.fleetPoints() > 0 && stockShip.fleetPoints() <= budget).toList();
            if (affordable.isEmpty()) {
                break;
            }
            StockShip picked = affordable.get(random.nextInt(affordable.size()));
            rosterShips.add(RosterShip.of(picked.variantId(), rosterShips.size() % 2 == 1));
            remainingPoints -= picked.fleetPoints();
        }
        return new Roster(rosterShips, fleetType, memberIdPrefix(factionId, seed));
    }

    private static String memberIdPrefix(String factionId, long seed) {
        return factionId + "_" + seed;
    }

    private ComposedMember member(String memberIdPrefix, int index, Candidate candidate, boolean flagship, Random random) {
        return member(memberIdPrefix, index, candidate, flagship, flagship || index % 2 == 1, random);
    }

    private ComposedMember member(String memberIdPrefix, int index, Candidate candidate, boolean flagship, boolean officered, Random random) {
        ShipVariantAPI variant = stockVariantOf(candidate);
        registerStockVariant(candidate, variant);
        String memberId = memberIdPrefix + "_" + index;
        PersonAPI captain = officered ? officer(memberId, random) : null;
        return new ComposedMember(fleetMember(memberId, candidate.hull().spec(), variant, captain, flagship), candidate.variantId() + "#" + index);
    }

    public void registerAllStockVariants() {
        candidatesByFaction.values().forEach(candidates -> candidates.forEach(candidate -> registerStockVariant(candidate, stockVariantOf(candidate))));
    }

    private void registerStockVariant(Candidate candidate, ShipVariantAPI variant) {
        if (registeredStockVariantIds.add(candidate.variantId())) {
            ShipVariantAPI stockVariant = variant.clone();
            when(stockVariant.isStockVariant()).thenReturn(true);
            game.variants(stockVariant);
            sharedSpecs.add(stockVariant);
        }
    }

    private ShipVariantAPI stockVariantOf(Candidate candidate) {
        VanillaCombatData.VariantExtras extras = data.extras(candidate.variantId());
        TestVariant variantBuilder = TestVariant.variant().hullVariantId(candidate.variantId()).hullSpec(candidate.hull().spec())
                .flux(candidate.stock().vents(), candidate.stock().capacitors()).mods(extras.hullMods().toArray(String[]::new))
                .permaMods(extras.permaMods().toArray(String[]::new)).wings(extras.wings().toArray(String[]::new));
        candidate.stock().weaponIdsBySlot().forEach((slotId, weaponId) -> {
            WeaponSpecAPI spec = game.settings().getWeaponSpec(weaponId);
            if (spec != null && candidate.hull().spec().getWeaponSlotAPI(slotId) != null) {
                variantBuilder.weapon(slotId, spec);
            }
        });
        candidate.modulesBySlot().forEach((slotId, module) -> variantBuilder.module(slotId, stockVariantOf(module)));
        ShipVariantAPI variant = variantBuilder.build();
        when(variant.isStockVariant()).thenReturn(true);
        return variant;
    }

    private FleetMemberAPI fleetMember(String memberId, ShipHullSpecAPI hullSpec, ShipVariantAPI variant, PersonAPI captain, boolean flagship) {
        AtomicReference<MutableShipStatsAPI> currentStats = new AtomicReference<>(TestStats.unrecorded());
        MutableShipStatsAPI stats = mock(MutableShipStatsAPI.class,
                withSettings().stubOnly().defaultAnswer(call -> call.getMethod().invoke(currentStats.get(), call.getArguments())));
        TestMember builder = TestMember.member(memberId).shipName("ISS " + memberId).hullSize(hullSpec.getHullSize()).hullSpec(hullSpec)
                .variant(variant).stats(stats);
        if (captain != null) {
            builder.captain(captain);
        }
        FleetMemberAPI member = flagship ? builder.flagship().build() : builder.build();
        PaperStatSheet.Options liveOptions = new PaperStatSheet.Options(true, null);
        doAnswer(call -> {
            currentStats.set(sheet.stats(member, liveOptions));
            return null;
        }).when(member).updateStats();
        member.updateStats();
        return member;
    }

    private static PersonAPI officer(String memberId, Random random) {
        List<String> pool = new ArrayList<>(NpcOfficerSkills.MANAGED_SKILL_IDS);
        TestPerson officer = TestPerson.officer().id("officer_" + memberId).level(OFFICER_LEVEL);
        for (int skill = 0; skill < OFFICER_LEVEL; skill++) {
            officer.skill(pool.remove(random.nextInt(pool.size())), skill == 0 ? ELITE_SKILL_LEVEL : PLAIN_SKILL_LEVEL);
        }
        return withOfficerStats(officer.build());
    }

    private static PersonAPI withOfficerStats(PersonAPI person) {
        MutableCharacterStatsAPI officerStats = person.getStats();
        StatBonus maxVents = new StatBonus();
        StatBonus maxCapacitors = new StatBonus();
        when(officerStats.getMaxVentsBonus()).thenReturn(maxVents);
        when(officerStats.getMaxCapacitorsBonus()).thenReturn(maxCapacitors);
        return person;
    }

    private CampaignFleetAPI fleet(String factionId, long seed, List<FleetMemberAPI> members) {
        CampaignFleetAPI fleet = TestFleet.of(members.toArray(FleetMemberAPI[]::new));
        String fleetId = factionId + "_" + seed;
        when(fleet.getId()).thenReturn(fleetId);
        when(fleet.getFaction().getId()).thenReturn(factionId);
        when(fleet.getFaction().getKnownWeapons()).thenReturn(paletteByFaction.getOrDefault(factionId, Set.of()));
        when(fleet.getFaction().getKnownShips()).thenReturn(knownHullsByFaction.getOrDefault(factionId, Set.of()));
        when(fleet.getFaction().isShipKnownAt(anyString(), any())).thenReturn(true);
        Set<String> knownHullMods = knownHullModsByFaction.getOrDefault(factionId, Set.of());
        when(fleet.getFaction().getKnownHullMods()).thenAnswer(call -> new LinkedHashSet<>(knownHullMods));
        when(fleet.getFaction().knowsHullMod(anyString())).thenAnswer(call -> knownHullMods.contains(call.<String>getArgument(0)));
        when(fleet.getFaction().isWeaponKnownAt(anyString(), any())).thenReturn(true);
        Set<String> knownWings = knownWingsByFaction.getOrDefault(factionId, Set.of());
        when(fleet.getFaction().getKnownFighters()).thenAnswer(call -> new LinkedHashSet<>(knownWings));
        when(fleet.getFaction().isFighterKnownAt(anyString(), any())).thenAnswer(call -> knownWings.contains(call.<String>getArgument(0)));
        FactionDoctrineAPI doctrine = mock(FactionDoctrineAPI.class);
        when(doctrine.getAggression()).thenReturn(aggressionByFaction.getOrDefault(factionId, NpcPersonalities.STEADY_AGGRESSION));
        when(fleet.getFaction().getDoctrine()).thenReturn(doctrine);
        when(fleet.getFlagship()).thenReturn(members.get(0));
        PersonAPI commander = members.get(0).getCaptain();
        when(fleet.getCommander()).thenReturn(commander);
        fleet.getMemoryWithoutUpdate().set(NpcElitePlanRecord.SEED_MEMORY_KEY, fleetId);
        NpcFleetRules.fixLevel(fleet, servedNodeCount != null ? servedNodeCount : LEVEL_BY_CATEGORY.get(NpcFleetRules.categoryOf(fleet)));
        return fleet;
    }

    private static DefaultFleetInflaterParams params(long seed) {
        DefaultFleetInflaterParams params = new DefaultFleetInflaterParams();
        params.seed = seed;
        params.quality = 2f;
        params.persistent = true;
        return params;
    }

    public Map<String, Integer> candidateCounts() {
        Map<String, Integer> counts = new LinkedHashMap<>();
        candidatesByFaction.forEach((factionId, candidates) -> counts.put(factionId, candidates.size()));
        return counts;
    }

    @Override
    public void close() {
        game.close();
    }
}
