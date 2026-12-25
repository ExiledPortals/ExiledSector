package exiledsector.ui.inspect;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import com.fs.starfarer.api.ui.LabelAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import exiledsector.effectsource.module.ModuleShareSetting;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.StatBaseline;
import exiledsector.skills.TestTrees;
import exiledsector.skills.skilleffect.defense.DefenseSkillEffect;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import exiledsector.ui.SkillTreePanelStyle;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.mockito.Mockito;

import java.awt.Color;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ShipTreeSummaryRendererTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    private TooltipMakerAPI info;
    private LabelAPI label;
    private FleetMemberAPI member;
    private ShipSkillData data;

    @BeforeEach
    void setUp() {
        game.settings();
        SkillNode root = TestTrees.root("root_1", "Low Tech");
        SkillNode armor = TestTrees.node("heavy_armor_1", TestTrees.typeWithEffect("heavyarmor", "Heavy Armor", SkillTier.NOTABLE,
                DefenseSkillEffect.HULL_PERCENT, 10f), "root_1");
        data = TestTrees.allocated(root, armor);

        info = mock(TooltipMakerAPI.class);
        label = mock(LabelAPI.class);
        when(info.addPara(anyString(), anyFloat(), (Color) any(), any(String[].class))).thenReturn(label);
        when(info.addPara(anyString(), anyFloat(), (Color) any(), (Color) any(), any(String[].class))).thenReturn(label);
        member = TestMember.of(HullSize.CRUISER);
    }

    @Test
    void showsLevelBuildThemesStartAndNodeCountOnOneLine() {
        ShipTreeSummaryRenderer.render(info, member, shipTree(data, List.of("ballistic", "armour"), 1f), 5f);

        verify(info).addPara(eq("%s"), eq(5f), (Color) any(), (Color) any(), eq("Level 1  |  Ballistic / Armor build  |  Low Tech start  |  1 node"));
    }

    @Test
    void leavesTheBuildOutWhenTheTreeHasNoThemes() {
        ShipTreeSummaryRenderer.render(info, member, shipTree(data, List.of(), 1f), 5f);

        verify(info).addPara(eq("%s"), eq(5f), (Color) any(), (Color) any(), eq("Level 1  |  Low Tech start  |  1 node"));
    }

    @Test
    void highlightsNotableNamesAndColoursBonusNumbers() {
        ShipTreeSummaryRenderer.render(info, member, shipTree(data, List.of("ballistic", "armour"), 1f), 5f);

        verify(info).addPara(eq("%s"), anyFloat(), (Color) any(), (Color) any(), eq("Notables and keystones: Heavy Armor"));
        verify(label).setHighlight("Heavy Armor");
        verify(info).addPara(eq("%s"), anyFloat(), (Color) any(), (Color) any(), eq("    - " + DefenseSkillEffect.HULL_PERCENT.description(10f).plain()));
        verify(label).setHighlightColors(SkillTreePanelStyle.POSITIVE_STAT_COLOR);
    }

    @Test
    void shipsWithModuleSlotsShowTheModuleShareUnlessItIsOff() {
        WeaponSlotAPI moduleSlot = mock(WeaponSlotAPI.class);
        when(moduleSlot.isStationModule()).thenReturn(true);
        when(member.getHullSpec().getAllWeaponSlotsCopy()).thenReturn(List.of(moduleSlot));
        String shareLine = "This ship's modules have 30% of its flux, hull, armor and weapon bonuses.";

        game.luna().set(ModuleShareSetting.FIELD_ID, 30);
        ShipTreeSummaryRenderer.render(info, member, shipTree(data, List.of(), 1f), 5f);
        verify(info).addPara(eq("%s"), anyFloat(), (Color) any(), (Color) any(), eq(shareLine));

        game.luna().set(ModuleShareSetting.FIELD_ID, 0);
        ShipTreeSummaryRenderer.render(info, member, shipTree(data, List.of(), 1f), 5f);
        verify(info, Mockito.times(1)).addPara(eq("%s"), anyFloat(), (Color) any(), (Color) any(), eq(shareLine));
    }

    @Test
    void stationsShowTheStationModuleShare() {
        WeaponSlotAPI moduleSlot = mock(WeaponSlotAPI.class);
        when(moduleSlot.isStationModule()).thenReturn(true);
        when(member.getHullSpec().getAllWeaponSlotsCopy()).thenReturn(List.of(moduleSlot));
        when(member.isStation()).thenReturn(true);
        game.luna().set(ModuleShareSetting.FIELD_ID, 30);

        ShipTreeSummaryRenderer.render(info, member, shipTree(data, List.of(), 1f), 5f);

        verify(info).addPara(eq("%s"), anyFloat(), (Color) any(), (Color) any(),
                eq("This ship's modules share its flux, hull, armor and weapon bonuses."));
    }

    @Test
    void shipsWithoutModuleSlotsNeverShowTheModuleShare() {
        when(member.getHullSpec().getAllWeaponSlotsCopy()).thenReturn(List.of());
        game.luna().set(ModuleShareSetting.FIELD_ID, 30);
        ShipTreeSummaryRenderer.render(info, member, shipTree(data, List.of(), 1f), 5f);

        game.luna().set(ModuleShareSetting.FIELD_ID, ModuleShareSetting.MAX_PERCENT);
        ShipTreeSummaryRenderer.render(info, member, shipTree(data, List.of(), 1f), 5f);

        verify(info, Mockito.never()).addPara(eq("%s"), anyFloat(), (Color) any(), (Color) any(), contains("This ship's modules"));
    }

    @Test
    void scaledNpcTreesShowTheMultiplierAndTheScaledBonuses() {
        ShipTreeSummaryRenderer.render(info, member, shipTree(data, List.of(), 2.5f), 5f);

        verify(info).addPara(eq("%s"), eq(5f), (Color) any(), (Color) any(), eq("Level 1  |  Low Tech start  |  1 node  |  2.5x bonuses"));
        verify(info).addPara(eq("%s"), anyFloat(), (Color) any(), (Color) any(), eq("    - " + DefenseSkillEffect.HULL_PERCENT.description(25f).plain()));
    }

    private static ShipTreeLookup.ShipTree shipTree(ShipSkillData skillData, List<String> buildThemes, float bonusScale) {
        return new ShipTreeLookup.ShipTree(skillData, buildThemes, bonusScale, null, StatBaseline.NONE);
    }
}
