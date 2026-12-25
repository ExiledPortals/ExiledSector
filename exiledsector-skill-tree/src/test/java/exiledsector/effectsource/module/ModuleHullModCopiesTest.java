package exiledsector.effectsource.module;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.loading.VariantSource;
import exiledsector.skills.allocation.AllocatedNode;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillType;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.TestTrees;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import exiledsector.effectsource.ModuleHullMod;
import exiledsector.effectsource.ModuleLinks;
import exiledsector.effectsource.SkillConflictWarningHullMod;
import exiledsector.effectsource.SkillConflictWarnings;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModuleHullModCopiesTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    private static AllocatedNode node(String typeId, String hullModId, String effectName, float magnitude) {
        SkillType type = TestTrees.type(typeId, typeId, SkillTier.SMALL)
                .phantomHullModIds(List.of(hullModId))
                .effects(List.of(new SkillTypeEffect(SkillEffect.byName(effectName), magnitude)))
                .build();
        return new AllocatedNode(TestTrees.unregistered(typeId + "_1", type), type);
    }

    private static AllocatedNode heavyArmor() {
        return node("heavy_armor", "heavyarmor", "ARMOR_FLAT", 400f);
    }

    private static TestVariant module(String hullModId) {
        return TestVariant.variant().hullSize(HullSize.CRUISER).mods(hullModId);
    }

    private static ShipVariantAPI linkedModule(String parentMemberId, String hullModId) {
        return module(hullModId).tags(ModuleLinks.PARENT_TAG_PREFIX + parentMemberId).permaMods(ModuleHullMod.ID).build();
    }

    private static boolean removeFrom(ShipVariantAPI module, AllocatedNode... nodes) {
        ShipVariantAPI parentVariant = TestVariant.variant().hullSize(HullSize.CRUISER).module("WS0001", module).build();
        return ModuleHullModCopies.remove(TestMember.member("parent").build(), parentVariant, new ShipSkillData(), List.of(nodes));
    }

    @Test
    void aHullModTheParentsTreeProvidesIsTakenOffItsModulesWithANotice() {
        ShipVariantAPI module = linkedModule("parent", "heavyarmor");

        assertTrue(removeFrom(module, heavyArmor()));

        assertFalse(module.hasHullMod("heavyarmor"));
        assertTrue(module.hasHullMod(SkillConflictWarningHullMod.ID));
        assertEquals(new SkillConflictWarnings.Removal("heavyarmor", "heavy_armor"), SkillConflictWarnings.get(module));
    }

    @Test
    void aHullModTheNodeOnlyConflictsWithStays() {
        SkillType type = TestTrees.type("targeting_core", "targeting_core", SkillTier.SMALL)
                .phantomHullModIds(List.of("dedicated_targeting_core")).exclusiveHullModIds(List.of("targetingunit"))
                .effects(List.of(new SkillTypeEffect(SkillEffect.byName("BALLISTIC_WEAPON_RANGE_PERCENT"), 40f))).build();
        ShipVariantAPI module = linkedModule("parent", "targetingunit");

        assertFalse(removeFrom(module, new AllocatedNode(TestTrees.unregistered("targeting_core_1", type), type)));
        assertTrue(module.hasHullMod("targetingunit"));
    }

    @Test
    void belowAFullShareModulesKeepTheirOwnCopy() {
        game.luna().set(ModuleShareSetting.FIELD_ID, 50);
        ShipVariantAPI module = linkedModule("parent", "heavyarmor");

        assertFalse(removeFrom(module, heavyArmor()));
        assertTrue(module.hasHullMod("heavyarmor"));
    }

    @Test
    void aNodeThatGivesModulesNothingLeavesTheirHullModsAlone() {
        ShipVariantAPI module = linkedModule("parent", "augmentedengines");

        assertFalse(removeFrom(module, node("engines", "augmentedengines", "TOP_SPEED_PERCENT", 20f)));
        assertTrue(module.hasHullMod("augmentedengines"));
    }

    @Test
    void aBuiltInCopyStays() {
        ShipVariantAPI module = linkedModule("parent", "heavyarmor");
        module.addPermaMod("heavyarmor");

        assertFalse(removeFrom(module, heavyArmor()));
        assertTrue(module.hasHullMod("heavyarmor"));
    }

    @Test
    void modulesThatDontShareThisParentsTreeAreLeftAlone() {
        ShipVariantAPI otherParentsModule = linkedModule("other", "heavyarmor");
        ShipVariantAPI stockModule = module("heavyarmor").source(VariantSource.STOCK).tags(ModuleLinks.PARENT_TAG_PREFIX + "parent").build();

        assertFalse(removeFrom(otherParentsModule, heavyArmor()));
        assertFalse(removeFrom(stockModule, heavyArmor()));
        assertTrue(otherParentsModule.hasHullMod("heavyarmor"));
        assertTrue(stockModule.hasHullMod("heavyarmor"));
    }
}
