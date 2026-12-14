package exiledsector.effects;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FactionDoctrineAPI;
import com.fs.starfarer.api.campaign.listeners.ListenerManagerAPI;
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
import com.fs.starfarer.api.loading.HullModSpecAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.ExiledSector;
import exiledsector.ProjectFiles;
import exiledsector.TestCsv;
import exiledsector.npc.combat.PaperShip;
import exiledsector.skills.npc.audit.NpcFleetAuditReport;
import exiledsector.skills.npc.audit.NpcFleetAudits;
import exiledsector.skills.npc.build.NpcCohesionData;
import exiledsector.skills.npc.build.RealSkillData;
import exiledsector.skills.npc.combat.PaperStatSheet;
import exiledsector.skills.npc.combat.VanillaCombatData;
import exiledsector.skills.npc.combat.VanillaHullModEffects;
import exiledsector.skills.npc.elite.NpcEliteAuraTable;
import exiledsector.skills.npc.elite.TestEliteAuras;
import exiledsector.skills.npc.faction.TestFactionVolumes;
import exiledsector.skills.npc.flux.NpcFluxBalance;
import exiledsector.skills.npc.inflate.NpcFleetInflater;
import exiledsector.skills.npc.inflate.VanillaShipData;
import exiledsector.skills.npc.level.NpcBuildQuality;
import exiledsector.skills.npc.level.NpcLevelCategory;
import exiledsector.skills.npc.level.NpcTreeConfig;
import exiledsector.skills.npc.level.TestLevelCaps;
import exiledsector.skills.npc.officer.NpcOfficerSkills;
import exiledsector.skills.npc.scoring.NpcFocus;
import exiledsector.skills.npc.splash.NpcSplashRates;
import exiledsector.skills.npc.splash.NpcSplashStops;
import exiledsector.skills.npc.splash.NpcSplashes;
import exiledsector.skills.npc.theme.NpcFleetThemeRecord;
import exiledsector.skills.npc.weapon.VanillaWeaponData;
import exiledsector.skills.progression.ShipLevelConfig;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestPerson;
import exiledsector.testkit.TestStats;
import exiledsector.testkit.TestVariant;
import org.json.JSONArray;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.atomic.AtomicReference;

import static org.mockito.ArgumentMatchers.any;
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
        OFFICER_REPICK
    }

    public record Build(NpcBuildQuality quality, Set<Part> partsOff, Integer nodeCount) {

        public static Build of(NpcBuildQuality quality) {
            return new Build(quality, EnumSet.noneOf(Part.class), null);
        }

        public Build without(Part part) {
            Set<Part> off = EnumSet.noneOf(Part.class);
            off.addAll(partsOff);
            off.add(part);
            return new Build(quality, off, nodeCount);
        }

        public Build withNodes(int nodes) {
            return new Build(quality, partsOff, nodes);
        }
    }

    public record PipelineFleet(List<PaperShip> ships, Map<String, String> fitsByShip, int auditRepairs, int splashRolls, int splashedShips) {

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

    private record Candidate(String variantId, VanillaShipData.Hull hull, VanillaShipData.StockVariant stock) {
    }

    private record ComposedMember(FleetMemberAPI member, String name) {
    }

    private static final int MIN_OTHER_SHIPS = 3;
    private static final int MAX_OTHER_SHIPS = 6;
    private static final int MIN_MOUNTED_WEAPONS = 2;
    private static final int OFFICER_LEVEL = 5;
    private static final float ELITE_SKILL_LEVEL = 2f;
    private static final float PLAIN_SKILL_LEVEL = 1f;
    private static final int PLAYER_LEVEL = 15;
    private static final int FIXED_MIN_PERCENT = 100;
    private static final int MAX_LEVELLING_PASSES = 200;
    private static final String SPLASH_PURPOSE = "splash";
    private static final Set<HullSize> FLAGSHIP_SIZES = EnumSet.of(HullSize.CRUISER, HullSize.CAPITAL_SHIP);
    private static final Set<HullSize> OTHER_SIZES = EnumSet.of(HullSize.FRIGATE, HullSize.DESTROYER, HullSize.CRUISER);
    private static final Set<String> SKIPPED_HINTS = Set.of("CIVILIAN", "STATION", "MODULE", "SHIP_WITH_MODULES", "HIDE_IN_CODEX", "UNBOARDABLE");
    private static final List<String> SKIPPED_HULL_MOD_IDS = List.of(SkillTreeHullMod.ID);

    private final TestGame game;
    private final VanillaCombatData data;
    private final PaperStatSheet sheet;
    private final Map<String, List<Candidate>> candidatesByFaction = new TreeMap<>();
    private final Map<String, Set<String>> paletteByFaction = new TreeMap<>();
    private final List<Object> sharedSpecs = new ArrayList<>();
    private final Map<String, ShipHullSpecAPI> hullSpecsById = new HashMap<>();
    private final Set<String> registeredStockVariantIds = new HashSet<>();
    private final Map<NpcLevelCategory, Integer> defaultCaps = new EnumMap<>(NpcLevelCategory.class);
    private int defaultMaxLevel;
    private int defaultMaxAllocatedNodes;
    private final JSONArray splashRates;
    private final JSONArray splashStops;

    private NpcPaperFleets(TestGame game, VanillaCombatData data, PaperStatSheet sheet, JSONArray splashRates, JSONArray splashStops) {
        this.game = game;
        this.data = data;
        this.sheet = sheet;
        this.splashRates = splashRates;
        this.splashStops = splashStops;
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
        TestLevelCaps.load(game.settings(), ProjectFiles.csvRows(ExiledSector.configPath("npc_levels.csv")));
        TestFactionVolumes.load(game.settings(), NpcCohesionData.rows("data/config/exiledSector/npc_faction_volumes.csv"));
        TestCsv.serve(game.settings(), NpcEliteAuraTable.SOURCE_COLUMN, NpcEliteAuraTable.DATA_PATH, NpcCohesionData.rows(NpcEliteAuraTable.DATA_PATH));
        NpcEliteAuraTable.load();
        TestEliteAuras.register();
        when(game.settings().getFloat("qualityPerDMod")).thenReturn(0.25f);
        when(game.settings().createEmptyVariant(anyString(), any()))
                .thenAnswer(call -> TestVariant.variant().hullSpec(call.getArgument(1)).hullVariantId(call.getArgument(0)).build());
        when(game.sector().getListenerManager()).thenReturn(mock(ListenerManagerAPI.class));
        MutableCharacterStatsAPI playerStats = mock(MutableCharacterStatsAPI.class);
        when(playerStats.getLevel()).thenReturn(PLAYER_LEVEL);
        when(game.sector().getPlayerStats()).thenReturn(playerStats);
        when(game.sector().getSeedString()).thenReturn("PAPER-COMBAT");
        game.luna().set(NpcTreeConfig.OTHER_SHIP_CHANCE_FIELD_ID, 100);
        game.luna().set(NpcTreeConfig.LEVEL_MODE_FIELD_ID, NpcTreeConfig.FIXED_RANGE);
        game.luna().set(NpcTreeConfig.FIXED_MIN_PERCENT_FIELD_ID, FIXED_MIN_PERCENT);
        VanillaCombatData data = VanillaCombatData.load();
        VanillaHullModEffects hullModEffects = VanillaHullModEffects.load(data);
        installHullMods(game, data, hullModEffects);
        NpcPaperFleets fleets = new NpcPaperFleets(game, data, new PaperStatSheet(data, hullModEffects),
                NpcCohesionData.rows(NpcSplashRates.DATA_PATH), NpcCohesionData.rows(NpcSplashStops.DATA_PATH));
        fleets.findCandidates(weapons, autofitWeaponIds);
        fleets.sharedSpecs.addAll(weapons.specs());
        when(game.settings().getHullSpec(anyString())).thenAnswer(call -> fleets.hullSpecsById.get(call.<String>getArgument(0)));
        for (NpcLevelCategory category : NpcLevelCategory.values()) {
            fleets.defaultCaps.put(category, category.settingCap());
        }
        fleets.defaultMaxLevel = ShipLevelConfig.maxLevel();
        fleets.defaultMaxAllocatedNodes = ShipLevelConfig.maxAllocatedNodes();
        return fleets;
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
            if (hullModEffects.effect(row.id()) != null) {
                when(spec.getEffect()).thenReturn(hullModEffects.effect(row.id()));
            }
        }
    }

    private void findCandidates(VanillaWeaponData weapons, Set<String> autofitWeaponIds) throws Exception {
        VanillaShipData ships = VanillaShipData.load();
        Set<String> skippedHullIds = new LinkedHashSet<>();
        for (Map<String, String> row : VanillaWeaponData.csvRows(VanillaCombatData.DATA_FOLDER.resolve("hulls/ship_data.csv"))) {
            if (VanillaWeaponData.listEntries(row.getOrDefault("hints", "")).stream().anyMatch(hint -> SKIPPED_HINTS.contains(hint.trim()))) {
                skippedHullIds.add(row.getOrDefault("id", "").trim());
            }
        }
        List<Candidate> candidates = new ArrayList<>();
        for (VanillaShipData.StockVariant stock : ships.variants()) {
            VanillaShipData.Hull hull = ships.hullsById().get(stock.hullId());
            if (hull == null || skippedHullIds.contains(stock.hullId()) || data.hull(stock.hullId()) == null) {
                continue;
            }
            long mounted = stock.weaponIdsBySlot().entrySet().stream().filter(slotWeapon -> data.weapon(slotWeapon.getValue()) != null
                    && hull.spec().getWeaponSlotAPI(slotWeapon.getKey()) != null).count();
            HullSize size = hull.spec().getHullSize();
            if (mounted >= MIN_MOUNTED_WEAPONS && (FLAGSHIP_SIZES.contains(size) || OTHER_SIZES.contains(size))) {
                describeHull(hull.spec(), data.hull(stock.hullId()));
                sharedSpecs.add(hull.spec());
                hullSpecsById.put(hull.hullId(), hull.spec());
                candidates.add(new Candidate(stock.variantId(), hull, stock));
            }
        }
        Map<String, Set<String>> knownHulls = ships.knownHullIdsByFaction();
        Map<String, Set<String>> knownWeapons = weapons.knownWeaponIdsByFaction();
        for (String factionId : FACTIONS) {
            Set<String> hulls = knownHulls.getOrDefault(factionId, Set.of());
            candidatesByFaction.put(factionId, candidates.stream().filter(candidate -> hulls.contains(candidate.hull().hullId())).toList());
            Set<String> palette = new LinkedHashSet<>(knownWeapons.getOrDefault(factionId, Set.of()));
            palette.retainAll(autofitWeaponIds);
            paletteByFaction.put(factionId, palette);
        }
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
        when(spec.isPhase()).thenReturn(shieldType == ShieldType.PHASE);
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
    }

    public Set<String> failedEffects() {
        return sheet.failedEffects();
    }

    public List<PaperShip> vanilla(String factionId, long seed) {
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
            ships.add(sheet.snapshot(entry.member(), entry.name(), new PaperStatSheet.Options(false, null)));
        }
        return ships;
    }

    public PipelineFleet pipeline(String factionId, long seed, Build build) {
        serveSplashes(!build.partsOff().contains(Part.SPLASHES));
        serveNodeCount(build.nodeCount());
        List<ComposedMember> composed = compose(factionId, seed);
        List<FleetMemberAPI> members = composed.stream().map(ComposedMember::member).toList();
        CampaignFleetAPI fleet = fleet(factionId, seed, members);
        fleet.getMemoryWithoutUpdate().set(NpcBuildQuality.MEMORY_KEY, build.quality().name());
        if (build.partsOff().contains(Part.AUDIT)) {
            fleet.getMemoryWithoutUpdate().set(NpcFleetAudits.MEMORY_KEY, new HashMap<String, String>());
        }
        boolean fluxBalanceOff = build.partsOff().contains(Part.FLUX_BALANCE);
        markSettled(members, fluxBalanceOff);
        Map<String, Map<String, Float>> startingSkills = new HashMap<>();
        members.forEach(member -> startingSkills.put(member.getId(), PaperStatSheet.captainSkills(member)));
        NpcFleetInflater inflater = new NpcFleetInflater(params(seed));
        when(fleet.getInflater()).thenReturn(inflater);
        inflater.inflate(fleet);
        when(fleet.isInflated()).thenReturn(true);
        markSettled(members, fluxBalanceOff);
        level(fleet);
        NpcFluxBalance.forgetPendingFits();
        List<PaperShip> ships = new ArrayList<>();
        boolean tree = !build.partsOff().contains(Part.TREE_AND_GRANTS);
        boolean keepStartingSkills = build.partsOff().contains(Part.OFFICER_REPICK);
        for (ComposedMember entry : composed) {
            Map<String, Float> skills = keepStartingSkills ? startingSkills.get(entry.member().getId()) : null;
            ships.add(sheet.snapshot(entry.member(), entry.name(), new PaperStatSheet.Options(tree, skills)));
        }
        Map<String, String> fitsByShip = new LinkedHashMap<>();
        int splashedShips = 0;
        for (ComposedMember entry : composed) {
            fitsByShip.put(entry.name(), fitOf(entry.member().getVariant()));
            if (hasSplash(factionId, entry.member())) {
                splashedShips++;
            }
        }
        int auditRepairs = NpcFleetAudits.repairsOf(fleet.getMemoryWithoutUpdate()).size();
        int splashRolls = splashRolls(fleet, factionId, build.quality(), inflater.getQuality(), members);
        forgetInvocations();
        return new PipelineFleet(ships, fitsByShip, auditRepairs, splashRolls, splashedShips);
    }

    private static int splashRolls(CampaignFleetAPI fleet, String factionId, NpcBuildQuality quality, float fleetQuality, List<FleetMemberAPI> members) {
        NpcSplashRates.Rate rate = NpcSplashRates.of(new NpcSplashRates.FleetToSplash(factionId, null,
                NpcFleetThemeRecord.themeIdOf(fleet.getMemoryWithoutUpdate()), false, quality, fleetQuality, null));
        int rolls = 0;
        for (FleetMemberAPI member : members) {
            if (NpcFleetLeveller.shipRandom(fleet, member, SPLASH_PURPOSE).nextFloat() < rate.shipChance()) {
                rolls++;
            }
        }
        return rolls;
    }

    private static void level(CampaignFleetAPI fleet) {
        NpcFleetLeveller.FleetLevelling levelling = new NpcFleetLeveller.FleetLevelling(fleet);
        for (int pass = 0; pass < MAX_LEVELLING_PASSES; pass++) {
            if (levelling.levelFittedMembers(() -> true, false)) {
                return;
            }
        }
        throw new IllegalStateException("fleet " + fleet.getId() + " did not finish levelling in " + MAX_LEVELLING_PASSES + " passes");
    }

    private void serveNodeCount(Integer nodeCount) {
        for (NpcLevelCategory category : NpcLevelCategory.values()) {
            game.luna().set(category.capFieldId(), nodeCount == null ? defaultCaps.get(category) : nodeCount);
        }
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
        composed.add(member(factionId, seed, 0, flagships.get(random.nextInt(flagships.size())), true, random));
        int otherShips = MIN_OTHER_SHIPS + random.nextInt(MAX_OTHER_SHIPS - MIN_OTHER_SHIPS + 1);
        for (int index = 1; index <= otherShips; index++) {
            composed.add(member(factionId, seed, index, others.get(random.nextInt(others.size())), false, random));
        }
        return composed;
    }

    private ComposedMember member(String factionId, long seed, int index, Candidate candidate, boolean flagship, Random random) {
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
        ShipVariantAPI variant = variantBuilder.build();
        when(variant.isStockVariant()).thenReturn(true);
        if (registeredStockVariantIds.add(candidate.variantId())) {
            ShipVariantAPI stockVariant = variant.clone();
            when(stockVariant.isStockVariant()).thenReturn(true);
            game.variants(stockVariant);
            sharedSpecs.add(stockVariant);
        }
        String memberId = factionId + "_" + seed + "_" + index;
        AtomicReference<MutableShipStatsAPI> currentStats = new AtomicReference<>(TestStats.unrecorded());
        MutableShipStatsAPI stats = mock(MutableShipStatsAPI.class,
                withSettings().stubOnly().defaultAnswer(call -> call.getMethod().invoke(currentStats.get(), call.getArguments())));
        TestMember builder = TestMember.member(memberId).shipName("ISS " + memberId).hullSize(candidate.hull().spec().getHullSize())
                .hullSpec(candidate.hull().spec()).variant(variant).stats(stats);
        if (flagship || index % 2 == 1) {
            builder.captain(officer(memberId, random));
        }
        FleetMemberAPI member = flagship ? builder.flagship().build() : builder.build();
        PaperStatSheet.Options liveOptions = new PaperStatSheet.Options(true, null);
        doAnswer(call -> {
            currentStats.set(sheet.stats(member, liveOptions));
            return null;
        }).when(member).updateStats();
        member.updateStats();
        return new ComposedMember(member, candidate.variantId() + "#" + index);
    }

    private static PersonAPI officer(String memberId, Random random) {
        List<String> pool = new ArrayList<>(NpcOfficerSkills.MANAGED_SKILL_IDS);
        TestPerson officer = TestPerson.officer().id("officer_" + memberId).level(OFFICER_LEVEL);
        for (int skill = 0; skill < OFFICER_LEVEL; skill++) {
            officer.skill(pool.remove(random.nextInt(pool.size())), skill == 0 ? ELITE_SKILL_LEVEL : PLAIN_SKILL_LEVEL);
        }
        PersonAPI person = officer.build();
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
        when(fleet.getFaction().getKnownHullMods()).thenReturn(new LinkedHashSet<>());
        when(fleet.getFaction().isWeaponKnownAt(anyString(), any())).thenReturn(true);
        FactionDoctrineAPI doctrine = mock(FactionDoctrineAPI.class);
        when(fleet.getFaction().getDoctrine()).thenReturn(doctrine);
        when(fleet.getFlagship()).thenReturn(members.get(0));
        PersonAPI commander = members.get(0).getCaptain();
        when(fleet.getCommander()).thenReturn(commander);
        fleet.getMemoryWithoutUpdate().set(NpcFleetThemeRecord.SEED_MEMORY_KEY, fleetId);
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
