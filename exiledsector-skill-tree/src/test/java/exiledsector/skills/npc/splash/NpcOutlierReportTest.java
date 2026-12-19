package exiledsector.skills.npc.splash;

import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.ProjectFiles;
import exiledsector.skills.npc.modpool.GameContent;
import exiledsector.skills.npc.modpool.ModPool;
import exiledsector.skills.npc.weapon.VanillaWeaponData;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class NpcOutlierReportTest {

    static final Path REPORT_FILE = Path.of("exiledsector-skill-tree/src/test/resources/npc/outlier_report.txt");
    private static final String RUN_PROPERTY = "exiledsector.outlierReport";
    private static final String KEPT_OUT_OF = "kept out of kindred weapons and splashes";

    private record FlaggedWeapon(String modId, WeaponSpecAPI spec, List<NpcOutlierWeapons.Flag> flags, boolean allowListed, boolean alreadyStopped,
                                 Set<String> nativeFactionIds) {
    }

    @Test
    void writesTheOutlierReport() throws Exception {
        assumeTrue(Boolean.getBoolean(RUN_PROPERTY), "runs only with -D" + RUN_PROPERTY + "=true");
        assumeTrue(ModPool.available(), "no vanilla game data or no mod folders");
        NpcOutlierWeapons.allowList().register(ProjectFiles.csvRows(NpcOutlierWeapons.DATA_PATH));
        ModPool pool = ModPool.scan();
        GameContent content = GameContent.withMods(pool.mods().stream().map(ModPool.PoolMod::source).toList());
        Map<String, String> modIdByWeapon = new HashMap<>();
        content.csvRows(VanillaWeaponData.WEAPON_DATA_PATH).forEach(row -> modIdByWeapon.put(row.get("id").trim(), GameContent.sourceOf(row)));
        GameContent.use(content);
        VanillaWeaponData data;
        Map<String, Set<String>> knownByFaction;
        try {
            data = VanillaWeaponData.load();
            knownByFaction = data.knownWeaponIdsByFaction();
        } finally {
            GameContent.use(GameContent.vanilla());
        }

        List<FlaggedWeapon> flagged = new ArrayList<>();
        Map<String, int[]> weaponsAndFlaggedByMod = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (WeaponSpecAPI spec : data.specs()) {
            String modId = modIdByWeapon.getOrDefault(spec.getWeaponId(), GameContent.VANILLA_SOURCE_ID);
            int[] counts = weaponsAndFlaggedByMod.computeIfAbsent(modId, key -> new int[2]);
            counts[0]++;
            List<NpcOutlierWeapons.Flag> flags = NpcOutlierWeapons.flagsOf(spec);
            if (flags.isEmpty()) {
                continue;
            }
            counts[1]++;
            Set<String> nativeFactionIds = new TreeSet<>();
            knownByFaction.forEach((factionId, known) -> {
                if (known.contains(spec.getWeaponId())) {
                    nativeFactionIds.add(factionId);
                }
            });
            flagged.add(new FlaggedWeapon(modId, spec, flags, NpcOutlierWeapons.allowListed(spec.getWeaponId()), NpcSplashStops.stops(spec),
                    nativeFactionIds));
        }
        flagged.sort(Comparator.comparing((FlaggedWeapon weapon) -> weapon.modId().toLowerCase(Locale.ROOT))
                .thenComparing(weapon -> weapon.spec().getWeaponId()));

        Path report = ProjectFiles.projectRoot().resolve(REPORT_FILE);
        Files.createDirectories(report.getParent());
        Files.writeString(report, text(pool, flagged, weaponsAndFlaggedByMod), StandardCharsets.UTF_8);
        assertTrue(flagged.stream().noneMatch(weapon -> weapon.modId().equals(GameContent.VANILLA_SOURCE_ID) && !weapon.alreadyStopped()),
                "a vanilla weapon that can splash is flagged");
    }

    private static String text(ModPool pool, List<FlaggedWeapon> flagged, Map<String, int[]> weaponsAndFlaggedByMod) {
        StringBuilder text = new StringBuilder("NPC outlier weapon report over " + pool.mods().size() + " mods from " + ModPool.MOD_FOLDERS
                + " (Superweapons Arsenal never loaded). A weapon is an outlier when its damage per OP (sustained damage per second for guns and"
                + " beams, a full magazine for missiles), range or burst (one shot or burst) is above " + NpcOutlierWeapons.OUTLIER_MULT
                + " times the highest vanilla weapon of its size that a vanilla faction fields, guns and missiles apart. Outliers are never adopted"
                + " as kindred weapons or splashed; factions that know them natively still field them. "
                + NpcOutlierWeapons.DATA_PATH + " releases weapons.\n\nVanilla highest per size\n");
        for (Map.Entry<String, Map<com.fs.starfarer.api.combat.WeaponAPI.WeaponSize, NpcOutlierWeapons.VanillaHighest>> table : Map.of(
                "gun", NpcOutlierWeapons.GUN_HIGHEST, "missile", NpcOutlierWeapons.MISSILE_HIGHEST).entrySet().stream()
                .sorted(Map.Entry.comparingByKey()).toList()) {
            new TreeMap<>(table.getValue()).forEach((size, highest) -> text.append(String.format(Locale.ROOT,
                    "  %-8s %-7s damage per OP %8.1f   range %6.0f   burst %7.0f%n", table.getKey(), size, highest.damagePerOp(), highest.range(),
                    highest.burst())));
        }
        Map<NpcOutlierWeapons.Stat, Integer> flagsByStat = new EnumMap<>(NpcOutlierWeapons.Stat.class);
        flagged.forEach(weapon -> weapon.flags().forEach(flag -> flagsByStat.merge(flag.stat(), 1, Integer::sum)));
        long keptOut = flagged.stream().filter(weapon -> !weapon.allowListed() && !weapon.alreadyStopped()).count();
        text.append(String.format(Locale.ROOT, "%nFlagged: %d weapons, %d kept out by the guard, %d already never splashed for other reasons,"
                        + " %d released by the allow list%n", flagged.size(), keptOut, flagged.stream().filter(FlaggedWeapon::alreadyStopped).count(),
                flagged.stream().filter(FlaggedWeapon::allowListed).count()));
        text.append("\nFlags per stat (a weapon can be flagged on more than one)\n");
        for (NpcOutlierWeapons.Stat stat : NpcOutlierWeapons.Stat.values()) {
            text.append(String.format(Locale.ROOT, "  %-14s %d%n", label(stat), flagsByStat.getOrDefault(stat, 0)));
        }
        text.append("\nFlagged weapons per mod (flagged / loaded)\n");
        weaponsAndFlaggedByMod.forEach((modId, counts) -> {
            if (counts[1] > 0) {
                text.append(String.format(Locale.ROOT, "  %-34s %4d / %d%n", modId, counts[1], counts[0]));
            }
        });
        text.append("\nFlagged weapons, by how far above the vanilla highest\n");
        List<FlaggedWeapon> byExcess = new ArrayList<>(flagged);
        byExcess.sort(Comparator.comparingDouble((FlaggedWeapon weapon) -> -worstExcess(weapon)));
        for (FlaggedWeapon weapon : byExcess) {
            List<String> flagTexts = weapon.flags().stream().map(flag -> String.format(Locale.ROOT, "%s %.0f (%.1fx)", label(flag.stat()), flag.value(),
                    flag.timesVanillaHighest())).toList();
            String fate = weapon.allowListed() ? "released by the allow list" : weapon.alreadyStopped() ? "already never splashed (stop tags, SYSTEM hint, zero rarity or the exclusion list)"
                    : KEPT_OUT_OF;
            String natives = weapon.nativeFactionIds().isEmpty() ? "known by no faction" : "fielded natively by " + String.join(", ",
                    weapon.nativeFactionIds());
            text.append(String.format(Locale.ROOT, "  %-28s %-34s %-6s %-8s %s; %s; %s%n", weapon.modId(),
                    weapon.spec().getWeaponName() + " (" + weapon.spec().getWeaponId() + ")", weapon.spec().getSize(),
                    NpcOutlierWeapons.isMissile(weapon.spec()) ? "missile" : "gun", String.join(", ", flagTexts), fate, natives));
        }
        return text.toString();
    }

    private static float worstExcess(FlaggedWeapon weapon) {
        return (float) weapon.flags().stream().mapToDouble(NpcOutlierWeapons.Flag::timesVanillaHighest).max().orElse(0d);
    }

    private static String label(NpcOutlierWeapons.Stat stat) {
        return stat.name().toLowerCase(Locale.ROOT).replace('_', ' ');
    }
}
