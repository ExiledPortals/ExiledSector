package exiledsector.ui.node;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillType;
import exiledsector.skills.TestTrees;
import exiledsector.skills.skilleffect.weapon.HardlightFocus;
import exiledsector.skills.skilleffect.weapon.WeaponSkillEffect;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestStats;
import exiledsector.ui.tooltip.TooltipTable;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class HardlightFocusTooltipTableTest {

    private static final SkillType HARDLIGHT_FOCUS = TestTrees.typeWithEffect("hardlight_focus", "Hardlight Focus", SkillTier.NOTABLE,
            WeaponSkillEffect.HARDLIGHT_FOCUS_BEAM_DAMAGE_MULT, 15f);

    private static WeaponSpecAPI weapon(String id, String name, WeaponSize size, boolean beam, float baseRange) {
        WeaponSpecAPI spec = mock(WeaponSpecAPI.class);
        when(spec.getWeaponId()).thenReturn(id);
        when(spec.getWeaponName()).thenReturn(name);
        when(spec.getSize()).thenReturn(size);
        when(spec.isBeam()).thenReturn(beam);
        when(spec.getMaxRange()).thenReturn(baseRange);
        return spec;
    }

    private static FleetMemberAPI member(float shipPercentPerStep, WeaponSpecAPI... fitted) {
        Map<String, WeaponSpecAPI> slots = new LinkedHashMap<>();
        for (int index = 0; index < fitted.length; index++) {
            slots.put("WS" + index, fitted[index]);
        }
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        when(variant.getFittedWeaponSlots()).thenReturn(slots.keySet());
        slots.forEach((slotId, spec) -> when(variant.getWeaponSpec(slotId)).thenReturn(spec));
        MutableShipStatsAPI stats = TestStats.create();
        stats.getDynamic().getMod(HardlightFocus.DAMAGE_PERCENT_PER_RANGE_KEY).modifyFlat("test", shipPercentPerStep);
        return TestMember.member().variant(variant).stats(stats).build();
    }

    private static List<List<String>> cells(TooltipTable table) {
        return table.rows().stream().map(TooltipTable.Row::cells).toList();
    }

    @Test
    void listsEachFittedBeamOnceWithItsRangeCutAndMoreDamageFromTheNodeMagnitude() {
        WeaponSpecAPI tachyon = weapon("tachyonlance", "Tachyon Lance", WeaponSize.LARGE, true, 1000f);
        WeaponSpecAPI phaseLance = weapon("phasebeam", "Phase Lance", WeaponSize.MEDIUM, true, 600f);
        WeaponSpecAPI paladin = weapon("guardian", "Paladin PD System", WeaponSize.LARGE, true, 750f);
        FleetMemberAPI member = member(0f, phaseLance, tachyon, paladin, tachyon, weapon("heavymauler", "Heavy Mauler", WeaponSize.MEDIUM, false, 1000f));

        List<TooltipTable> tables = HardlightFocusTooltipTable.forType(HARDLIGHT_FOCUS, member);

        assertEquals(1, tables.size());
        assertEquals(List.of(List.of("Tachyon Lance", "300", "22.5%"), List.of("Paladin PD System", "50", "3.8%"), List.of("Phase Lance", "0", "0%")),
                cells(tables.get(0)));
    }

    @Test
    void usesTheShipsOwnMagnitudeOnceItHasTheEffect() {
        FleetMemberAPI member = member(22.5f, weapon("tachyonlance", "Tachyon Lance", WeaponSize.LARGE, true, 1000f));

        assertEquals(List.of(List.of("Tachyon Lance", "300", "33.8%")), cells(HardlightFocusTooltipTable.forType(HARDLIGHT_FOCUS, member).get(0)));
    }

    @Test
    void showsNoTableForOtherNodesOrShipsWithoutBeams() {
        SkillType other = TestTrees.typeWithEffect("other", "Other", SkillTier.NOTABLE, WeaponSkillEffect.PROJECTILE_SPEED_PERCENT, 10f);
        WeaponSpecAPI tachyon = weapon("tachyonlance", "Tachyon Lance", WeaponSize.LARGE, true, 1000f);

        assertTrue(HardlightFocusTooltipTable.forType(other, member(0f, tachyon)).isEmpty());
        assertTrue(HardlightFocusTooltipTable.forType(HARDLIGHT_FOCUS, member(0f)).isEmpty());
        assertTrue(HardlightFocusTooltipTable.forType(null, member(0f, tachyon)).isEmpty());
    }
}
