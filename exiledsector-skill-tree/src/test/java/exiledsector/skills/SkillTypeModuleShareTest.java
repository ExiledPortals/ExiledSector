package exiledsector.skills;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.ProjectFiles;
import exiledsector.compat.MoreHullModsCompat;
import exiledsector.skills.skilleffect.defense.DefenseSkillEffect;
import exiledsector.skills.skilleffect.movement.MovementSkillEffect;
import exiledsector.skills.skilleffect.shield.ShieldSkillEffect;
import exiledsector.skills.skilleffect.stationmodule.StationModuleSkillEffect;
import exiledsector.skills.loader.SkillTypeLoader;
import exiledsector.skills.npc.build.RealSkillData;
import exiledsector.skills.skilleffect.special.SpecialSkillEffect;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static exiledsector.skills.TestTrees.type;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SkillTypeModuleShareTest {

    private static final List<HullSize> HULL_SIZES = List.of(HullSize.FRIGATE, HullSize.DESTROYER, HullSize.CRUISER, HullSize.CAPITAL_SHIP);

    private static Map<String, SkillType> realTypes;

    @BeforeAll
    static void loadRealTypes() throws Exception {
        realTypes = SkillTypeLoader.parseSkillTypes(ProjectFiles.readJson(ProjectFiles.projectRoot().resolve(RealSkillData.TYPES_FILE)));
    }

    private static SkillType.Builder builder(SkillTypeEffect... effects) {
        return type("test", "Test", SkillTier.SMALL).effects(List.of(effects));
    }

    @Test
    void anExcludedIntegratedEffectOnlyStopsSharingOnceIntegrated() {
        SkillTypeEffect armor = new SkillTypeEffect(DefenseSkillEffect.ARMOR_PERCENT, 10f);
        SkillTypeEffect sharedShieldDamage = new SkillTypeEffect(ShieldSkillEffect.SHIELD_DAMAGE_SHARED_PERCENT, 20f);
        SkillType type = builder(armor).integratedEffects(new IntegratedEffects(List.of(armor, sharedShieldDamage), List.of(), List.of())).build();

        assertTrue(type.sharesWithModules(HullSize.CRUISER, false));
        assertFalse(type.sharesWithModules(HullSize.CRUISER, true));
        assertEquals(ModuleShareExtent.NONE, type.moduleShareExtent(HullSize.CRUISER, true));
    }

    @Test
    void theShareExtentSaysWhetherAllSomeOrNoneOfTheEffectsReachModules() {
        SkillTypeEffect armor = new SkillTypeEffect(DefenseSkillEffect.ARMOR_PERCENT, 10f);
        SkillTypeEffect topSpeed = new SkillTypeEffect(MovementSkillEffect.TOP_SPEED_PERCENT, 10f);
        SkillTypeEffect sharedShieldDamage = new SkillTypeEffect(ShieldSkillEffect.SHIELD_DAMAGE_SHARED_PERCENT, 20f);

        assertEquals(ModuleShareExtent.ALL, builder(armor).build().moduleShareExtent(HullSize.CRUISER, false));
        assertEquals(ModuleShareExtent.SOME, builder(armor, topSpeed).build().moduleShareExtent(HullSize.CRUISER, false));
        assertEquals(ModuleShareExtent.NONE, builder(topSpeed).build().moduleShareExtent(HullSize.CRUISER, false));
        assertEquals(ModuleShareExtent.NONE, builder(armor, sharedShieldDamage).build().moduleShareExtent(HullSize.CRUISER, false));
        assertEquals(ModuleShareExtent.NONE, builder(armor).temporaryAfterDeploymentSeconds(30f).build().moduleShareExtent(HullSize.CRUISER, false));
    }

    @Test
    void affinityCountsAsSharedAndModuleOnlyEffectsAreLeftOut() {
        SkillTypeEffect affinity = new SkillTypeEffect(SpecialSkillEffect.HIGH_TECH_AFFINITY_FLAT, 1f);
        SkillTypeEffect moduleHull = new SkillTypeEffect(StationModuleSkillEffect.MODULE_HULL_PERCENT, 10f);
        SkillTypeEffect armor = new SkillTypeEffect(DefenseSkillEffect.ARMOR_PERCENT, 10f);

        assertEquals(ModuleShareExtent.ALL, builder(affinity).build().moduleShareExtent(HullSize.CRUISER, false));
        assertEquals(ModuleShareExtent.ALL, builder(armor, moduleHull).build().moduleShareExtent(HullSize.CRUISER, false));
        assertNull(builder(moduleHull).build().moduleShareExtent(HullSize.CRUISER, false));
        assertNull(builder().build().moduleShareExtent(HullSize.CRUISER, false));
        assertEquals(ModuleShareExtent.NONE, builder().vanillaHullModId("missile_autoloader").build().moduleShareExtent(HullSize.CRUISER, false));
    }

    @Test
    void moreHullModsNodesNeverShareWithModules() {
        int moreHullModsNodes = 0;
        for (SkillType type : realTypes.values()) {
            boolean namesMoreHullMods = type.getPhantomHullModIds().stream()
                    .anyMatch(id -> MoreHullModsCompat.HULL_MOD_IDS.stream().anyMatch(id::equalsIgnoreCase));
            assertEquals(namesMoreHullMods, type.replicatesMoreHullMods(), type.getId());
            if (!namesMoreHullMods) continue;
            moreHullModsNodes++;
            for (HullSize hullSize : HULL_SIZES) {
                assertFalse(type.sharesWithModules(hullSize, false), type.getId());
                assertFalse(type.sharesWithModules(hullSize, true), type.getId());
            }
        }
        assertTrue(moreHullModsNodes >= 20, "found " + moreHullModsNodes);
    }
}
