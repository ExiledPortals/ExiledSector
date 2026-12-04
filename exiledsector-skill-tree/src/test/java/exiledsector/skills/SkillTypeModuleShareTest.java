package exiledsector.skills;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.ProjectFiles;
import exiledsector.skills.skilleffect.defense.DefenseSkillEffect;
import exiledsector.skills.skilleffect.movement.MovementSkillEffect;
import exiledsector.skills.skilleffect.shield.ShieldSkillEffect;
import exiledsector.skills.skilleffect.stationmodule.ModuleShare;
import exiledsector.skills.skilleffect.stationmodule.StationModuleSkillEffect;
import exiledsector.skills.skilleffect.special.SpecialSkillEffect;
import exiledsector.skills.loader.SkillTypeLoader;
import exiledsector.skills.npc.build.RealSkillData;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SkillTypeModuleShareTest {

    private static final List<HullSize> HULL_SIZES = List.of(HullSize.FRIGATE, HullSize.DESTROYER, HullSize.CRUISER, HullSize.CAPITAL_SHIP);

    private static Map<String, SkillType> realTypes;

    @BeforeAll
    static void loadRealTypes() throws Exception {
        realTypes = SkillTypeLoader.parseSkillTypes(ProjectFiles.readJson(ProjectFiles.projectRoot().resolve(RealSkillData.TYPES_FILE)));
    }

    private static List<String> sharedNames(String typeId, HullSize hullSize) {
        return realTypes.get(typeId).moduleSharedEffects(hullSize).stream().map(effect -> effect.effect().name()).toList();
    }

    private static SkillType.Builder builder(SkillTypeEffect... effects) {
        return new SkillType.Builder("test", "Test", "icon.png", SkillTier.SMALL).effects(List.of(effects));
    }

    @Test
    void autoNodesWithAnExcludedEffectShareNothing() {
        for (SkillType type : realTypes.values()) {
            if (type.getModuleShareOverride() != ModuleShareOverride.AUTO) continue;
            for (HullSize hullSize : HULL_SIZES) {
                boolean hasExcluded = type.effectsFor(hullSize).stream().anyMatch(effect -> effect.effect().moduleShare() == ModuleShare.EXCLUDE);
                if (hasExcluded) {
                    assertTrue(type.moduleSharedEffects(hullSize).isEmpty(), type.getId());
                }
            }
        }
    }

    @Test
    void nodesWhoseUpsideIsExcludedNeverShareTheirDownside() {
        for (String typeId : List.of("shared_fate", "safety_overrides", "shield_conversion_omni", "shield_conversion_front",
                "unstable_injector", "nskr_volatile", "makeshift_shield_generator", "shield_shunt", "dynamic_grid")) {
            for (HullSize hullSize : HULL_SIZES) {
                assertEquals(List.of(), sharedNames(typeId, hullSize), typeId);
            }
        }
    }

    @Test
    void penaltiesOnSharedEffectsTravelWithTheNode() {
        assertEquals(List.of("BEAM_WEAPON_RANGE_MULT", "BEAM_WEAPON_DAMAGE_PERCENT"), sharedNames("high_scatter_amplifier", HullSize.CRUISER));
    }

    @Test
    void aDrawbackModulesWouldNotGetStopsTheWholeNodeSharing() {
        assertEquals(List.of(), sharedNames("freebooters_charge", HullSize.CRUISER));
        assertEquals(List.of(), sharedNames("advanced_optics", HullSize.CRUISER));
    }

    @Test
    void speedAndManeuverabilityDrawbacksNeverStopANodeSharing() {
        assertEquals(List.of("ARMOR_FLAT"), sharedNames("heavy_armor", HullSize.CAPITAL_SHIP));
    }

    @Test
    void allSharesTheShareablePartAndLeavesTheRestOnTheParent() {
        assertEquals(List.of("ARMOR_PERCENT"), sharedNames("armored_weapon_mounts", HullSize.CRUISER));
        assertEquals(List.of("FLUX_CAPACITY_PERCENT", "FLUX_CAPACITY_FLAT"), sharedNames("flux_coil_adjunct", HullSize.CAPITAL_SHIP));
    }

    @Test
    void theOverrideDecidesMixedNodes() {
        SkillTypeEffect armor = new SkillTypeEffect(DefenseSkillEffect.ARMOR_PERCENT, 10f);
        SkillTypeEffect sharedShieldDamage = new SkillTypeEffect(ShieldSkillEffect.SHIELD_DAMAGE_SHARED_PERCENT, 20f);

        assertEquals(List.of(), builder(armor, sharedShieldDamage).build().moduleSharedEffects(HullSize.CRUISER));
        assertEquals(List.of(armor), builder(armor, sharedShieldDamage).moduleShareOverride(ModuleShareOverride.ALL).build()
                .moduleSharedEffects(HullSize.CRUISER));
        assertEquals(List.of(), builder(armor).moduleShareOverride(ModuleShareOverride.NONE).build().moduleSharedEffects(HullSize.CRUISER));
        assertEquals(List.of(armor), builder(armor).build().moduleSharedEffects(HullSize.CRUISER));
    }

    @Test
    void anExcludedIntegratedEffectOnlyStopsSharingOnceIntegrated() {
        SkillTypeEffect armor = new SkillTypeEffect(DefenseSkillEffect.ARMOR_PERCENT, 10f);
        SkillTypeEffect sharedShieldDamage = new SkillTypeEffect(ShieldSkillEffect.SHIELD_DAMAGE_SHARED_PERCENT, 20f);
        SkillType type = builder(armor).integratedEffects(new IntegratedEffects(List.of(armor, sharedShieldDamage), List.of())).build();

        assertTrue(type.sharesWithModules(HullSize.CRUISER, false));
        assertEquals(List.of(armor), type.moduleSharedEffects(HullSize.CRUISER));
        assertEquals(ModuleShareExtent.NONE, type.moduleShareExtent(HullSize.CRUISER, true));
    }

    @Test
    void temporaryNodesAndVanillaPassthroughsShareNothing() {
        SkillTypeEffect armor = new SkillTypeEffect(DefenseSkillEffect.ARMOR_PERCENT, 10f);

        assertEquals(List.of(), builder(armor).temporaryAfterDeploymentSeconds(30f).build().moduleSharedEffects(HullSize.CRUISER));
        assertEquals(List.of(), builder(armor).vanillaHullModId("missile_autoloader").build().moduleSharedEffects(HullSize.CRUISER));
    }

    @Test
    void theShareExtentSaysWhetherAllSomeOrNoneOfTheEffectsReachModules() {
        SkillTypeEffect armor = new SkillTypeEffect(DefenseSkillEffect.ARMOR_PERCENT, 10f);
        SkillTypeEffect topSpeed = new SkillTypeEffect(MovementSkillEffect.TOP_SPEED_PERCENT, 10f);
        SkillTypeEffect sharedShieldDamage = new SkillTypeEffect(ShieldSkillEffect.SHIELD_DAMAGE_SHARED_PERCENT, 20f);

        assertEquals(ModuleShareExtent.ALL, builder(armor).build().moduleShareExtent(HullSize.CRUISER));
        assertEquals(ModuleShareExtent.SOME, builder(armor, topSpeed).build().moduleShareExtent(HullSize.CRUISER));
        assertEquals(ModuleShareExtent.NONE, builder(topSpeed).build().moduleShareExtent(HullSize.CRUISER));
        assertEquals(ModuleShareExtent.NONE, builder(armor, sharedShieldDamage).build().moduleShareExtent(HullSize.CRUISER));
        assertEquals(ModuleShareExtent.NONE, builder(armor).temporaryAfterDeploymentSeconds(30f).build().moduleShareExtent(HullSize.CRUISER));
    }

    @Test
    void affinityCountsAsSharedAndModuleOnlyEffectsAreLeftOut() {
        SkillTypeEffect affinity = new SkillTypeEffect(SpecialSkillEffect.HIGH_TECH_AFFINITY_FLAT, 1f);
        SkillTypeEffect moduleHull = new SkillTypeEffect(StationModuleSkillEffect.MODULE_HULL_PERCENT, 10f);
        SkillTypeEffect armor = new SkillTypeEffect(DefenseSkillEffect.ARMOR_PERCENT, 10f);

        assertEquals(ModuleShareExtent.ALL, builder(affinity).build().moduleShareExtent(HullSize.CRUISER));
        assertEquals(ModuleShareExtent.ALL, builder(armor, moduleHull).build().moduleShareExtent(HullSize.CRUISER));
        assertNull(builder(moduleHull).build().moduleShareExtent(HullSize.CRUISER));
        assertNull(builder().build().moduleShareExtent(HullSize.CRUISER));
        assertEquals(ModuleShareExtent.NONE, builder().vanillaHullModId("missile_autoloader").build().moduleShareExtent(HullSize.CRUISER));
    }
}
