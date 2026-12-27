package exiledsector.data;

import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.npc.build.NpcCohesionData;
import exiledsector.skills.npc.build.RealSkillData;
import exiledsector.skills.npc.scoring.NpcNodeTags;
import exiledsector.skills.npc.ship.NpcRoleFact;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.npc.weapon.NpcFitFactSurvey;
import exiledsector.skills.npc.weapon.VanillaWeaponData;
import exiledsector.skills.tags.ShipProfile;
import exiledsector.skills.tags.ShipProfileFixture;
import exiledsector.skills.tags.WeaponKind;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class NpcFitFactRowsTest {

    private static final String NEVER_COLUMN = "never";
    private static final String FIRST_COLUMN = "first";
    private static final String ALWAYS = "true";
    private static final String DAMAGE_TAG = "damage";
    private static final Set<NpcRoleFact> MOUNT_SHARE_FACTS = EnumSet.of(NpcRoleFact.BALLISTIC_SHARE, NpcRoleFact.ENERGY_SHARE,
            NpcRoleFact.NON_BEAM_ENERGY_SHARE, NpcRoleFact.BEAM_SHARE, NpcRoleFact.MISSILE_SHARE, NpcRoleFact.POINT_DEFENSE_SHARE,
            NpcRoleFact.BALLISTIC_HALF, NpcRoleFact.ENERGY_HALF, NpcRoleFact.BEAM_THIRD, NpcRoleFact.MISSILE_HALF, NpcRoleFact.SMALL_TURRETS,
            NpcRoleFact.PROJECTILE_SHARE);
    private static final List<HullSize> HULL_SIZES = List.of(HullSize.FRIGATE, HullSize.DESTROYER, HullSize.CRUISER, HullSize.CAPITAL_SHIP);
    private static final float WARM_FLUX_RATIO = 0.9f;
    private static final ShipProfile CRUISER = ShipProfileFixture.of(HullSize.CRUISER, ShieldType.FRONT).largeBallisticSlot(true).build();

    @BeforeAll
    static void loadTreeAndRows() throws Exception {
        RealSkillData.load();
        NpcCohesionData.load();
    }

    private record FactRow(String typeId, String never, String first) {
    }

    private static List<Set<NpcRoleFact>> neverFacts(FactRow row) {
        return ALWAYS.equalsIgnoreCase(row.never()) ? List.of() : NpcNodeTags.parseFacts(new CsvRows(NpcNodeTags.DATA_PATH), row.typeId(), NEVER_COLUMN, row.never());
    }

    private static List<FactRow> factRows() throws Exception {
        JSONArray rows = NpcCohesionData.rows(NpcNodeTags.DATA_PATH);
        List<FactRow> factRows = new ArrayList<>();
        for (int index = 0; index < rows.length(); index++) {
            JSONObject row = rows.getJSONObject(index);
            factRows.add(new FactRow(row.optString("type").trim(), row.optString(NEVER_COLUMN).trim(), row.optString(FIRST_COLUMN).trim()));
        }
        return factRows;
    }

    private record Fit(WeaponKind kind, float kindShare, List<String> weaponIds, float fluxRatio) {

        static Fit of(WeaponKind kind, float kindShare, String... weaponIds) {
            return new Fit(kind, kindShare, List.of(weaponIds), WARM_FLUX_RATIO);
        }

        Fit fluxRatio(float ratio) {
            return new Fit(kind, kindShare, weaponIds, ratio);
        }

        NpcWeaponShare share() {
            List<NpcFitFactSurvey.FittedWeapon> weapons = new ArrayList<>();
            weaponIds.forEach(weaponId -> weapons.add(new NpcFitFactSurvey.FittedWeapon(weaponId, false, false)));
            float weaponFlux = NpcFitFactSurvey.of(weapons, 1f).weaponFluxPerSecond();
            float dissipation = weaponFlux <= 0f ? 1f : weaponFlux / fluxRatio;
            return new NpcWeaponShare(Map.of(kind, kindShare), 0f, Map.of(), 0f, 0f).withFitFacts(NpcFitFactSurvey.of(weapons, dissipation));
        }
    }

    private record Case(String typeId, String fitName, Fit fit, boolean never, boolean first) {
    }

    private static List<Case> draftedCases() {
        Fit beamsOnly = Fit.of(WeaponKind.ENERGY, 1f, "gravitonbeam", "ionbeam", "phasebeam");
        Fit noAmmoCannons = Fit.of(WeaponKind.BALLISTIC, 1f, "heavyac", "heavyac");
        Fit regeneratingGuns = Fit.of(WeaponKind.ENERGY, 1f, "autopulse", "pulselaser");
        Fit limitedMissileBoat = Fit.of(WeaponKind.MISSILE, 1f, "harpoon", "harpoon", "reaper");
        Fit regeneratingMissileBoat = Fit.of(WeaponKind.MISSILE, 1f, "pilum", "pilum", "harpoon");
        Fit torpedoBoat = Fit.of(WeaponKind.MISSILE, 1f, "reaper", "reaper", "harpoon");
        Fit hotBallistics = Fit.of(WeaponKind.BALLISTIC, 1f, "heavyac", "heavyac", "heavymortar").fluxRatio(1.5f);
        Fit coolBallistics = Fit.of(WeaponKind.BALLISTIC, 1f, "heavyac", "heavyac", "heavymortar").fluxRatio(0.3f);
        return List.of(
                new Case("particle_accelerator", "beams only", beamsOnly, true, false),
                new Case("particle_accelerator", "one fast gun among beams", Fit.of(WeaponKind.ENERGY, 1f, "ionbeam", "ionbeam", "hveldriver"), false,
                        false),
                new Case("particle_accelerator", "slow cannons", Fit.of(WeaponKind.BALLISTIC, 1f, "heavymortar", "heavymortar", "heavyac"), false, true),
                new Case("stiff_mounts", "no recoil", Fit.of(WeaponKind.BALLISTIC, 1f, "hveldriver", "hveldriver", "railgun"), true, false),
                new Case("stiff_mounts", "some recoil", Fit.of(WeaponKind.BALLISTIC, 1f, "hveldriver", "hveldriver", "heavyac"), false, false),
                new Case("stiff_mounts", "mostly recoil", Fit.of(WeaponKind.BALLISTIC, 1f, "heavyac", "heavymortar", "hveldriver"), false, true),
                new Case("anti_armor_ammunition", "beams only", beamsOnly, false, false),
                new Case("anti_armor_ammunition", "light guns", Fit.of(WeaponKind.BALLISTIC, 1f, "lightdualac", "lightneedler", "lightag"), false, true),
                new Case("anti_armor_ammunition", "heavy hitters", Fit.of(WeaponKind.MISSILE, 1f, "heavyblaster", "jackhammer", "jackhammer"), false,
                        false),
                new Case("reloader", "no ammo", noAmmoCannons, true, false),
                new Case("reloader", "limited ammo only", Fit.of(WeaponKind.ENERGY, 1f, "amblaster", "lightac"), true, false),
                new Case("reloader", "one regenerating gun", Fit.of(WeaponKind.ENERGY, 1f, "ionpulser", "pulselaser", "pulselaser"), false, false),
                new Case("reloader", "regenerating guns", regeneratingGuns, false, true),
                new Case("league_reload_drill", "no ammo", noAmmoCannons, false, false),
                new Case("league_reload_drill", "regenerating guns", regeneratingGuns, false, true),
                new Case("expanded_magazines", "no ammo", noAmmoCannons, true, false),
                new Case("expanded_magazines", "limited ammo", Fit.of(WeaponKind.ENERGY, 1f, "amblaster"), false, false),
                new Case("missile_prefabricator", "limited missiles", limitedMissileBoat, true, false),
                new Case("missile_prefabricator", "one regenerating rack", Fit.of(WeaponKind.MISSILE, 0.25f, "pilum", "heavyac", "heavyac"), false, false),
                new Case("missile_prefabricator", "regenerating missile boat", regeneratingMissileBoat, false, true),
                new Case("torpedo_spec", "torpedo boat", torpedoBoat, false, true),
                new Case("torpedo_spec", "gunship with torpedoes", Fit.of(WeaponKind.MISSILE, 0.25f, "reaper", "reaper", "heavyac"), false, false),
                new Case("torpedo_spec", "guided missile boat", limitedMissileBoat, false, false),
                new Case("xiv_torpedo_doctrine", "torpedo boat", torpedoBoat, false, true),
                new Case("expanded_missile_racks", "limited missile boat", limitedMissileBoat, false, true),
                new Case("expanded_missile_racks", "regenerating missile boat", Fit.of(WeaponKind.MISSILE, 1f, "pilum", "pilum"), false, false),
                new Case("weapon_inhibitor", "cool ballistics", coolBallistics, true, false),
                new Case("weapon_inhibitor", "warm ballistics", Fit.of(WeaponKind.BALLISTIC, 1f, "heavyac", "heavyac", "heavymortar"), false, false),
                new Case("weapon_inhibitor", "hot ballistics", hotBallistics, false, true),
                new Case("weapon_inhibitor", "hot energy", Fit.of(WeaponKind.ENERGY, 1f, "pulselaser", "pulselaser").fluxRatio(1.5f), false, false),
                new Case("flux_overdrive", "cool ballistics", coolBallistics, false, false),
                new Case("flux_overdrive", "hot ballistics", hotBallistics, false, true),
                new Case("flux_generator", "cool ballistics", coolBallistics, false, false),
                new Case("flux_generator", "hot ballistics", hotBallistics, false, true),
                new Case("advanced_optics", "beam third", Fit.of(WeaponKind.OFFENSIVE_BEAM, 0.4f, "gravitonbeam", "heavyac"), false, true),
                new Case("advanced_optics", "a few beams", Fit.of(WeaponKind.OFFENSIVE_BEAM, 0.2f, "gravitonbeam", "heavyac", "heavyac"), false, false));
    }

    @Test
    void fitRowsBlockAndLeadAsDraftedOnSurveyedVanillaWeapons() {
        assumeTrue(VanillaWeaponData.available(), "No vanilla game data at " + VanillaWeaponData.GAME_DATA_FOLDER);
        List<String> mismatches = new ArrayList<>();
        for (Case draftedCase : draftedCases()) {
            SkillType type = SkillTree.getType(draftedCase.typeId());
            NpcWeaponShare weaponShare = draftedCase.fit().share();
            boolean never = NpcNodeTags.neverTakenBy(type, CRUISER, weaponShare);
            boolean first = NpcNodeTags.takenFirstBy(type, CRUISER, weaponShare);
            if (never != draftedCase.never() || first != draftedCase.first()) {
                mismatches.add(draftedCase.typeId() + " on " + draftedCase.fitName() + ": never " + never + ", first " + first);
            }
        }
        assertEquals(List.of(), mismatches);
    }

    @Test
    void explorationRefitIsNeverTakenByNpcs() {
        assertTrue(NpcNodeTags.neverTaken(SkillTree.getType("exploration_refit")));
    }

    @Test
    void everyNeverAndFirstCellNamesOnlyKnownFacts() throws Exception {
        List<String> violations = new ArrayList<>();
        for (FactRow row : factRows()) {
            if (!ALWAYS.equalsIgnoreCase(row.never()) && NpcNodeTags.parseFacts(new CsvRows(NpcNodeTags.DATA_PATH), row.typeId(), NEVER_COLUMN, row.never()).size()
                    != CsvRows.entries(row.never()).size()) {
                violations.add(row.typeId() + " never '" + row.never() + "'");
            }
            if (NpcNodeTags.parseFacts(new CsvRows(NpcNodeTags.DATA_PATH), row.typeId(), FIRST_COLUMN, row.first()).size() != CsvRows.entries(row.first()).size()) {
                violations.add(row.typeId() + " first '" + row.first() + "'");
            }
        }
        assertEquals(List.of(), violations);
    }

    @Test
    void neverRowsNeverNameAWeaponFamilyOrMountShare() throws Exception {
        List<String> violations = new ArrayList<>();
        for (FactRow row : factRows()) {
            for (Set<NpcRoleFact> allOfFacts : neverFacts(row)) {
                for (NpcRoleFact fact : allOfFacts) {
                    if (MOUNT_SHARE_FACTS.contains(fact)) {
                        violations.add(row.typeId() + " is never taken on " + fact.id());
                    }
                }
            }
        }
        assertEquals(List.of(), violations);
    }

    @Test
    void noDamageNodeIsRuledOutByTheFit() throws Exception {
        List<String> violations = new ArrayList<>();
        for (FactRow row : factRows()) {
            if (neverFacts(row).isEmpty()) {
                continue;
            }
            SkillType type = SkillTree.getType(row.typeId());
            if (type.getTags().contains(DAMAGE_TAG) || raisesDamage(type)) {
                violations.add(row.typeId() + " raises damage but has a never row on its fit");
            }
        }
        assertEquals(List.of(), violations);
    }

    private static boolean raisesDamage(SkillType type) {
        for (HullSize hullSize : HULL_SIZES) {
            for (boolean integrated : List.of(false, true)) {
                for (SkillTypeEffect effect : type.effectsFor(hullSize, integrated)) {
                    String effectName = effect.effect().name();
                    if (effectName.contains("DAMAGE") && !effectName.contains("DAMAGE_TAKEN") && effect.magnitude() > 0f) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    @Test
    void aFitThatWasNeverSurveyedRulesNothingOut() throws Exception {
        NpcWeaponShare unsurveyed = new NpcWeaponShare(Map.of(WeaponKind.ENERGY, 1f), 0f, Map.of(), 0f, 0f);
        List<String> violations = new ArrayList<>();
        for (FactRow row : factRows()) {
            SkillType type = SkillTree.getType(row.typeId());
            if (!ALWAYS.equalsIgnoreCase(row.never()) && NpcNodeTags.neverTakenBy(type, CRUISER, unsurveyed)) {
                violations.add(row.typeId());
            }
        }
        assertEquals(List.of(), violations);
    }
}
