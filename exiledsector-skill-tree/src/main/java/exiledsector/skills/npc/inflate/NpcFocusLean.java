package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.skills.npc.identity.NpcBuildIdentity;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.npc.ship.NpcHullFrame;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.npc.weapon.NpcJobGap;
import exiledsector.skills.npc.weapon.NpcJobs;
import exiledsector.skills.npc.weapon.NpcWeaponProfile;
import exiledsector.skills.npc.weapon.NpcWeaponProfiles;
import exiledsector.skills.tags.ShipProfile;

import java.util.Set;

final class NpcFocusLean implements NpcPaletteBias {

    static final int FOCUS_FAMILY = 2;
    static final int GAP_FILLER = 1;

    private final Set<NpcWeaponFamily> focusFamilies;
    private final NpcJobGap jobGap;

    private NpcFocusLean(Set<NpcWeaponFamily> focusFamilies, NpcJobGap jobGap) {
        this.focusFamilies = focusFamilies;
        this.jobGap = jobGap;
    }

    static NpcFocusLean forShip(NpcPaletteBiases.ShipToFit shipToFit) {
        ShipVariantAPI template = shipToFit.template();
        if (template == null || !shipToFit.quality().followsFocus()) {
            return null;
        }
        FleetMemberAPI member = shipToFit.member();
        NpcHullFrame hullFrame = NpcHullFrame.of(member, ShipProfile.of(member));
        Set<NpcWeaponFamily> focusFamilies = NpcBuildIdentity.focusOf(NpcWeaponShare.of(template), hullFrame).focusFamilies();
        if (focusFamilies.isEmpty()) {
            return null;
        }
        NpcJobGap jobGap = NpcJobGap.of(NpcJobs.ofRole(shipToFit.fitRoleId()), NpcWeaponProfiles.fittedWeaponIds(template), focusFamilies);
        return new NpcFocusLean(focusFamilies, jobGap);
    }

    @Override
    public int preferenceFor(WeaponSpecAPI weapon) {
        NpcWeaponProfile profile = weapon == null ? null : NpcWeaponProfiles.of(weapon.getWeaponId());
        if (profile == null || profile.family() == null) {
            return NEUTRAL;
        }
        if (focusFamilies.contains(profile.family())) {
            return FOCUS_FAMILY;
        }
        return jobGap.filledBy(profile).isEmpty() ? NEUTRAL : GAP_FILLER;
    }
}
