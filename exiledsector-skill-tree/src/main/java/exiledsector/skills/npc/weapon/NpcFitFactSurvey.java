package exiledsector.skills.npc.weapon;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.npc.ship.NpcFitFacts;
import exiledsector.skills.npc.ship.NpcWeaponShare;

import java.util.ArrayList;
import java.util.List;

public final class NpcFitFactSurvey {

    static final float SLOW_PROJECTILE_SPEED = 800f;
    static final float LOW_HIT_STRENGTH_PERCENTILE = 0.35f;
    static final String DISSIPATION_PER_VENT_SETTING = "dissipationPerVent";

    public record FittedWeapon(String weaponId, boolean smallTurret, boolean builtIn) {
    }

    private static final class Tally {

        private float fitted;
        private float projectile;
        private float slowProjectile;
        private float recoilSpread;
        private float perHitWeapon;
        private float lowHitStrength;
        private float gun;
        private float gunAmmo;
        private float regeneratingGun;
        private float missile;
        private float regeneratingMissile;
        private float limitedAmmoMissile;
        private float unguidedMissile;
        private float smallTurret;
        private float weaponFluxPerSecond;

        void add(NpcWeaponProfile profile, FittedWeapon weapon) {
            float mountWeight = NpcWeaponShare.mountWeight(profile.size());
            NpcFireTraits fire = profile.fire();
            fitted += mountWeight;
            smallTurret += weapon.smallTurret() ? mountWeight : 0f;
            recoilSpread += fire.recoilSpread() ? mountWeight : 0f;
            regeneratingMissile += prefabricable(fire, weapon) ? mountWeight : 0f;
            if (!fire.pointDefense()) {
                weaponFluxPerSecond += fire.sustainedFluxPerSecond();
            }
            if (fire.countsHitStrength() && fire.hitStrengthPercentile() > 0f) {
                perHitWeapon += mountWeight;
                lowHitStrength += fire.hitStrengthPercentile() < LOW_HIT_STRENGTH_PERCENTILE ? mountWeight : 0f;
            }
            if (profile.family() == NpcWeaponFamily.MISSILE) {
                addMissile(profile, mountWeight);
            } else {
                addGun(fire, mountWeight);
            }
        }

        private static boolean prefabricable(NpcFireTraits fire, FittedWeapon weapon) {
            return fire.missileType() && !weapon.builtIn() && fire.regeneratesAmmo();
        }

        private void addMissile(NpcWeaponProfile profile, float mountWeight) {
            missile += mountWeight;
            limitedAmmoMissile += profile.limitedAmmo() ? mountWeight : 0f;
            unguidedMissile += profile.guided() ? 0f : mountWeight;
        }

        private void addGun(NpcFireTraits fire, float mountWeight) {
            gun += mountWeight;
            gunAmmo += fire.usesAmmo() ? mountWeight : 0f;
            regeneratingGun += fire.regeneratesAmmo() ? mountWeight : 0f;
            if (fire.projectileSpeed() > 0f) {
                projectile += mountWeight;
                slowProjectile += fire.projectileSpeed() < SLOW_PROJECTILE_SPEED ? mountWeight : 0f;
            }
        }

        NpcFitFacts.Weights weights() {
            return new NpcFitFacts.Weights(fitted, projectile, slowProjectile, recoilSpread, perHitWeapon, lowHitStrength, gun, gunAmmo,
                    regeneratingGun, missile, regeneratingMissile, limitedAmmoMissile, unguidedMissile, smallTurret);
        }
    }

    private NpcFitFactSurvey() {
    }

    public static NpcWeaponShare shareOf(ShipVariantAPI variant) {
        return NpcWeaponShare.of(variant).withFitFacts(of(variant));
    }

    public static NpcFitFacts of(ShipVariantAPI variant) {
        if (variant == null) {
            return NpcFitFacts.NONE;
        }
        List<FittedWeapon> weapons = new ArrayList<>();
        if (variant.getFittedWeaponSlots() != null) {
            for (String slotId : variant.getFittedWeaponSlots()) {
                WeaponSpecAPI spec = variant.getWeaponSpec(slotId);
                WeaponSlotAPI slot = variant.getSlot(slotId);
                if (spec != null) {
                    weapons.add(new FittedWeapon(spec.getWeaponId(), isSmallTurret(slot), slot != null && slot.isBuiltIn()));
                }
            }
        }
        NpcFitFacts weaponFacts = of(weapons, 0f);
        if (!weaponFacts.surveyed()) {
            return weaponFacts;
        }
        return new NpcFitFacts(true, weaponFacts.weights(), weaponFacts.weaponFluxPerSecond(), fluxDissipationOf(variant));
    }

    public static NpcFitFacts of(List<FittedWeapon> weapons, float fluxDissipation) {
        Tally tally = new Tally();
        for (FittedWeapon weapon : weapons) {
            NpcWeaponProfile profile = NpcWeaponProfiles.of(weapon.weaponId());
            if (profile != null) {
                tally.add(profile, weapon);
            }
        }
        if (tally.fitted <= 0f) {
            return NpcFitFacts.NONE;
        }
        return new NpcFitFacts(true, tally.weights(), tally.weaponFluxPerSecond, fluxDissipation);
    }

    private static float fluxDissipationOf(ShipVariantAPI variant) {
        ShipHullSpecAPI hullSpec = variant.getHullSpec();
        float hullDissipation = hullSpec == null ? 0f : Math.max(0f, hullSpec.getFluxDissipation());
        return hullDissipation + Math.max(0, variant.getNumFluxVents()) * Global.getSettings().getFloat(DISSIPATION_PER_VENT_SETTING);
    }

    private static boolean isSmallTurret(WeaponSlotAPI slot) {
        return slot != null && slot.isTurret() && slot.getSlotSize() == WeaponSize.SMALL;
    }
}
