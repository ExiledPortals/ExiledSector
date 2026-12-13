package exiledsector.skills.npc.ship;

import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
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
    CAPITAL;

    public static final int FULL_FIGHTER_BAYS = 3;
    static final float BOMBER_MAJORITY = 0.5f;
    static final float ESCORT_MAJORITY = 0.5f;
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
        };
    }

    private static boolean isShielded(ShipProfile profile) {
        return profile.shieldType() == ShieldType.FRONT || profile.shieldType() == ShieldType.OMNI;
    }
}
