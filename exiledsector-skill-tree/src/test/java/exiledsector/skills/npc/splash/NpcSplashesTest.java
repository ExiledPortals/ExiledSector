package exiledsector.skills.npc.splash;

import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.FactionSpecAPI;
import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.Seeds;
import exiledsector.TestCsv;
import exiledsector.skills.npc.weapon.NpcWeaponProfiles;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestVariant;
import exiledsector.testkit.TestWeaponSpec;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class NpcSplashesTest {

    private static final int SEEDS = 2000;
    private static final String LOW_TECH = "Low Tech";
    private static final String HIGH_TECH = "High Tech";
    private static final String EXCLUDED = "excludedslug";
    private static final long CAMPAIGN_START = 1000L;
    private static final long LATER = 5000L;
    private static final float OUTLIER_ORDNANCE_POINTS = 1f;
    private static final float OUTLIER_DPS = 300f;

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private final WeaponSpecAPI heavyAutocannon = kineticGun("heavyac", 14, 1);
    private final WeaponSpecAPI arbalest = kineticGun("arbalest", 12, 0);
    private final WeaponSpecAPI hellbore = TestWeaponSpec.weapon("hellbore").size(WeaponSize.MEDIUM).damageType(DamageType.HIGH_EXPLOSIVE)
            .range(700f).damagePerShot(750f).dps(300f).fluxPerDamage(1f).manufacturer(LOW_TECH).tags("he18").build();
    private final WeaponSpecAPI heavyMortar = TestWeaponSpec.weapon("heavymortar").size(WeaponSize.MEDIUM).damageType(DamageType.HIGH_EXPLOSIVE)
            .range(700f).damagePerShot(110f).dps(165f).fluxPerDamage(1f).manufacturer(LOW_TECH).tags("he11").build();
    private final WeaponSpecAPI pulseLaser = energyGun("pulselaser", 13, 1);
    private final WeaponSpecAPI heavyBlaster = energyGun("heavyblaster", 14, 2);
    private final WeaponSpecAPI kineticSlug = kineticGun("kineticslug", 13, 1);
    private final WeaponSpecAPI noDealerSlug = kineticGun("nodealerslug", 14, 1, "no_dealer", "no_sell");
    private final WeaponSpecAPI pulseCannon = energyGun("pulsecannon", 13, 2);
    private final WeaponSpecAPI hotterSlug = kineticGun("hotterslug", 16, 1);
    private final WeaponSpecAPI weakSlug = kineticGun("weakslug", 9, 1);
    private final WeaponSpecAPI shortSlug = kineticGun("shortslug", 13, 1, "SR");
    private final WeaponSpecAPI commonSlug = kineticGunBuilder("commonslug", 13, 1).manufacturer("Common").build();
    private final WeaponSpecAPI beamTaggedSlug = kineticGun("beamtaggedslug", 13, 1, "beam13");
    private final WeaponSpecAPI pointDefenseTaggedSlug = kineticGun("pdtaggedslug", 13, 1, "pd13");
    private final WeaponSpecAPI pointDefenseLaser = TestWeaponSpec.weapon("pdlaser").size(WeaponSize.SMALL).type(WeaponType.ENERGY)
            .damageType(DamageType.FRAGMENTATION).beam().range(400f).dps(100f).fluxPerDamage(0.5f).manufacturer(HIGH_TECH).hints(AIHints.PD)
            .tags("pd8", "beam8", "SR").build();
    private final WeaponSpecAPI pointDefenseBeam = TestWeaponSpec.weapon("pdbeam").size(WeaponSize.SMALL).type(WeaponType.ENERGY)
            .damageType(DamageType.FRAGMENTATION).beam().range(450f).dps(110f).fluxPerDamage(0.5f).tier(1).manufacturer(HIGH_TECH).hints(AIHints.PD)
            .tags("pd7", "beam7", "SR").build();
    private final WeaponSpecAPI strikeBeam = TestWeaponSpec.weapon("strikebeam").size(WeaponSize.SMALL).type(WeaponType.ENERGY)
            .damageType(DamageType.ENERGY).beam().range(500f).dps(120f).fluxPerDamage(0.6f).tier(1).manufacturer(HIGH_TECH).tags("beam8").build();
    private final WeaponSpecAPI guidedMissile = missile("guidedmissile", 10, AIHints.DO_NOT_AIM);
    private final WeaponSpecAPI rocket = missile("unguidedrocket", 10);
    private final WeaponSpecAPI knownMissile = missile("knownmissile", 11, AIHints.DO_NOT_AIM);
    private final List<WeaponSpecAPI> stopped = List.of(
            kineticGun("restrictedslug", 14, 1, "restricted"),
            kineticGun("nodropslug", 14, 1, "no_drop"),
            kineticGun("omegaslug", 14, 1, "omega"),
            kineticGun("threatslug", 14, 1, "threat"),
            kineticGun("dwellerslug", 14, 1, "dweller"),
            kineticGunBuilder("systemslug", 14, 1).hints(AIHints.SYSTEM).build(),
            kineticGunBuilder("rarityslug", 14, 1).rarity(0f).build(),
            kineticGun(EXCLUDED, 14, 1),
            kineticGun("fighterslug", 14, 1),
            kineticGun("builtinslug", 14, 1));
    private final WeaponSpecAPI builtInButKnown = kineticGun("builtinknownslug", 14, 1);
    private final WeaponSpecAPI outlierSlug = kineticGunBuilder("outlierslug", 13, 1).dps(OUTLIER_DPS).ordnancePoints(OUTLIER_ORDNANCE_POINTS)
            .build();
    private final WeaponSpecAPI releasedSlug = kineticGunBuilder("releasedslug", 13, 1).dps(OUTLIER_DPS).ordnancePoints(OUTLIER_ORDNANCE_POINTS)
            .build();

    private final FactionAPI ballisticFaction = faction("ballistic_faction", heavyAutocannon, arbalest, hellbore, heavyMortar, knownMissile);
    private final FactionAPI energyFaction = faction("energy_faction", pulseLaser, heavyBlaster, pointDefenseLaser);

    @BeforeEach
    void setUp() throws Exception {
        game.weapons(heavyAutocannon, arbalest, hellbore, heavyMortar, pulseLaser, heavyBlaster, kineticSlug, noDealerSlug, pulseCannon, hotterSlug,
                weakSlug, shortSlug, commonSlug, beamTaggedSlug, pointDefenseTaggedSlug, builtInButKnown, pointDefenseLaser, pointDefenseBeam,
                strikeBeam, guidedMissile, rocket, knownMissile, outlierSlug, releasedSlug);
        game.weapons(stopped.toArray(WeaponSpecAPI[]::new));
        ShipVariantAPI wingVariant = TestVariant.variant().hullVariantId("test_wing_variant").hullSpec(TestHullSpec.of(HullSize.FIGHTER))
                .weapon("WS1", game.settings().getWeaponSpec("fighterslug")).build();
        game.fighterWing("test_wing", wingVariant);
        ShipHullSpecAPI builtInHull = TestHullSpec.hullSpec("builtin_hull").builtInWeapon("WS9", "builtinslug")
                .builtInWeapon("WS8", "builtinknownslug").build();
        when(game.settings().getAllShipHullSpecs()).thenReturn(List.of(builtInHull));
        List<FactionSpecAPI> factionSpecs = List.of(factionSpec("ballistic_faction", heavyAutocannon, arbalest, hellbore, heavyMortar),
                factionSpec("energy_faction", pulseLaser, heavyBlaster), factionSpec("other_faction", builtInButKnown));
        when(game.settings().getAllFactionSpecs()).thenReturn(factionSpecs);
        TestCsv.serve(game.settings(), NpcSplashStops.WEAPON_COLUMN, NpcSplashStops.DATA_PATH,
                new JSONArray().put(new JSONObject().put(NpcSplashStops.WEAPON_COLUMN, EXCLUDED)));
        TestCsv.serve(game.settings(), NpcOutlierWeapons.WEAPON_COLUMN, NpcOutlierWeapons.DATA_PATH,
                new JSONArray().put(new JSONObject().put(NpcOutlierWeapons.WEAPON_COLUMN, releasedSlug.getWeaponId())));
        NpcSplashes.load();
    }

    private static TestWeaponSpec kineticGunBuilder(String weaponId, int level, int tier) {
        return TestWeaponSpec.weapon(weaponId).size(WeaponSize.MEDIUM).range(800f).damagePerShot(40f).dps(120f).burst(80f, 0.1f)
                .fluxPerDamage(0.9f).tier(tier).manufacturer(LOW_TECH).tags("kinetic" + level);
    }

    private static WeaponSpecAPI kineticGun(String weaponId, int level, int tier, String... extraTags) {
        return kineticGunBuilder(weaponId, level, tier).tags(extraTags).build();
    }

    private static WeaponSpecAPI energyGun(String weaponId, int level, int tier) {
        return TestWeaponSpec.weapon(weaponId).size(WeaponSize.MEDIUM).type(WeaponType.ENERGY).damageType(DamageType.ENERGY).range(600f)
                .damagePerShot(50f).dps(170f).fluxPerDamage(1.1f).tier(tier).manufacturer(HIGH_TECH).tags("energy" + level).build();
    }

    private static WeaponSpecAPI missile(String weaponId, int level, AIHints... hints) {
        return TestWeaponSpec.weapon(weaponId).size(WeaponSize.MEDIUM).type(WeaponType.MISSILE).damageType(DamageType.HIGH_EXPLOSIVE).range(1500f)
                .missile(500f).dps(200f).ammo(10, 0f).tier(1).manufacturer(LOW_TECH).hints(hints).tags("missile" + level).build();
    }

    static FactionAPI faction(String factionId, WeaponSpecAPI... knownWeapons) {
        FactionAPI faction = mock(FactionAPI.class);
        when(faction.getId()).thenReturn(factionId);
        Set<String> knownWeaponIds = new LinkedHashSet<>(Arrays.stream(knownWeapons).map(WeaponSpecAPI::getWeaponId).toList());
        when(faction.getKnownWeapons()).thenReturn(knownWeaponIds);
        when(faction.isWeaponKnownAt(anyString(), any())).thenAnswer(call -> knownWeaponIds.contains(call.<String>getArgument(0)));
        return faction;
    }

    private static FactionSpecAPI factionSpec(String factionId, WeaponSpecAPI... knownWeapons) {
        FactionSpecAPI spec = mock(FactionSpecAPI.class);
        when(spec.getId()).thenReturn(factionId);
        Set<String> knownWeaponIds = new LinkedHashSet<>(Arrays.stream(knownWeapons).map(WeaponSpecAPI::getWeaponId).toList());
        when(spec.getKnownWeapons()).thenReturn(knownWeaponIds);
        return spec;
    }

    private Set<String> candidateIds(FactionAPI faction) {
        Set<String> candidateIds = new LinkedHashSet<>();
        NpcSplashPool.forFaction(faction, null).candidates().forEach(candidate -> candidateIds.add(candidate.weaponId()));
        return candidateIds;
    }

    private static WeaponSlotAPI slot(WeaponType slotType, WeaponSize slotSize, float angle) {
        return NpcAutofitWeapons.slot("WS1", slotType, slotSize, 10f, 0f, angle, NpcAutofitWeapons.FRONT_ARC);
    }

    private Set<String> placeable(FactionAPI faction, WeaponSlotAPI slot, WeaponSpecAPI template, int maxTier) {
        Set<String> placeable = new LinkedHashSet<>();
        NpcSplashes.candidatesFor(new NpcSplashes.SlotToSplash(slot, template, template), NpcSplashPool.forFaction(faction, null).candidates(),
                maxTier).forEach(weighted -> placeable.add(weighted.candidate().weaponId()));
        return placeable;
    }

    private Map<String, Integer> pickCounts(FactionAPI faction, WeaponSlotAPI slot, WeaponSpecAPI template) {
        List<NpcSplashes.Weighted> weighted = NpcSplashes.candidatesFor(new NpcSplashes.SlotToSplash(slot, template, template),
                NpcSplashPool.forFaction(faction, null).candidates(), NpcSplashRates.HIGHEST_TIER);
        Map<String, Integer> counts = new HashMap<>();
        for (long seed = 0; seed < SEEDS; seed++) {
            NpcSplashPool.Candidate pick = NpcSplashes.pick(weighted, Seeds.random(seed));
            counts.merge(pick.weaponId(), 1, Integer::sum);
        }
        return counts;
    }

    @Test
    void hardStopsAndExcludedWeaponsAreNeverCandidatesWhileNoDealerWeaponsAre() {
        Set<String> candidates = candidateIds(ballisticFaction);

        stopped.forEach(weapon -> assertFalse(candidates.contains(weapon.getWeaponId()), weapon.getWeaponId() + " in " + candidates));
        assertTrue(candidates.contains(noDealerSlug.getWeaponId()), candidates.toString());
        assertTrue(candidates.contains(kineticSlug.getWeaponId()), candidates.toString());
        assertTrue(candidates.contains(builtInButKnown.getWeaponId()), "a built-in weapon a faction knows can still splash: " + candidates);
    }

    @Test
    void anOutlierIsNeverACandidateUnlessTheAllowListReleasesIt() {
        Set<String> candidates = candidateIds(ballisticFaction);

        assertFalse(NpcOutlierWeapons.flagsOf(outlierSlug).isEmpty());
        assertFalse(candidates.contains(outlierSlug.getWeaponId()), candidates.toString());
        assertTrue(candidates.contains(releasedSlug.getWeaponId()), candidates.toString());
        assertTrue(candidates.contains(kineticSlug.getWeaponId()), candidates.toString());
    }

    @Test
    void aWeaponTheFactionKnowsIsNeverASplash() {
        Set<String> candidates = candidateIds(ballisticFaction);

        assertFalse(candidates.contains(heavyAutocannon.getWeaponId()), candidates.toString());
        assertFalse(candidates.contains(arbalest.getWeaponId()), candidates.toString());
    }

    @Test
    void weaponsWhoseTagsDisagreeWithTheirProfileAreNeverCandidates() {
        Set<String> candidates = candidateIds(ballisticFaction);

        assertFalse(candidates.contains(beamTaggedSlug.getWeaponId()), candidates.toString());
        assertFalse(candidates.contains(pointDefenseTaggedSlug.getWeaponId()), candidates.toString());
    }

    @Test
    void aSplashFitsTheFactionsOwnWeapons() {
        Set<String> ballisticCandidates = candidateIds(ballisticFaction);
        Set<String> energyCandidates = candidateIds(energyFaction);

        assertTrue(ballisticCandidates.contains(kineticSlug.getWeaponId()), ballisticCandidates.toString());
        assertFalse(ballisticCandidates.contains(pulseCannon.getWeaponId()), ballisticCandidates.toString());
        assertTrue(energyCandidates.contains(pulseCannon.getWeaponId()), energyCandidates.toString());
        assertFalse(energyCandidates.contains(kineticSlug.getWeaponId()), energyCandidates.toString());
        NpcFactionWeaponProfile ballisticProfile = NpcSplashPool.forFaction(ballisticFaction, null).profile();
        float slugFit = ballisticProfile.fitOf(kineticSlug, NpcWeaponProfiles.of(kineticSlug.getWeaponId()));
        float cannonFit = ballisticProfile.fitOf(pulseCannon, NpcWeaponProfiles.of(pulseCannon.getWeaponId()));
        assertTrue(slugFit >= NpcSplashPool.MIN_FIT && cannonFit < NpcSplashPool.MIN_FIT, "slug " + slugFit + " cannon " + cannonFit);
    }

    @Test
    void aCommonManufacturerNeitherHelpsNorHurtsTheFit() {
        NpcFactionWeaponProfile ballisticProfile = NpcSplashPool.forFaction(ballisticFaction, null).profile();
        NpcFactionWeaponProfile energyProfile = NpcSplashPool.forFaction(energyFaction, null).profile();
        float commonFit = ballisticProfile.fitOf(commonSlug, NpcWeaponProfiles.of(commonSlug.getWeaponId()));

        assertTrue(commonFit < ballisticProfile.fitOf(kineticSlug, NpcWeaponProfiles.of(kineticSlug.getWeaponId())));
        assertTrue(energyProfile.fitOf(commonSlug, NpcWeaponProfiles.of(commonSlug.getWeaponId()))
                > energyProfile.fitOf(kineticSlug, NpcWeaponProfiles.of(kineticSlug.getWeaponId())));
    }

    @Test
    void stockVariantsOfTheFactionsHullsMountingAWeaponRaiseItsFit() {
        ShipHullSpecAPI hull = TestHullSpec.hullSpec("ballistic_hull").build();
        ShipVariantAPI stock = TestVariant.variant().hullVariantId("ballistic_hull_stock").hullSpec(hull).weapon("WS1", pulseCannon)
                .weapon("WS2", pulseCannon).weapon("WS3", pulseCannon).weapon("WS4", pulseCannon).build();
        game.variants(stock);
        float unmounted = NpcSplashPool.forFaction(ballisticFaction, null).profile().fitOf(pulseCannon, NpcWeaponProfiles.of(pulseCannon.getWeaponId()));
        Set<String> knownHullIds = Set.of("ballistic_hull");
        when(ballisticFaction.getKnownShips()).thenReturn(knownHullIds);
        when(ballisticFaction.isShipKnownAt(anyString(), any())).thenReturn(true);

        float mounted = NpcSplashPool.forFaction(ballisticFaction, null).profile().fitOf(pulseCannon, NpcWeaponProfiles.of(pulseCannon.getWeaponId()));

        assertEquals(unmounted + NpcFactionWeaponProfile.STOCK_MOUNT_BOOST, mounted, 1e-4f);
    }

    @Test
    void aWeaponLearnedAfterTheFleetsTimestampCountsAsUnknown() {
        Set<String> knownWeaponIds = new LinkedHashSet<>(List.of(heavyAutocannon.getWeaponId(), arbalest.getWeaponId(), kineticSlug.getWeaponId()));
        FactionAPI faction = mock(FactionAPI.class);
        when(faction.getId()).thenReturn("learning_faction");
        when(faction.getKnownWeapons()).thenReturn(knownWeaponIds);
        when(faction.isWeaponKnownAt(anyString(), any())).thenReturn(true);
        when(faction.isWeaponKnownAt(eq(kineticSlug.getWeaponId()), eq(CAMPAIGN_START))).thenReturn(false);

        assertTrue(NpcSplashPool.forFaction(faction, CAMPAIGN_START).candidates().stream().anyMatch(c -> c.weaponId().equals("kineticslug")));
        assertFalse(NpcSplashPool.forFaction(faction, LATER).candidates().stream().anyMatch(c -> c.weaponId().equals("kineticslug")));
        assertTrue(NpcSplashPool.forFaction(faction, CAMPAIGN_START).candidates().stream().anyMatch(c -> c.weaponId().equals("kineticslug")));
    }

    @Test
    void twoSectorsLoadedInOneSessionDoNotShareKnownWeapons() {
        FactionAPI firstSave = faction("pirates", heavyAutocannon, arbalest, hellbore, heavyMortar, builtInButKnown);
        FactionAPI secondSave = faction("pirates", heavyAutocannon, arbalest, hellbore, heavyMortar);
        FactionAPI liveLearner = faction("other_faction", heavyAutocannon, stopped.get(stopped.size() - 1));
        when(game.sector().getAllFactions()).thenReturn(List.of(firstSave, liveLearner));

        Set<String> first = candidateIds(firstSave);
        when(game.sector().getAllFactions()).thenReturn(List.of(secondSave));
        Set<String> second = candidateIds(secondSave);

        assertFalse(first.contains(builtInButKnown.getWeaponId()), first.toString());
        assertTrue(second.contains(builtInButKnown.getWeaponId()), second.toString());
        assertFalse(first.contains("builtinslug"), "a weapon a save's faction learned is still an orphan built-in: " + first);
    }

    @Test
    void splashesShareTheTemplatesCategoryAtOrJustBelowItsLevel() {
        Map<String, Integer> picks = pickCounts(ballisticFaction, slot(WeaponType.BALLISTIC, WeaponSize.MEDIUM, 0f), heavyAutocannon);

        assertEquals(Set.of(kineticSlug.getWeaponId(), noDealerSlug.getWeaponId(), builtInButKnown.getWeaponId(), commonSlug.getWeaponId(),
                releasedSlug.getWeaponId()), picks.keySet(), picks.toString());
        assertTrue(picks.get(noDealerSlug.getWeaponId()) > picks.get(kineticSlug.getWeaponId()), "the same level is likelier: " + picks);
    }

    @Test
    void aPointDefenseLaserSlotTakesAPointDefenseSplashFirst() {
        Set<String> placeable = placeable(energyFaction, slot(WeaponType.ENERGY, WeaponSize.SMALL, 0f), pointDefenseLaser, NpcSplashRates.HIGHEST_TIER);

        assertEquals(Set.of(pointDefenseBeam.getWeaponId()), placeable);
    }

    @Test
    void aShortRangeSplashNeedsAShortRangeOrPointDefenseTemplate() {
        WeaponSlotAPI slot = slot(WeaponType.BALLISTIC, WeaponSize.MEDIUM, 0f);
        WeaponSpecAPI shortTemplate = kineticGun("shorttemplate", 14, 1, "SR");

        assertFalse(placeable(ballisticFaction, slot, heavyAutocannon, NpcSplashRates.HIGHEST_TIER).contains(shortSlug.getWeaponId()));
        assertTrue(placeable(ballisticFaction, slot, shortTemplate, NpcSplashRates.HIGHEST_TIER).contains(shortSlug.getWeaponId()));
    }

    @Test
    void anUnguidedMissileNeverGoesInASideSlot() {
        WeaponSlotAPI front = NpcAutofitWeapons.slot("WS1", WeaponType.MISSILE, WeaponSize.MEDIUM, 10f, 0f, 0f, NpcAutofitWeapons.FRONT_ARC);
        WeaponSlotAPI side = NpcAutofitWeapons.slot("WS1", WeaponType.MISSILE, WeaponSize.MEDIUM, 10f, 20f, 90f, NpcAutofitWeapons.FRONT_ARC);

        assertEquals(Set.of(guidedMissile.getWeaponId(), rocket.getWeaponId()), placeable(ballisticFaction, front, knownMissile, 3));
        assertEquals(Set.of(guidedMissile.getWeaponId()), placeable(ballisticFaction, side, knownMissile, 3));
    }

    @Test
    void theTierCapKeepsHigherTierWeaponsOut() {
        assertTrue(placeable(ballisticFaction, slot(WeaponType.BALLISTIC, WeaponSize.MEDIUM, 0f), heavyAutocannon, 0).isEmpty());
    }
}
