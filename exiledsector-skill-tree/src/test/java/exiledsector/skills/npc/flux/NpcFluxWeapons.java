package exiledsector.skills.npc.flux;

import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.skills.npc.inflate.NpcOrdnance;
import exiledsector.testkit.TestWeaponSlot;
import exiledsector.testkit.TestWeaponSpec;

import java.util.Arrays;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

final class NpcFluxWeapons {

    final WeaponSpecAPI autocannon = categorised(TestWeaponSpec.weapon("autocannon").size(WeaponSize.MEDIUM).range(800f).damagePerShot(50f)
            .dps(100f).fluxPerDamage(0.5f).ordnancePoints(10f), "kinetic10");
    final WeaponSpecAPI heavyMauler = categorised(TestWeaponSpec.weapon("heavymauler").size(WeaponSize.MEDIUM).damageType(DamageType.HIGH_EXPLOSIVE)
            .range(1000f).damagePerShot(200f).dps(80f).fluxPerDamage(1f).ordnancePoints(12f), "he12");
    final WeaponSpecAPI lightAutocannon = categorised(TestWeaponSpec.weapon("lightautocannon").range(700f).damagePerShot(25f).dps(50f)
            .fluxPerDamage(0.4f).ordnancePoints(4f), "kinetic5");
    final WeaponSpecAPI blaster = categorised(TestWeaponSpec.weapon("blaster").type(WeaponType.ENERGY).damageType(DamageType.HIGH_EXPLOSIVE)
            .range(500f).damagePerShot(300f).dps(150f).fluxPerDamage(0.2f).ordnancePoints(6f), "energy6");
    final WeaponSpecAPI tacticalBeam = categorised(TestWeaponSpec.weapon("tacbeam").type(WeaponType.ENERGY).damageType(DamageType.FRAGMENTATION).beam()
            .range(1000f).dps(30f).fluxPerDamage(1f).ordnancePoints(6f), "beam6");
    final WeaponSpecAPI cheapBeam = categorised(TestWeaponSpec.weapon("cheapbeam").type(WeaponType.ENERGY).damageType(DamageType.FRAGMENTATION).beam()
            .range(900f).dps(20f).fluxPerDamage(0.5f).ordnancePoints(3f), "beam3");
    final WeaponSpecAPI pointDefenseLaser = categorised(TestWeaponSpec.weapon("pdlaser").type(WeaponType.ENERGY).damageType(DamageType.ENERGY)
            .beam().hints(AIHints.PD).range(400f).turnRate(60f).dps(100f).fluxPerDamage(0.4f).ordnancePoints(4f), "pd7");

    final WeaponSpecAPI swarmer = categorised(TestWeaponSpec.weapon("swarmer").type(WeaponType.MISSILE).missile(50f).range(1200f).dps(40f)
            .ordnancePoints(4f), "missile4");
    final WeaponSpecAPI unmeasurableGun = categorised(TestWeaponSpec.weapon("unmeasurable").range(700f).damagePerShot(25f).dps(50f)
            .fluxPerDamage(Float.NaN).ordnancePoints(2f), "kinetic5");

    List<WeaponSpecAPI> all() {
        return List.of(autocannon, heavyMauler, lightAutocannon, blaster, tacticalBeam, cheapBeam, pointDefenseLaser, swarmer, unmeasurableGun);
    }

    static WeaponSpecAPI categorised(TestWeaponSpec builder, String... categoryTags) {
        WeaponSpecAPI spec = builder.tags(categoryTags).build();
        List<String> categories = Arrays.stream(categoryTags).map(tag -> tag.replaceAll("\\d+$", "")).toList();
        when(spec.getAutofitCategory()).thenReturn(categories.get(0));
        when(spec.getAutofitCategoriesInPriorityOrder()).thenReturn(categories);
        return spec;
    }

    static WeaponSlotAPI slot(String slotId, WeaponType slotType, WeaponSize slotSize, float lengthwise, float sideways) {
        return slot(TestWeaponSlot.slot(slotId).type(slotType).size(slotSize).at(lengthwise, sideways), slotType, slotSize);
    }

    static WeaponSlotAPI builtInSlot(String slotId, WeaponType slotType, WeaponSize slotSize, float lengthwise, float sideways) {
        return slot(TestWeaponSlot.slot(slotId).type(slotType).size(slotSize).at(lengthwise, sideways).builtIn(), slotType, slotSize);
    }

    private static WeaponSlotAPI slot(TestWeaponSlot builder, WeaponType slotType, WeaponSize slotSize) {
        WeaponSlotAPI slot = builder.build();
        when(slot.weaponFits(any())).thenAnswer(call -> fits(slotType, slotSize, call.getArgument(0)));
        return slot;
    }

    private static boolean fits(WeaponType slotType, WeaponSize slotSize, WeaponSpecAPI weapon) {
        boolean typeFits = switch (slotType) {
            case UNIVERSAL -> true;
            case HYBRID -> weapon.getType() == WeaponType.BALLISTIC || weapon.getType() == WeaponType.ENERGY;
            default -> slotType == weapon.getType();
        };
        return typeFits && weapon.getSize().ordinal() <= slotSize.ordinal();
    }

    static final class HullOrdnance implements NpcOrdnance {

        @Override
        public float weaponCost(WeaponSpecAPI weapon, ShipVariantAPI variant) {
            return weapon.getOrdnancePointCost(null, null);
        }

        @Override
        public float spareOrdnance(ShipVariantAPI variant) {
            return variant.getHullSpec().getOrdnancePoints(null) - variant.computeOPCost(null);
        }

        @Override
        public void spendSpareOnFlux(ShipVariantAPI variant) {
            throw new UnsupportedOperationException("flux balance fills vents and capacitors itself");
        }
    }
}
