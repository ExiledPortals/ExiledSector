package exiledsector.ui.node;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.WeaponAPI.DerivedWeaponStatsAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillType;
import exiledsector.skills.TestTrees;
import exiledsector.skills.skilleffect.onhit.OnHitSkillEffect;
import exiledsector.skills.skilleffect.onhit.RiftStrike;
import exiledsector.skills.skilleffect.weapon.BallisticAsEnergy;
import exiledsector.skills.skilleffect.weapon.RiftExplosions;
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

class RiftStrikeTooltipTableTest {

    private static final SkillType RIFT_HARMONICS = TestTrees.typeWithEffect("rift_harmonics", "Rift Harmonics", SkillTier.NOTABLE,
            OnHitSkillEffect.RIFT_STRIKE_CHANCE_PERCENT, 30f);

    private static WeaponSpecAPI weapon(String id, String name, WeaponType type, boolean beam, float damagePerShot) {
        WeaponSpecAPI spec = mock(WeaponSpecAPI.class);
        DerivedWeaponStatsAPI derived = mock(DerivedWeaponStatsAPI.class);
        when(derived.getDamagePerShot()).thenReturn(damagePerShot);
        when(spec.getDerivedStats()).thenReturn(derived);
        when(spec.getWeaponId()).thenReturn(id);
        when(spec.getWeaponName()).thenReturn(name);
        when(spec.getType()).thenReturn(type);
        when(spec.isBeam()).thenReturn(beam);
        return spec;
    }

    private static FleetMemberAPI member(float increasedRiftDamagePercent, boolean ballisticCountsAsEnergy, WeaponSpecAPI... fitted) {
        Map<String, WeaponSpecAPI> slots = new LinkedHashMap<>();
        for (int index = 0; index < fitted.length; index++) {
            slots.put("WS" + index, fitted[index]);
        }
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        when(variant.getFittedWeaponSlots()).thenReturn(slots.keySet());
        slots.forEach((slotId, spec) -> when(variant.getWeaponSpec(slotId)).thenReturn(spec));
        MutableShipStatsAPI stats = TestStats.create();
        stats.getDynamic().getMod(RiftExplosions.DAMAGE_PERCENT_KEY).modifyFlat("test", increasedRiftDamagePercent);
        stats.getDynamic().getMod(BallisticAsEnergy.KEY).modifyFlat("test", ballisticCountsAsEnergy ? 1f : 0f);
        return TestMember.member().variant(variant).stats(stats).build();
    }

    private static String riftDamage(WeaponSpecAPI spec, float increasedRiftDamagePercent) {
        return String.valueOf(Math.round(RiftStrike.riftDamage(spec, increasedRiftDamagePercent)));
    }

    private static List<List<String>> cells(TooltipTable table) {
        return table.rows().stream().map(TooltipTable.Row::cells).toList();
    }

    @Test
    void listsEachFittedRiftWeaponOnceWithItsRiftDamageIncludingIncreases() {
        WeaponSpecAPI pulse = weapon("pulselaser", "Pulse Laser", WeaponType.ENERGY, false, 100f);
        WeaponSpecAPI blaster = weapon("heavyblaster", "Heavy Blaster", WeaponType.ENERGY, false, 500f);
        WeaponSpecAPI ion = weapon("ioncannon", "Ion Cannon", WeaponType.ENERGY, false, 25f);
        FleetMemberAPI member = member(20f, false, pulse, blaster, pulse, ion, weapon("tachyonlance", "Tachyon Lance", WeaponType.ENERGY, true, 0f),
                weapon("heavymauler", "Heavy Mauler", WeaponType.BALLISTIC, false, 200f));

        List<TooltipTable> tables = RiftStrikeTooltipTable.forType(RIFT_HARMONICS, member);

        assertEquals(1, tables.size());
        assertEquals(List.of(List.of("Heavy Blaster", riftDamage(blaster, 20f)), List.of("Pulse Laser", riftDamage(pulse, 20f)),
                List.of("Ion Cannon", riftDamage(ion, 20f))), cells(tables.get(0)));
    }

    @Test
    void ballisticWeaponsAreListedWhileTheyCountAsEnergy() {
        WeaponSpecAPI mauler = weapon("heavymauler", "Heavy Mauler", WeaponType.BALLISTIC, false, 200f);
        FleetMemberAPI member = member(0f, true, mauler);

        assertEquals(List.of(List.of("Heavy Mauler", riftDamage(mauler, 0f))), cells(RiftStrikeTooltipTable.forType(RIFT_HARMONICS, member).get(0)));
    }

    @Test
    void beamWeaponsAreListedWithTheirDamagePerSecondWhileBeamsTriggerRifts() {
        WeaponSpecAPI lance = weapon("tachyonlance", "Tachyon Lance", WeaponType.ENERGY, true, 0f);
        when(lance.getDerivedStats().getDps()).thenReturn(400f);
        WeaponSpecAPI pulse = weapon("pulselaser", "Pulse Laser", WeaponType.ENERGY, false, 100f);
        FleetMemberAPI member = member(0f, false, lance, pulse);
        member.getStats().getDynamic().getMod(RiftStrike.BEAM_CHANCE_PERCENT_KEY).modifyFlat("test", 30f);

        assertEquals(List.of(List.of("Tachyon Lance", riftDamage(lance, 0f)), List.of("Pulse Laser", riftDamage(pulse, 0f))),
                cells(RiftStrikeTooltipTable.forType(RIFT_HARMONICS, member).get(0)));
    }

    @Test
    void otherTypesAndShipsWithoutRiftWeaponsGetNoTable() {
        SkillType other = TestTrees.type("other", "Other", SkillTier.SMALL).build();
        WeaponSpecAPI pulse = weapon("pulselaser", "Pulse Laser", WeaponType.ENERGY, false, 100f);

        assertTrue(RiftStrikeTooltipTable.forType(other, member(0f, false, pulse)).isEmpty());
        assertTrue(RiftStrikeTooltipTable.forType(RIFT_HARMONICS, member(0f, false)).isEmpty());
        assertTrue(RiftStrikeTooltipTable.forType(null, member(0f, false, pulse)).isEmpty());
    }
}
