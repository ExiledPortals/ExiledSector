package exiledsector.skills.npc.weapon;

import exiledsector.skills.npc.identity.NpcWeaponFamily;

import java.util.Collection;
import java.util.EnumSet;
import java.util.Set;

public record NpcJobGap(NpcRoleProfile gap) {

    static final float FILL_SCORE = 0.5f;
    static final float MIN_GAP = 0.1f;
    public static final NpcJobGap NONE = new NpcJobGap(NpcRoleProfile.NONE);

    public NpcJobGap {
        gap = gap == null ? NpcRoleProfile.NONE : gap;
    }

    public static NpcJobGap of(String jobId, Collection<String> fittedWeaponIds, Set<NpcWeaponFamily> focusFamilies) {
        if (NpcJobs.wantedBy(jobId).isEmpty()) {
            return NONE;
        }
        NpcRoleProfile focusProfile = NpcWeaponProfiles.loadoutOf(fittedWeaponIds, weapon -> focusFamilies.contains(weapon.family())).countedProfile();
        return new NpcJobGap(NpcJobs.gap(jobId, focusProfile));
    }

    public boolean isEmpty() {
        return axesAbove(gap, MIN_GAP).isEmpty();
    }

    public Set<NpcWeaponAxis> filledBy(NpcWeaponProfile weapon) {
        Set<NpcWeaponAxis> filled = axesAbove(gap, MIN_GAP);
        filled.retainAll(strongAxesOf(weapon));
        return filled;
    }

    public static Set<NpcWeaponAxis> strongAxesOf(NpcWeaponProfile weapon) {
        return weapon == null ? EnumSet.noneOf(NpcWeaponAxis.class) : axesAbove(weapon.scores(), FILL_SCORE);
    }

    private static Set<NpcWeaponAxis> axesAbove(NpcRoleProfile profile, float threshold) {
        Set<NpcWeaponAxis> axes = EnumSet.noneOf(NpcWeaponAxis.class);
        for (NpcWeaponAxis axis : NpcWeaponAxis.values()) {
            if (profile.score(axis) >= threshold) {
                axes.add(axis);
            }
        }
        return axes;
    }
}
