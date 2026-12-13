package exiledsector.skills.npc.weapon;

import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.ProjectFiles;
import exiledsector.TestCsv;
import exiledsector.testkit.TestGame;
import org.json.JSONArray;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.Comparator;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class VanillaWeaponReviewDumpTest {

    private static final float HIGH_SCORE = 0.75f;
    private static final float TOP_OF_RANGE = 0.85f;
    private static final float CLEAR_LEAD = 0.3f;
    private static final float TOLERANCE = 1e-5f;

    @RegisterExtension
    final TestGame game = new TestGame();
    private VanillaWeaponData vanilla;

    @BeforeEach
    void installVanillaWeapons() throws Exception {
        assumeTrue(VanillaWeaponData.available(), "No vanilla game data at " + VanillaWeaponData.GAME_DATA_FOLDER);
        vanilla = VanillaWeaponData.load();
        vanilla.install(game);
    }

    private void loadOverrides(JSONArray rows) {
        TestCsv.serve(game.settings(), NpcWeaponOverrides.WEAPON_COLUMN, NpcWeaponOverrides.DATA_PATH, rows);
        NpcWeaponOverrides.load();
    }

    private void loadShippedOverrides() throws Exception {
        loadOverrides(ProjectFiles.csvRows(NpcWeaponOverrides.DATA_PATH));
    }

    private static float score(String weaponId, NpcWeaponAxis axis) {
        return NpcWeaponProfiles.of(weaponId).score(axis);
    }

    @Test
    void printsTheVanillaReviewDump() throws Exception {
        loadShippedOverrides();
        Map<String, String> namesById = vanilla.specs().stream().collect(Collectors.toMap(WeaponSpecAPI::getWeaponId, WeaponSpecAPI::getWeaponName,
                (first, second) -> first));

        System.out.println("Vanilla review dump: weapon role profiles, each axis a percentile among pooled weapons of the same size");
        System.out.println(header());
        NpcWeaponProfiles.all().stream()
                .sorted(Comparator.comparing(NpcWeaponProfile::size).thenComparing(NpcWeaponProfile::family).thenComparing(NpcWeaponProfile::weaponId))
                .forEach(profile -> System.out.println(row(profile, namesById::get)));

        assertTrue(NpcWeaponProfiles.all().size() > 100, "profiled " + NpcWeaponProfiles.all().size() + " weapons");
    }

    @Test
    void planSamplesScoreTheirRoles() throws Exception {
        loadShippedOverrides();

        assertTrue(score("amblaster", NpcWeaponAxis.BURST) >= HIGH_SCORE, "amblaster: " + NpcWeaponProfiles.of("amblaster").scores());
        assertTrue(score("amblaster", NpcWeaponAxis.ARMOUR_CRACKING) >= HIGH_SCORE, "amblaster: " + NpcWeaponProfiles.of("amblaster").scores());
        assertTrue(score("harpoon", NpcWeaponAxis.ARMOUR_CRACKING) >= HIGH_SCORE, "harpoon: " + NpcWeaponProfiles.of("harpoon").scores());
        assertTrue(score("harpoon", NpcWeaponAxis.BURST) > score("lightneedler", NpcWeaponAxis.BURST), "harpoon: "
                + NpcWeaponProfiles.of("harpoon").scores());
        assertTrue(score("vulcan", NpcWeaponAxis.POINT_DEFENSE) > score("lightmg", NpcWeaponAxis.POINT_DEFENSE),
                "vulcan " + NpcWeaponProfiles.of("vulcan").scores() + " against light machine gun " + NpcWeaponProfiles.of("lightmg").scores());
        assertTrue(score("ioncannon", NpcWeaponAxis.DISABLE) >= score("hveldriver", NpcWeaponAxis.DISABLE) + CLEAR_LEAD);
        assertTrue(score("ioncannon", NpcWeaponAxis.DISABLE) >= score("mjolnir", NpcWeaponAxis.DISABLE) + CLEAR_LEAD);
    }

    @Test
    void missilesScoreNoGunReachSoAHarpoonFillsNoRangeGap() throws Exception {
        loadShippedOverrides();

        for (String missileId : new String[]{"harpoon", "harpoonpod", "sabot", "pilum", "reaper", "hammer", "atropos"}) {
            assertEquals(0f, score(missileId, NpcWeaponAxis.RANGE), missileId + ": " + NpcWeaponProfiles.of(missileId).scores());
        }
        assertTrue(score("heavymauler", NpcWeaponAxis.RANGE) > 0f, "heavymauler: " + NpcWeaponProfiles.of("heavymauler").scores());
    }

    @Test
    void submunitionsAndLinkedBarrelsCrackArmourByEachHit() throws Exception {
        loadShippedOverrides();

        assertTrue(score("sabot", NpcWeaponAxis.ARMOUR_CRACKING) < score("harpoon", NpcWeaponAxis.ARMOUR_CRACKING));
        assertTrue(score("annihilator", NpcWeaponAxis.ARMOUR_CRACKING) < score("harpoon", NpcWeaponAxis.ARMOUR_CRACKING));
        assertTrue(score("hurricane", NpcWeaponAxis.ARMOUR_CRACKING) < score("hellbore", NpcWeaponAxis.ARMOUR_CRACKING));
        for (String weaponId : new String[]{"annihilator", "sabot", "hydra", "hurricane"}) {
            assertTrue(score(weaponId, NpcWeaponAxis.BURST) > score(weaponId, NpcWeaponAxis.ARMOUR_CRACKING), weaponId + ": "
                    + NpcWeaponProfiles.of(weaponId).scores());
        }
    }

    @Test
    void gravitonShieldPressureFromStatsSitsAboveHighExplosiveAndEmpBeamsAndTheOverrideRaisesIt() throws Exception {
        loadOverrides(new JSONArray());
        float computed = score("gravitonbeam", NpcWeaponAxis.SHIELD_PRESSURE);
        System.out.println("Vanilla review dump: graviton shield pressure without overrides " + computed);
        assertTrue(computed > score("heavymauler", NpcWeaponAxis.SHIELD_PRESSURE), "graviton " + computed);
        assertTrue(computed > score("ionbeam", NpcWeaponAxis.SHIELD_PRESSURE), "graviton " + computed);
        assertTrue(computed < score("heavyneedler", NpcWeaponAxis.SHIELD_PRESSURE), "graviton " + computed);

        loadShippedOverrides();
        assertEquals(0.85f, score("gravitonbeam", NpcWeaponAxis.SHIELD_PRESSURE), TOLERANCE);
    }

    @Test
    void steadyGunsOutSustainBurstyOnes() throws Exception {
        loadShippedOverrides();

        assertTrue(score("hil", NpcWeaponAxis.SUSTAIN) > score("tachyonlance", NpcWeaponAxis.SUSTAIN));
        assertTrue(score("gravitonbeam", NpcWeaponAxis.SUSTAIN) > score("heavymauler", NpcWeaponAxis.SUSTAIN));
        assertTrue(score("vulcan", NpcWeaponAxis.SUSTAIN) > score("lightneedler", NpcWeaponAxis.SUSTAIN));
    }

    @Test
    void rangeIsGunReachAndTheLongestGunOfEachSizeTopsIt() throws Exception {
        loadShippedOverrides();

        for (WeaponSize size : WeaponSize.values()) {
            NpcWeaponProfile longestGun = NpcWeaponProfiles.all().stream()
                    .filter(profile -> profile.size() == size && !profile.missileLike() && pooled(profile.weaponId()))
                    .max(Comparator.comparing(profile -> game.settings().getWeaponSpec(profile.weaponId()).getMaxRange())).orElseThrow();
            assertTrue(longestGun.score(NpcWeaponAxis.RANGE) >= TOP_OF_RANGE, size + " longest gun " + longestGun.weaponId() + ": "
                    + longestGun.scores());
        }
        assertEquals(0f, score("harpoon", NpcWeaponAxis.RANGE));
        assertEquals(0f, score("pilum", NpcWeaponAxis.RANGE));
    }

    @Test
    void weaponsOnlyFightersFitAreFoundFromTheWingVariants() {
        Set<String> fighterOnly = NpcFighterOnlyWeapons.of(game.settings());

        assertTrue(fighterOnly.containsAll(Set.of("bomb", "annihilator_fighter", "swarmer_fighter")), "fighter-only: " + fighterOnly);
        assertTrue(fighterOnly.stream().noneMatch(Set.of("lightmg", "harpoon_single", "atropos_single", "pdlaser")::contains),
                "fighter-only: " + fighterOnly);
    }

    private boolean pooled(String weaponId) {
        return NpcWeaponProfiler.shapesPool(game.settings().getWeaponSpec(weaponId), NpcFighterOnlyWeapons.of(game.settings()));
    }

    private static String header() {
        StringBuilder header = new StringBuilder(String.format(Locale.ROOT, "%-46s %-7s %-16s", "weapon", "size", "family"));
        for (NpcWeaponAxis axis : NpcWeaponAxis.values()) {
            header.append(String.format(Locale.ROOT, " %8s", abbreviation(axis)));
        }
        return header.append("  flags").toString();
    }

    private String row(NpcWeaponProfile profile, Function<String, String> nameOf) {
        String label = nameOf.apply(profile.weaponId()) + " (" + profile.weaponId() + ")";
        StringBuilder row = new StringBuilder(String.format(Locale.ROOT, "%-46s %-7s %-16s", label, profile.size().name().toLowerCase(Locale.ROOT),
                profile.family().name().toLowerCase(Locale.ROOT)));
        for (NpcWeaponAxis axis : NpcWeaponAxis.values()) {
            row.append(String.format(Locale.ROOT, " %8.2f", profile.score(axis)));
        }
        row.append("  ").append(profile.missileLike() ? "missile-like " : "").append(profile.guided() ? "guided " : "")
                .append(profile.limitedAmmo() ? "limited-ammo " : "").append(pooled(profile.weaponId()) ? "" : "unpooled");
        return row.toString().stripTrailing();
    }

    private static String abbreviation(NpcWeaponAxis axis) {
        String id = axis.id();
        return id.length() <= 8 ? id : id.substring(0, 8);
    }
}
