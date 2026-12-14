package exiledsector.skills.npc.audit;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FactionDoctrineAPI;
import com.fs.starfarer.api.campaign.listeners.ListenerManagerAPI;
import com.fs.starfarer.api.combat.HullModEffect;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.fleets.DefaultFleetInflaterParams;
import com.fs.starfarer.api.impl.campaign.ids.Factions;
import com.fs.starfarer.api.impl.campaign.ids.FleetTypes;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;
import com.fs.starfarer.api.loading.HullModSpecAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.ProjectFiles;
import exiledsector.TestCsv;
import exiledsector.skills.npc.flux.NpcFluxBalance;
import exiledsector.skills.npc.inflate.NpcFleetInflater;
import exiledsector.skills.npc.inflate.VanillaShipData;
import exiledsector.skills.npc.level.NpcBuildQuality;
import exiledsector.skills.npc.role.NpcRoles;
import exiledsector.skills.npc.theme.NpcFleetTheme;
import exiledsector.skills.npc.theme.NpcFleetThemeRecord;
import exiledsector.skills.npc.theme.NpcFleetThemeRoll;
import exiledsector.skills.npc.theme.NpcFleetThemes;
import exiledsector.skills.npc.weapon.NpcAxisTags;
import exiledsector.skills.npc.weapon.NpcJobs;
import exiledsector.skills.npc.weapon.NpcWeaponOverrides;
import exiledsector.skills.npc.weapon.VanillaWeaponData;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestVariant;
import org.json.JSONException;
import org.mockito.Mockito;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public final class NpcFleetAuditReport {

    private static final List<String> FACTIONS = List.of(Factions.HEGEMONY, Factions.TRITACHYON, Factions.LUDDIC_CHURCH, Factions.DIKTAT,
            Factions.PERSEAN, Factions.INDEPENDENT, Factions.PIRATES);
    private static final int FLEETS_PER_FACTION = 20;
    private static final int MIN_OTHER_SHIPS = 3;
    private static final int MAX_OTHER_SHIPS = 7;
    private static final int MIN_MOUNTED_WEAPONS = 2;
    private static final Set<HullSize> FLAGSHIP_SIZES = EnumSet.of(HullSize.CRUISER, HullSize.CAPITAL_SHIP);
    private static final Set<HullSize> OTHER_SIZES = EnumSet.of(HullSize.FRIGATE, HullSize.DESTROYER, HullSize.CRUISER);
    private static final Set<String> SKIPPED_HINTS = Set.of("CIVILIAN", "STATION", "MODULE", "SHIP_WITH_MODULES", "HIDE_IN_CODEX", "UNBOARDABLE");
    private static final Path SHIP_DATA_FILE = VanillaWeaponData.GAME_DATA_FOLDER.resolve("hulls/ship_data.csv");
    private static final Pattern CATEGORY_TAG = Pattern.compile("([a-z_]+?)(\\d+)");
    private static final String THEMED_FLEET_TYPE = FleetTypes.PATROL_MEDIUM;
    private static final List<String> FLUX_HULL_MODS = List.of(HullMods.FLUX_COIL, HullMods.FLUX_DISTRIBUTOR);
    private static final int FLUX_HULL_MOD_COST = 10;

    private static final int MAX_STEPS = 20;

    private record Candidate(String variantId, HullSize hullSize, ShipVariantAPI stock) {
    }

    public record Result(String text, int keptRepairsWithoutImprovement, int checksBrokenByRepairs) {
    }

    private static final class Tally {
        int fleets;
        int repairedFleets;
        final Map<String, Integer> failingBefore = new LinkedHashMap<>();
        final Map<String, Integer> failingAfter = new LinkedHashMap<>();
        final Map<NpcAuditRepair.Kind, Integer> repairsByKind = new TreeMap<>();
        int attempts;
        int kept;
        int keptWithoutImprovement;
        int brokenChecks;
        float shieldPressureBefore;
        float shieldPressureAfter;
        float armourCrackingBefore;
        float armourCrackingAfter;
        int shieldGapsBefore;
        int armourGapsBefore;
        int shieldGapsAfter;
        int armourGapsAfter;

        Tally() {
            NpcFleetAuditor.checkIds().forEach(checkId -> {
                failingBefore.put(checkId, 0);
                failingAfter.put(checkId, 0);
            });
        }

        void add(NpcAuditedFleet before, NpcAuditedFleet after, List<NpcAuditRepair> repairs, NpcFleetAudit.Step step) {
            fleets++;
            repairedFleets += repairs.isEmpty() ? 0 : 1;
            List<String> failedBefore = NpcFleetAuditor.failedCheckIds(before);
            List<String> failedAfter = NpcFleetAuditor.failedCheckIds(after);
            failedBefore.forEach(checkId -> failingBefore.merge(checkId, 1, Integer::sum));
            failedAfter.forEach(checkId -> failingAfter.merge(checkId, 1, Integer::sum));
            repairs.forEach(repair -> repairsByKind.merge(repair.kind(), 1, Integer::sum));
            attempts += step.attempts();
            kept += step.kept();
            Map<String, Float> shortfallsBefore = NpcFleetAuditor.shortfalls(before);
            Map<String, Float> shortfallsAfter = NpcFleetAuditor.shortfalls(after);
            for (NpcAuditRepair repair : repairs) {
                String checkId = checkIdOf(repair);
                if (shortfallsAfter.get(checkId) >= shortfallsBefore.get(checkId) - NpcFleetAuditor.EPSILON) {
                    keptWithoutImprovement++;
                }
            }
            brokenChecks += (int) failedAfter.stream().filter(checkId -> !failedBefore.contains(checkId)).count();
            NpcDamageCoverageCheck.Coverage coverageBefore = NpcDamageCoverageCheck.coverageOf(before);
            NpcDamageCoverageCheck.Coverage coverageAfter = NpcDamageCoverageCheck.coverageOf(after);
            shieldPressureBefore += coverageBefore.shieldPressure();
            armourCrackingBefore += coverageBefore.armourCracking();
            shieldPressureAfter += coverageAfter.shieldPressure();
            armourCrackingAfter += coverageAfter.armourCracking();
            shieldGapsBefore += coverageBefore.shieldShortfall() > NpcFleetAuditor.EPSILON ? 1 : 0;
            armourGapsBefore += coverageBefore.armourShortfall() > NpcFleetAuditor.EPSILON ? 1 : 0;
            shieldGapsAfter += coverageAfter.shieldShortfall() > NpcFleetAuditor.EPSILON ? 1 : 0;
            armourGapsAfter += coverageAfter.armourShortfall() > NpcFleetAuditor.EPSILON ? 1 : 0;
        }

        private static String checkIdOf(NpcAuditRepair repair) {
            return switch (repair.kind()) {
                case WEAPONS -> repair.value();
                case JOB -> NpcPointDefenseCheck.ID;
                case ROLE -> NpcThemeRoleCheck.ID;
            };
        }

        void addAll(Tally other) {
            fleets += other.fleets;
            repairedFleets += other.repairedFleets;
            other.failingBefore.forEach((checkId, count) -> failingBefore.merge(checkId, count, Integer::sum));
            other.failingAfter.forEach((checkId, count) -> failingAfter.merge(checkId, count, Integer::sum));
            other.repairsByKind.forEach((kind, count) -> repairsByKind.merge(kind, count, Integer::sum));
            attempts += other.attempts;
            kept += other.kept;
            keptWithoutImprovement += other.keptWithoutImprovement;
            brokenChecks += other.brokenChecks;
            shieldPressureBefore += other.shieldPressureBefore;
            shieldPressureAfter += other.shieldPressureAfter;
            armourCrackingBefore += other.armourCrackingBefore;
            armourCrackingAfter += other.armourCrackingAfter;
            shieldGapsBefore += other.shieldGapsBefore;
            armourGapsBefore += other.armourGapsBefore;
            shieldGapsAfter += other.shieldGapsAfter;
            armourGapsAfter += other.armourGapsAfter;
        }
    }

    private NpcFleetAuditReport() {
    }

    public static Result report() throws IOException, JSONException {
        if (!VanillaWeaponData.available()) {
            return new Result("No vanilla game data at " + VanillaWeaponData.GAME_DATA_FOLDER + "\n", 0, 0);
        }
        try (TestGame game = TestGame.openInCampaign()) {
            return reportIn(game);
        }
    }

    private static Result reportIn(TestGame game) throws IOException, JSONException {
        VanillaWeaponData weapons = VanillaWeaponData.load();
        weapons.install(game);
        Set<String> autofitWeaponIds = giveAutofitCategories(weapons.specs());
        loadTables(game);
        when(game.settings().getFloat("qualityPerDMod")).thenReturn(0.25f);
        when(game.settings().createEmptyVariant(anyString(), any()))
                .thenAnswer(call -> TestVariant.variant().hullSpec(call.getArgument(1)).hullVariantId(call.getArgument(0)).build());
        ListenerManagerAPI listenerManager = mock(ListenerManagerAPI.class);
        when(game.sector().getListenerManager()).thenReturn(listenerManager);
        FLUX_HULL_MODS.forEach(hullModId -> fluxHullMod(game, hullModId));
        VanillaShipData ships = VanillaShipData.load();
        Map<String, Candidate> candidatesByVariant = candidates(game, ships);
        WeaponSpecAPI[] weaponSpecs = weapons.specs().toArray(WeaponSpecAPI[]::new);
        ShipVariantAPI[] stockVariants = candidatesByVariant.values().stream().map(Candidate::stock).toArray(ShipVariantAPI[]::new);
        Object[] hullMocks = hullMocks(candidatesByVariant.values());
        Map<String, Set<String>> knownHullIdsByFaction = ships.knownHullIdsByFaction();
        Map<String, Set<String>> knownWeaponIdsByFaction = weapons.knownWeaponIdsByFaction();

        Tally total = new Tally();
        StringBuilder byFaction = new StringBuilder();
        StringBuilder axisBreakdown = new StringBuilder(String.format(Locale.ROOT,
                "%nDamage coverage per axis: mean mount-weighted share over armed ships (PD-role weapons left out), and fleets short of %.2f%n"
                        + "%-16s %14s %14s %14s %14s%n", NpcDamageCoverageCheck.MIN_SHIELD_PRESSURE, "faction", "shield mean", "shield gaps",
                "armour mean", "armour gaps"));
        for (int factionIndex = 0; factionIndex < FACTIONS.size(); factionIndex++) {
            String factionId = FACTIONS.get(factionIndex);
            Set<String> knownHulls = knownHullIdsByFaction.getOrDefault(factionId, Set.of());
            List<Candidate> factionCandidates = candidatesByVariant.values().stream()
                    .filter(candidate -> knownHulls.contains(candidate.stock().getHullSpec().getHullId())).toList();
            Set<String> palette = new LinkedHashSet<>(knownWeaponIdsByFaction.getOrDefault(factionId, Set.of()));
            palette.retainAll(autofitWeaponIds);
            Tally tally = new Tally();
            for (int fleetIndex = 0; fleetIndex < FLEETS_PER_FACTION; fleetIndex++) {
                long seed = factionIndex * 1000L + fleetIndex + 1L;
                CampaignFleetAPI fleet = composedFleet(factionId, seed, factionCandidates, palette, fleetIndex % 2 == 0);
                if (fleet != null) {
                    auditInto(tally, fleet);
                }
                NpcFluxBalance.forgetPendingFits();
                Mockito.clearInvocations(weaponSpecs);
                Mockito.clearInvocations(stockVariants);
                Mockito.clearInvocations(hullMocks);
                Mockito.clearInvocations(game.settings(), game.sector());
            }
            byFaction.append(factionLine(factionId, tally));
            axisBreakdown.append(axisLine(factionId, tally));
            total.addAll(tally);
        }
        return new Result(header(total) + byFaction + axisBreakdown.append(axisLine("total", total)), total.keptWithoutImprovement,
                total.brokenChecks);
    }

    private static Object[] hullMocks(Collection<Candidate> candidates) {
        Set<Object> mocks = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Candidate candidate : candidates) {
            ShipHullSpecAPI hullSpec = candidate.stock().getHullSpec();
            mocks.add(hullSpec);
            mocks.addAll(hullSpec.getAllWeaponSlotsCopy());
        }
        return mocks.toArray();
    }

    private static String axisLine(String factionId, Tally tally) {
        float fleets = Math.max(1, tally.fleets);
        return String.format(Locale.ROOT, "%-16s %6.2f -> %4.2f %6d -> %-4d %6.2f -> %4.2f %6d -> %-4d%n", factionId,
                tally.shieldPressureBefore / fleets, tally.shieldPressureAfter / fleets, tally.shieldGapsBefore, tally.shieldGapsAfter,
                tally.armourCrackingBefore / fleets, tally.armourCrackingAfter / fleets, tally.armourGapsBefore, tally.armourGapsAfter);
    }

    private static void fluxHullMod(TestGame game, String hullModId) {
        HullModSpecAPI spec = game.hullMod(hullModId);
        when(spec.getCostFor(any())).thenReturn(FLUX_HULL_MOD_COST);
        HullModEffect effect = mock(HullModEffect.class);
        when(spec.getEffect()).thenReturn(effect);
    }

    private static void loadTables(TestGame game) throws IOException, JSONException {
        TestCsv.serve(game.settings(), "role", NpcRoles.DATA_PATH, ProjectFiles.csvRows(NpcRoles.DATA_PATH));
        TestCsv.serve(game.settings(), NpcJobs.JOB_COLUMN, NpcJobs.DATA_PATH, ProjectFiles.csvRows(NpcJobs.DATA_PATH));
        TestCsv.serve(game.settings(), NpcAxisTags.AXIS_COLUMN, NpcAxisTags.DATA_PATH, ProjectFiles.csvRows(NpcAxisTags.DATA_PATH));
        TestCsv.serve(game.settings(), NpcWeaponOverrides.WEAPON_COLUMN, NpcWeaponOverrides.DATA_PATH,
                ProjectFiles.csvRows(NpcWeaponOverrides.DATA_PATH));
        TestCsv.serve(game.settings(), NpcFleetThemes.THEME_COLUMN, NpcFleetThemes.DATA_PATH, ProjectFiles.csvRows(NpcFleetThemes.DATA_PATH));
        NpcRoles.load();
        NpcJobs.load();
        NpcAxisTags.load();
        NpcWeaponOverrides.load();
        NpcFleetThemes.load();
    }

    private static Set<String> giveAutofitCategories(List<WeaponSpecAPI> specs) {
        Set<String> autofitWeaponIds = new HashSet<>();
        for (WeaponSpecAPI spec : specs) {
            Map<String, Integer> priorityByCategory = new LinkedHashMap<>();
            for (String tag : spec.getTags()) {
                Matcher categoryTag = CATEGORY_TAG.matcher(tag);
                if (categoryTag.matches()) {
                    priorityByCategory.put(categoryTag.group(1), Integer.parseInt(categoryTag.group(2)));
                }
            }
            if (priorityByCategory.isEmpty()) {
                continue;
            }
            List<String> categories = priorityByCategory.entrySet().stream()
                    .sorted(Map.Entry.<String, Integer>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
                    .map(Map.Entry::getKey).toList();
            String primaryCategory = categories.get(0);
            when(spec.getAutofitCategory()).thenReturn(primaryCategory);
            when(spec.getAutofitCategoriesInPriorityOrder()).thenReturn(categories);
            autofitWeaponIds.add(spec.getWeaponId());
        }
        return autofitWeaponIds;
    }

    private static Map<String, Candidate> candidates(TestGame game, VanillaShipData ships) throws IOException {
        Set<String> skippedHullIds = new HashSet<>();
        for (Map<String, String> row : VanillaWeaponData.csvRows(SHIP_DATA_FILE)) {
            List<String> hints = VanillaWeaponData.listEntries(row.getOrDefault("hints", ""));
            if (hints.stream().anyMatch(hint -> SKIPPED_HINTS.contains(hint.trim().toUpperCase(Locale.ROOT)))) {
                skippedHullIds.add(row.getOrDefault("id", "").trim());
            }
        }
        Map<String, Candidate> candidatesByVariant = new TreeMap<>();
        List<ShipVariantAPI> stockVariants = new ArrayList<>();
        for (VanillaShipData.StockVariant stock : ships.variants()) {
            VanillaShipData.Hull hull = ships.hullsById().get(stock.hullId());
            HullSize hullSize = hull.spec().getHullSize();
            boolean combatHull = !skippedHullIds.contains(stock.hullId()) && (FLAGSHIP_SIZES.contains(hullSize) || OTHER_SIZES.contains(hullSize));
            TestVariant variant = TestVariant.variant().hullVariantId(stock.variantId()).hullSpec(hull.spec()).flux(stock.vents(), stock.capacitors());
            int mounted = 0;
            for (Map.Entry<String, String> slotWeapon : stock.weaponIdsBySlot().entrySet()) {
                WeaponSpecAPI spec = game.settings().getWeaponSpec(slotWeapon.getValue());
                if (spec != null && hull.spec().getWeaponSlotAPI(slotWeapon.getKey()) != null) {
                    variant.weapon(slotWeapon.getKey(), spec);
                    mounted++;
                }
            }
            ShipVariantAPI built = variant.build();
            when(built.isStockVariant()).thenReturn(true);
            stockVariants.add(built);
            if (combatHull && mounted >= MIN_MOUNTED_WEAPONS) {
                candidatesByVariant.put(stock.variantId(), new Candidate(stock.variantId(), hullSize, built));
            }
        }
        game.variants(stockVariants.toArray(ShipVariantAPI[]::new));
        return candidatesByVariant;
    }

    private static CampaignFleetAPI composedFleet(String factionId, long seed, List<Candidate> candidates, Set<String> palette, boolean themed) {
        Random random = new Random(seed);
        List<Candidate> flagships = candidates.stream().filter(candidate -> FLAGSHIP_SIZES.contains(candidate.hullSize())).toList();
        List<Candidate> others = candidates.stream().filter(candidate -> OTHER_SIZES.contains(candidate.hullSize())).toList();
        if (flagships.isEmpty() || others.isEmpty()) {
            return null;
        }
        List<FleetMemberAPI> members = new ArrayList<>();
        String fleetId = factionId + "_" + seed;
        members.add(member(fleetId, 0, flagships.get(random.nextInt(flagships.size())), true));
        int otherShips = MIN_OTHER_SHIPS + random.nextInt(MAX_OTHER_SHIPS - MIN_OTHER_SHIPS + 1);
        for (int memberIndex = 1; memberIndex <= otherShips; memberIndex++) {
            members.add(member(fleetId, memberIndex, others.get(random.nextInt(others.size())), false));
        }
        CampaignFleetAPI fleet = TestFleet.of(members.toArray(FleetMemberAPI[]::new));
        when(fleet.getId()).thenReturn(fleetId);
        when(fleet.getFaction().getId()).thenReturn(factionId);
        when(fleet.getFaction().getKnownWeapons()).thenReturn(palette);
        Set<String> noHullMods = new LinkedHashSet<>();
        when(fleet.getFaction().getKnownHullMods()).thenReturn(noHullMods);
        when(fleet.getFaction().isWeaponKnownAt(anyString(), any())).thenReturn(true);
        FactionDoctrineAPI doctrine = mock(FactionDoctrineAPI.class);
        when(fleet.getFaction().getDoctrine()).thenReturn(doctrine);
        if (themed) {
            NpcFleetTheme theme = NpcFleetThemeRoll.pick(factionId, THEMED_FLEET_TYPE, random);
            if (theme != null) {
                fleet.getMemoryWithoutUpdate().set(NpcFleetThemeRecord.THEME_MEMORY_KEY, theme.id());
            }
        }
        NpcFleetInflater inflater = new NpcFleetInflater(params(seed));
        when(fleet.getInflater()).thenReturn(inflater);
        inflater.inflate(fleet);
        when(fleet.isInflated()).thenReturn(true);
        return fleet;
    }

    private static FleetMemberAPI member(String fleetId, int memberIndex, Candidate candidate, boolean flagship) {
        TestMember member = TestMember.member(fleetId + "_" + memberIndex).shipName("ISS " + fleetId + " " + memberIndex)
                .hullSize(candidate.hullSize()).hullSpec(candidate.stock().getHullSpec()).variant(candidate.stock());
        return flagship ? member.flagship().build() : member.build();
    }

    private static DefaultFleetInflaterParams params(long seed) {
        DefaultFleetInflaterParams params = new DefaultFleetInflaterParams();
        params.seed = seed;
        params.quality = 2f;
        params.persistent = true;
        return params;
    }

    private static void auditInto(Tally tally, CampaignFleetAPI fleet) {
        NpcFleetInflater inflater = (NpcFleetInflater) fleet.getInflater();
        NpcAuditedFleet before = NpcFleetAudit.snapshot(fleet, inflater);
        NpcFleetAudit.Step step = null;
        for (int stepIndex = 0; stepIndex < MAX_STEPS && (step == null || !step.finished()); stepIndex++) {
            step = NpcFleetAudit.step(fleet, NpcBuildQuality.FACTION, true);
        }
        tally.add(before, NpcFleetAudit.snapshot(fleet, inflater), NpcFleetAudits.repairsOf(fleet.getMemoryWithoutUpdate()), step);
    }

    private static String header(Tally total) {
        StringBuilder text = new StringBuilder("NPC fleet audit: ").append(FLEETS_PER_FACTION)
                .append(" fleets per faction from vanilla stock hulls the faction knows, a cruiser or capital flagship and ")
                .append(MIN_OTHER_SHIPS).append("-").append(MAX_OTHER_SHIPS)
                .append(" other ships, fitted by our inflater from the faction's autofit palette, half of them themed. Weapons only: no trees, ")
                .append("hull mods or flux settling. Star Chart fleets and all-automated fleets are never audited, so none are sampled. ")
                .append("Fleets failing each check before and after repair (at most ").append(NpcFleetAudit.MAX_REPAIRS)
                .append(" kept repairs and ").append(NpcFleetAudit.MAX_ATTEMPTS).append(" attempts a fleet; a repair that does not improve its ")
                .append("check, or breaks a passing one, is undone).\n\n");
        text.append(String.format(Locale.ROOT, "%-18s %8s %8s%n", "check", "before", "after"));
        total.failingBefore.forEach((checkId, before) -> text.append(String.format(Locale.ROOT, "%-18s %8d %8d%n", checkId, before,
                total.failingAfter.get(checkId))));
        text.append(String.format(Locale.ROOT, "%nfleets %d, repaired %d, repairs attempted %d, kept %d %s%n", total.fleets, total.repairedFleets,
                total.attempts, total.kept, total.repairsByKind));
        text.append(String.format(Locale.ROOT, "kept repairs that did not improve their check %d, checks newly failing after repair %d%n%n",
                total.keptWithoutImprovement, total.brokenChecks));
        text.append(String.format(Locale.ROOT, "%-16s %6s %8s %11s  %s%n", "faction", "fleets", "repaired", "kept/tried",
                "failing before -> after per check"));
        return text.toString();
    }

    private static String factionLine(String factionId, Tally tally) {
        StringBuilder checks = new StringBuilder();
        tally.failingBefore.forEach((checkId, before) -> checks.append(checkId).append(' ').append(before).append("->")
                .append(tally.failingAfter.get(checkId)).append("  "));
        return String.format(Locale.ROOT, "%-16s %6d %8d %5d/%-5d  %s%n", factionId, tally.fleets, tally.repairedFleets, tally.kept, tally.attempts,
                checks.toString().trim());
    }
}
