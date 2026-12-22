package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.skills.npc.identity.NpcBuildIdentity;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.npc.plan.NpcSlotBuild;
import exiledsector.skills.npc.ship.NpcHullFrame;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.npc.weapon.NpcJobGap;
import exiledsector.skills.npc.weapon.NpcWeaponProfile;
import exiledsector.skills.npc.weapon.NpcWeaponProfiles;
import exiledsector.skills.tags.ShipProfile;

import java.util.Set;
import java.util.function.Predicate;

final class NpcFocusLean implements NpcPaletteBias {

    static final int FOCUS_FAMILY = 2;
    static final int GAP_FILLER = 1;

    private final Set<NpcWeaponFamily> focusFamilies;
    private final NpcJobGap jobGap;
    private final Predicate<NpcWeaponFamily> mayFillGaps;

    private NpcFocusLean(Set<NpcWeaponFamily> focusFamilies, NpcJobGap jobGap, Predicate<NpcWeaponFamily> mayFillGaps) {
        this.focusFamilies = focusFamilies;
        this.jobGap = jobGap;
        this.mayFillGaps = mayFillGaps;
    }

    static NpcFocusLean forShip(NpcPaletteBiases.ShipToFit shipToFit) {
        ShipVariantAPI template = shipToFit.template();
        if (template == null || !shipToFit.quality().followsFocus()) {
            return null;
        }
        FleetMemberAPI member = shipToFit.member();
        NpcHullFrame hullFrame = NpcHullFrame.of(member, ShipProfile.of(member));
        NpcBuildIdentity stockFocus = NpcBuildIdentity.focusOf(NpcWeaponShare.of(template), hullFrame);
        NpcSlotBuild slot = shipToFit.slot();
        Set<NpcWeaponFamily> focusFamilies = slot == null ? stockFocus.focusFamilies() : slot.focusFamilies(stockFocus);
        if (focusFamilies.isEmpty()) {
            return null;
        }
        NpcJobGap jobGap = NpcJobGap.of(shipToFit.jobId(), NpcWeaponProfiles.fittedWeaponIds(template), focusFamilies);
        return new NpcFocusLean(focusFamilies, jobGap, slot == null ? family -> true : slot.complementGroups()::contains);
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
        return !mayFillGaps.test(profile.family()) || jobGap.filledBy(profile).isEmpty() ? NEUTRAL : GAP_FILLER;
    }
}
