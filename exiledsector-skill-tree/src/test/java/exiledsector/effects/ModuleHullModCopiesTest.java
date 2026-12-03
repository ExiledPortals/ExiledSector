package exiledsector.effects;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.loading.VariantSource;
import exiledsector.skills.AllocatedNode;
import exiledsector.skills.ShipSkillData;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillType;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.skilleffect.SkillEffect;
import lunalib.lunaSettings.LunaSettings;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ModuleHullModCopiesTest {

    private MockedStatic<LunaSettings> lunaSettings;

    @BeforeEach
    void mockSettings() {
        lunaSettings = Mockito.mockStatic(LunaSettings.class);
        lunaSettings.when(() -> LunaSettings.getInt("exiledSector", ModuleShareSetting.FIELD_ID)).thenReturn(null);
        lunaSettings.when(() -> LunaSettings.getInt("exiledSector", ModuleShareSetting.STATION_FIELD_ID)).thenReturn(null);
    }

    @AfterEach
    void closeSettings() {
        lunaSettings.close();
    }

    private static AllocatedNode node(String typeId, String hullModId, String effectName, float magnitude) {
        SkillType type = new SkillType.Builder(typeId, typeId, "icon.png", SkillTier.SMALL)
                .phantomHullModIds(List.of(hullModId))
                .effects(List.of(new SkillTypeEffect(SkillEffect.byName(effectName), magnitude)))
                .build();
        SkillNode skillNode = mock(SkillNode.class);
        when(skillNode.getType()).thenReturn(type);
        when(skillNode.getId()).thenReturn(typeId + "_1");
        return new AllocatedNode(skillNode, type);
    }

    private static AllocatedNode heavyArmor() {
        return node("heavy_armor", "heavyarmor", "ARMOR_FLAT", 400f);
    }

    private static ShipVariantAPI withHullMods(ShipVariantAPI variant, String... hullModIds) {
        Set<String> hullMods = new LinkedHashSet<>(List.of(hullModIds));
        when(variant.hasHullMod(anyString())).thenAnswer(invocation -> hullMods.contains(invocation.<String>getArgument(0)));
        doAnswer(invocation -> hullMods.remove(invocation.<String>getArgument(0))).when(variant).removeMod(anyString());
        doAnswer(invocation -> hullMods.add(invocation.<String>getArgument(0))).when(variant).addMod(anyString());
        return variant;
    }

    private static boolean removeFrom(ShipVariantAPI module, AllocatedNode... nodes) {
        FleetMemberAPI parentMember = mock(FleetMemberAPI.class);
        when(parentMember.getId()).thenReturn("parent");
        ShipVariantAPI parentVariant = ModuleVariants.parent(VariantSource.REFIT, Map.of("WS0001", module));
        return ModuleHullModCopies.remove(parentMember, parentVariant, new ShipSkillData(), List.of(nodes));
    }

    @Test
    void aHullModTheParentsTreeProvidesIsTakenOffItsModulesWithANotice() {
        ShipVariantAPI module = withHullMods(ModuleVariants.linkedModule("parent"), "heavyarmor");

        assertTrue(removeFrom(module, heavyArmor()));

        assertFalse(module.hasHullMod("heavyarmor"));
        assertTrue(module.hasHullMod(SkillConflictWarningHullMod.ID));
        assertEquals(new SkillConflictWarnings.Removal("heavyarmor", "heavy_armor"), SkillConflictWarnings.get(module));
    }

    @Test
    void aHullModTheNodeOnlyConflictsWithStays() {
        SkillType type = new SkillType.Builder("targeting_core", "targeting_core", "icon.png", SkillTier.SMALL)
                .phantomHullModIds(List.of("dedicated_targeting_core")).exclusiveHullModIds(List.of("targetingunit"))
                .effects(List.of(new SkillTypeEffect(SkillEffect.byName("BALLISTIC_WEAPON_RANGE_PERCENT"), 40f))).build();
        SkillNode skillNode = mock(SkillNode.class);
        when(skillNode.getType()).thenReturn(type);
        when(skillNode.getId()).thenReturn("targeting_core_1");
        ShipVariantAPI module = withHullMods(ModuleVariants.linkedModule("parent"), "targetingunit");

        assertFalse(removeFrom(module, new AllocatedNode(skillNode, type)));
        assertTrue(module.hasHullMod("targetingunit"));
    }

    @Test
    void belowAFullShareModulesKeepTheirOwnCopy() {
        lunaSettings.when(() -> LunaSettings.getInt("exiledSector", ModuleShareSetting.FIELD_ID)).thenReturn(50);
        ShipVariantAPI module = withHullMods(ModuleVariants.linkedModule("parent"), "heavyarmor");

        assertFalse(removeFrom(module, heavyArmor()));
        assertTrue(module.hasHullMod("heavyarmor"));
    }

    @Test
    void aNodeThatGivesModulesNothingLeavesTheirHullModsAlone() {
        ShipVariantAPI module = withHullMods(ModuleVariants.linkedModule("parent"), "augmentedengines");

        assertFalse(removeFrom(module, node("engines", "augmentedengines", "TOP_SPEED_PERCENT", 20f)));
        assertTrue(module.hasHullMod("augmentedengines"));
    }

    @Test
    void aBuiltInCopyStays() {
        ShipVariantAPI module = withHullMods(ModuleVariants.linkedModule("parent"), "heavyarmor");
        module.addPermaMod("heavyarmor");

        assertFalse(removeFrom(module, heavyArmor()));
        assertTrue(module.hasHullMod("heavyarmor"));
    }

    @Test
    void modulesThatDontShareThisParentsTreeAreLeftAlone() {
        ShipVariantAPI otherParentsModule = withHullMods(ModuleVariants.linkedModule("other"), "heavyarmor");
        ShipVariantAPI stockModule = withHullMods(ModuleVariants.variant(VariantSource.STOCK), "heavyarmor");
        stockModule.addTag(ModuleLinks.PARENT_TAG_PREFIX + "parent");

        assertFalse(removeFrom(otherParentsModule, heavyArmor()));
        assertFalse(removeFrom(stockModule, heavyArmor()));
        assertTrue(otherParentsModule.hasHullMod("heavyarmor"));
        assertTrue(stockModule.hasHullMod("heavyarmor"));
    }
}
