package exiledsector.skills.npc.weapon;

import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.testkit.TestWeaponSpec;

public final class NpcSampleWeapons {

    private NpcSampleWeapons() {
    }

    public static WeaponSpecAPI vulcan() {
        return TestWeaponSpec.weapon("vulcan").damageType(DamageType.FRAGMENTATION).hints(AIHints.PD).range(250f).turnRate(75f)
                .damagePerShot(25f).dps(500f).fluxPerDamage(0.04f).build();
    }

    public static WeaponSpecAPI lightNeedler() {
        return TestWeaponSpec.weapon("lightneedler").range(700f).turnRate(20f).damagePerShot(50f).dps(150f).burst(750f, 0.7f)
                .fluxPerDamage(0.8f).build();
    }

    public static WeaponSpecAPI harpoon() {
        return TestWeaponSpec.weapon("harpoon").type(WeaponType.MISSILE).damageType(DamageType.HIGH_EXPLOSIVE).hints(AIHints.DO_NOT_AIM)
                .range(2500f).turnRate(30f).ammo(3, 0f).damagePerShot(750f).dps(750f).build();
    }

    public static WeaponSpecAPI antimatterBlaster() {
        return TestWeaponSpec.weapon("amblaster").type(WeaponType.ENERGY).damageType(DamageType.ENERGY).hints(AIHints.STRIKE)
                .range(400f).ammo(14, 0f).damagePerShot(1200f).dps(117f).fluxPerDamage(1.08f).build();
    }

    public static WeaponSpecAPI infraredPulseLaser() {
        return TestWeaponSpec.weapon("irpulse").type(WeaponType.ENERGY).damageType(DamageType.ENERGY).range(500f).damagePerShot(50f)
                .dps(214f).burst(150f, 0.2f).fluxPerDamage(1f).build();
    }

    public static WeaponSpecAPI lightMortar() {
        return TestWeaponSpec.weapon("lightmortar").damageType(DamageType.HIGH_EXPLOSIVE).range(600f).damagePerShot(110f).dps(137f)
                .fluxPerDamage(0.8f).build();
    }

    public static WeaponSpecAPI tacticalLaser() {
        return TestWeaponSpec.weapon("taclaser").type(WeaponType.ENERGY).damageType(DamageType.ENERGY).beam().range(750f).dps(75f)
                .fluxPerDamage(0.67f).build();
    }

    public static WeaponSpecAPI pointDefenseLaser() {
        return TestWeaponSpec.weapon("pdlaser").type(WeaponType.ENERGY).damageType(DamageType.ENERGY).beam().hints(AIHints.PD).range(400f)
                .turnRate(60f).dps(100f).fluxPerDamage(0.4f).build();
    }

    public static WeaponSpecAPI gravitonBeam() {
        return TestWeaponSpec.weapon("gravitonbeam").size(WeaponSize.MEDIUM).type(WeaponType.ENERGY).beam().range(1000f).turnRate(15f)
                .dps(100f).fluxPerDamage(0.75f).build();
    }

    public static WeaponSpecAPI heavyMauler() {
        return TestWeaponSpec.weapon("heavymauler").size(WeaponSize.MEDIUM).damageType(DamageType.HIGH_EXPLOSIVE).range(1000f)
                .damagePerShot(200f).dps(120f).burst(600f, 0.6f).fluxPerDamage(1f).build();
    }

    public static WeaponSpecAPI pulseLaser() {
        return TestWeaponSpec.weapon("pulselaser").size(WeaponSize.MEDIUM).type(WeaponType.ENERGY).damageType(DamageType.ENERGY)
                .range(600f).damagePerShot(50f).dps(150f).fluxPerDamage(1.1f).build();
    }

    public static WeaponSpecAPI heavyAutocannon() {
        return TestWeaponSpec.weapon("heavyac").size(WeaponSize.MEDIUM).range(800f).damagePerShot(40f).dps(120f).burst(80f, 0.1f)
                .fluxPerDamage(0.9f).build();
    }

    public static WeaponSpecAPI sabotPod() {
        return TestWeaponSpec.weapon("sabotpod").size(WeaponSize.MEDIUM).type(WeaponType.MISSILE).hints(AIHints.GUIDED_POOR).range(1200f)
                .ammo(12, 0f).damagePerShot(100f).dps(22f).burst(200f, 0.25f).build();
    }

    public static WeaponSpecAPI heavyBurstLaser() {
        return TestWeaponSpec.weapon("heavyburst").size(WeaponSize.MEDIUM).type(WeaponType.ENERGY).damageType(DamageType.ENERGY).beam()
                .hints(AIHints.PD, AIHints.ANTI_FTR).range(600f).turnRate(60f).dps(150f).burst(200f, 1f).fluxPerDamage(0.7f).build();
    }

    public static WeaponSpecAPI ionBeam() {
        return TestWeaponSpec.weapon("ionbeam").size(WeaponSize.MEDIUM).type(WeaponType.ENERGY).damageType(DamageType.ENERGY).beam()
                .range(1000f).dps(50f).emp(0f, 400f).fluxPerDamage(3f).build();
    }
}
