package exiledsector.skills.npc.ship;

import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.SpecTraits;
import exiledsector.data.EnumKeys;
import exiledsector.skills.HullSizeTable;
import exiledsector.skills.tags.ShipProfile;
import exiledsector.skills.tags.WeaponKind;

public enum NpcRoleFact {
    BALLISTIC_SHARE,
    ENERGY_SHARE,
    NON_BEAM_ENERGY_SHARE,
    BEAM_SHARE,
    MISSILE_SHARE,
    POINT_DEFENSE_SHARE,
    FIGHTER_BAYS,
    NON_BOMBER_WINGS,
    ESCORT_WINGS,
    ROAMING_WINGS,
    SHIELD,
    NO_SHIELD,
    HEAVY_ARMOUR,
    PHASE,
    FLAGSHIP,
    SMALL_HULL,
    LARGE_HULL,
    CAPITAL,
    NO_LARGE_BALLISTIC_SLOT,
    BALLISTIC_HALF,
    ENERGY_HALF,
    BEAM_THIRD,
    MISSILE_HALF,
    SMALL_TURRETS,
    PROJECTILE_SHARE,
    SLOW_PROJECTILES,
    NO_PROJECTILES,
    RECOIL_SPREAD,
    NO_RECOIL_SPREAD,
    LOW_HIT_STRENGTH,
    REGENERATING_GUN_AMMO,
    NO_GUN_AMMO,
    NO_GUN_AMMO_REGENERATION,
    REGENERATING_MISSILES,
    NO_REGENERATING_MISSILES,
    LIMITED_AMMO_MISSILES,
    UNGUIDED_MISSILES,
    FLUX_STRAINED,
    FLUX_COMFORTABLE;

    public static final int FULL_FIGHTER_BAYS = 3;
    static final float BOMBER_MAJORITY = 0.5f;
    static final float ESCORT_MAJORITY = 0.5f;
    static final float MAIN_FAMILY_SHARE = 0.5f;
    static final float MAIN_BEAM_SHARE = 1f / 3f;
    private static final HullSizeTable HEAVY_ARMOUR_THRESHOLD = new HullSizeTable(Float.MAX_VALUE, 250f, 600f, 1000f, 1400f, Float.MAX_VALUE);

    public String id() {
        return EnumKeys.key(this);
    }

    public static NpcRoleFact byId(String id) {
        return EnumKeys.byId(values(), NpcRoleFact::id, id);
    }

    public static boolean heavilyArmoured(ShipProfile profile) {
        return profile.baseArmor() >= HEAVY_ARMOUR_THRESHOLD.of(profile.hullSize());
    }

    public static float heavyArmourRatio(ShipProfile profile) {
        return profile.baseArmor() / HEAVY_ARMOUR_THRESHOLD.of(profile.hullSize());
    }

    public float valueFor(ShipProfile profile, NpcWeaponShare weaponShare) {
        HullSize hullSize = profile.hullSize();
        NpcFitFacts fit = weaponShare.fitFacts();
        return switch (this) {
            case BALLISTIC_SHARE -> weaponShare.of(WeaponKind.BALLISTIC);
            case ENERGY_SHARE -> weaponShare.of(WeaponKind.ENERGY);
            case NON_BEAM_ENERGY_SHARE -> weaponShare.of(WeaponKind.NON_BEAM_ENERGY);
            case BEAM_SHARE -> weaponShare.of(WeaponKind.OFFENSIVE_BEAM);
            case MISSILE_SHARE -> weaponShare.of(WeaponKind.MISSILE);
            case POINT_DEFENSE_SHARE -> weaponShare.pointDefenseShare();
            case FIGHTER_BAYS -> Math.min(1f, profile.fighterBays() / (float) FULL_FIGHTER_BAYS);
            case NON_BOMBER_WINGS -> profile.fighterBays() > 0 && weaponShare.bomberWingShare() <= BOMBER_MAJORITY ? 1f : 0f;
            case ESCORT_WINGS -> profile.fighterBays() > 0 && weaponShare.escortWingShare() > ESCORT_MAJORITY ? 1f : 0f;
            case ROAMING_WINGS -> profile.fighterBays() > 0 && weaponShare.escortWingShare() <= ESCORT_MAJORITY ? 1f : 0f;
            case SHIELD -> isShielded(profile) ? 1f : 0f;
            case NO_SHIELD -> isShielded(profile) ? 0f : 1f;
            case HEAVY_ARMOUR -> heavilyArmoured(profile) ? 1f : 0f;
            case PHASE -> profile.allowsPhaseNodes() || profile.shieldType() == ShieldType.PHASE ? 1f : 0f;
            case FLAGSHIP -> profile.flagship() ? 1f : 0f;
            case SMALL_HULL -> hullSize == HullSize.FRIGATE || hullSize == HullSize.DESTROYER ? 1f : 0f;
            case LARGE_HULL -> hullSize == HullSize.CRUISER || hullSize == HullSize.CAPITAL_SHIP ? 1f : 0f;
            case CAPITAL -> hullSize == HullSize.CAPITAL_SHIP || profile.station() ? 1f : 0f;
            case NO_LARGE_BALLISTIC_SLOT -> holds(!profile.largeBallisticSlot());
            case BALLISTIC_HALF -> holds(weaponShare.of(WeaponKind.BALLISTIC) >= MAIN_FAMILY_SHARE);
            case ENERGY_HALF -> holds(weaponShare.of(WeaponKind.ENERGY) >= MAIN_FAMILY_SHARE);
            case BEAM_THIRD -> holds(weaponShare.of(WeaponKind.OFFENSIVE_BEAM) >= MAIN_BEAM_SHARE);
            case MISSILE_HALF -> holds(weaponShare.of(WeaponKind.MISSILE) >= MAIN_FAMILY_SHARE);
            case SMALL_TURRETS -> holds(fit.smallTurrets());
            case PROJECTILE_SHARE -> fit.projectileShare();
            case SLOW_PROJECTILES -> holds(fit.slowProjectiles());
            case NO_PROJECTILES -> holds(fit.noProjectiles());
            case RECOIL_SPREAD -> holds(fit.recoilSpread());
            case NO_RECOIL_SPREAD -> holds(fit.noRecoilSpread());
            case LOW_HIT_STRENGTH -> holds(fit.lowHitStrength());
            case REGENERATING_GUN_AMMO -> holds(fit.regeneratingGunAmmo());
            case NO_GUN_AMMO -> holds(fit.noGunAmmo());
            case NO_GUN_AMMO_REGENERATION -> holds(fit.noGunAmmoRegeneration());
            case REGENERATING_MISSILES -> holds(fit.regeneratingMissiles());
            case NO_REGENERATING_MISSILES -> holds(fit.noRegeneratingMissiles());
            case LIMITED_AMMO_MISSILES -> holds(fit.limitedAmmoMissiles());
            case UNGUIDED_MISSILES -> holds(fit.unguidedMissiles());
            case FLUX_STRAINED -> holds(fit.fluxStrained());
            case FLUX_COMFORTABLE -> holds(fit.fluxComfortable());
        };
    }

    private static float holds(boolean fact) {
        return fact ? 1f : 0f;
    }

    private static boolean isShielded(ShipProfile profile) {
        return SpecTraits.hasShields(profile.shieldType());
    }
}
