package exiledsector.skills.tags;

import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import exiledsector.data.EnumKeys;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

public enum ShipRequirement {
    SHIELDS("req_shields", profile -> profile.shieldType() == ShieldType.FRONT || profile.shieldType() == ShieldType.OMNI),
    NO_SHIELDS("req_no_shields", profile -> profile.shieldType() == ShieldType.NONE),
    FRONT_SHIELD("req_front_shield", profile -> profile.shieldType() == ShieldType.FRONT),
    OMNI_SHIELD("req_omni_shield", profile -> profile.shieldType() == ShieldType.OMNI),
    PHASE("req_phase", ShipProfile::allowsPhaseNodes),
    NO_PHASE(NodeRequirements.NO_PHASE, profile -> !profile.allowsPhaseNodes()),
    STRIKECRAFT_BAYS("req_strikecraft_bays", profile -> profile.fighterBays() > 0),
    NO_STRIKECRAFT_BAYS("req_no_strikecraft_bays", profile -> profile.fighterBays() <= 0),
    BALLISTIC("req_ballistic", carries(WeaponKind.BALLISTIC)),
    MISSILE("req_missile", carries(WeaponKind.MISSILE)),
    ENERGY("req_energy", carries(WeaponKind.ENERGY)),
    BEAM("req_beam", carries(WeaponKind.BEAM)),
    OFFENSIVE_BEAM("req_offensive_beam", carries(WeaponKind.OFFENSIVE_BEAM)),
    NON_BEAM_ENERGY("req_non_beam_energy", carries(WeaponKind.NON_BEAM_ENERGY)),
    FLAGSHIP("req_flagship", ShipProfile::flagship),
    CREWED(NodeRequirements.CREWED, profile -> !profile.automated()),
    AUTOMATED(NodeRequirements.AUTOMATED, ShipProfile::automated),
    UNSCRIPTED_HULL(NodeRequirements.UNSCRIPTED_HULL, profile -> !profile.scriptedHull()),
    CAMPAIGN_ONLY("campaign_only", profile -> false),
    PLAYER_ONLY("player_only", profile -> false);

    private static final Map<String, ShipRequirement> BY_TAG = EnumKeys.index(values(), ShipRequirement::tag);

    private final String tag;
    private final Predicate<ShipProfile> metBy;

    ShipRequirement(String tag, Predicate<ShipProfile> metBy) {
        this.tag = tag;
        this.metBy = metBy;
    }

    private static Predicate<ShipProfile> carries(WeaponKind weaponKind) {
        return profile -> profile.weaponKinds().contains(weaponKind);
    }

    public String tag() {
        return tag;
    }

    public boolean isMetBy(ShipProfile profile) {
        return metBy.test(profile);
    }

    public static ShipRequirement byTag(String tag) {
        return BY_TAG.get(tag);
    }

    public static List<String> tags() {
        return Arrays.stream(values()).map(ShipRequirement::tag).toList();
    }
}
