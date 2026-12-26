package exiledsector.skills.npc.report;

import exiledsector.testkit.paper.PaperWeapon;
import exiledsector.testkit.paper.PaperWeaponType;
import exiledsector.testkit.paper.PaperWing;
import exiledsector.skills.npc.identity.NpcWeaponFamily;

final class NpcOffence {

    static final float MAGAZINE_SECONDS = 30f;
    private static final float MIN_REFIT_SECONDS = 1f;

    private NpcOffence() {
    }

    static boolean counts(PaperWeapon weapon) {
        return weapon.aim().ships() && !weapon.aim().pointDefense();
    }

    static NpcWeaponFamily familyOf(PaperWeapon weapon) {
        if (weapon.beam()) {
            return NpcWeaponFamily.BEAM;
        }
        return switch (weapon.type()) {
            case BALLISTIC -> NpcWeaponFamily.BALLISTIC;
            case ENERGY -> NpcWeaponFamily.NON_BEAM_ENERGY;
            case MISSILE -> NpcWeaponFamily.MISSILE;
        };
    }

    static float weight(PaperWeapon weapon) {
        return weight(weapon, MAGAZINE_SECONDS);
    }

    static float weight(PaperWeapon weapon, float magazineSeconds) {
        float nominalDps = weapon.nominalDps();
        if (!weapon.ammo().limited()) {
            return nominalDps;
        }
        float magazineDps = weapon.ammo().max() * damagePerRound(weapon) * weapon.critical().expectedDamageMult() / magazineSeconds;
        return Math.min(nominalDps, magazineDps + weapon.sustainedDps());
    }

    static float weight(PaperWing wing) {
        float fighterWeight = 0f;
        for (PaperWeapon weapon : wing.fighter().weapons()) {
            if (weapon.aim().ships()) {
                fighterWeight += weight(weapon, Math.max(MIN_REFIT_SECONDS, wing.refitSeconds()));
            }
        }
        return wing.fighters() * fighterWeight;
    }

    static float gain(PaperWeapon bare, PaperWeapon full) {
        float bareWeight = weight(bare);
        if (bareWeight <= 0f || bare.range() <= 0f) {
            return 0f;
        }
        float fluxRatio = bare.type() == PaperWeaponType.MISSILE || bare.fluxPerDamage() <= 0f || full.fluxPerDamage() <= 0f ? 1f
                : bare.fluxPerDamage() / full.fluxPerDamage();
        return weight(full) / bareWeight * (full.range() / bare.range()) * fluxRatio - 1f;
    }

    static float gain(PaperWing bare, PaperWing full) {
        float bareRate = bare.fighters() * bare.fighter().nominalDps() / bare.refitSeconds();
        if (bareRate <= 0f || full.refitSeconds() <= 0f) {
            return 0f;
        }
        return full.fighters() * full.fighter().nominalDps() / full.refitSeconds() / bareRate - 1f;
    }

    private static float damagePerRound(PaperWeapon weapon) {
        if (weapon.firing() instanceof PaperWeapon.Projectile projectile) {
            return projectile.damagePerProjectile();
        }
        if (weapon.firing() instanceof PaperWeapon.BurstBeam burstBeam) {
            return burstBeam.damagePerBurst();
        }
        return ((PaperWeapon.Beam) weapon.firing()).damagePerSecond();
    }
}
