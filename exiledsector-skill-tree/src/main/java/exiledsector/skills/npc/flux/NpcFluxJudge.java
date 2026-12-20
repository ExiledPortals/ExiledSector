package exiledsector.skills.npc.flux;

import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.npc.level.NpcBuildQuality;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.npc.weapon.NpcJobGap;
import exiledsector.skills.npc.weapon.NpcJobs;
import exiledsector.skills.npc.weapon.NpcRoleProfile;
import exiledsector.skills.npc.weapon.NpcWeaponAxis;
import exiledsector.skills.npc.weapon.NpcWeaponProfile;
import exiledsector.skills.npc.weapon.NpcWeaponProfiles;

import java.util.Collection;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

record NpcFluxJudge(Set<NpcWeaponFamily> focusFamilies, NpcJobGap jobGap, NpcRoleProfile wanted, NpcBuildQuality quality) {

    static final float PHASE_BURST_WANT = 0.8f;

    NpcFluxJudge {
        focusFamilies = Set.copyOf(focusFamilies);
        jobGap = jobGap == null ? NpcJobGap.NONE : jobGap;
        wanted = wanted == null ? NpcRoleProfile.NONE : wanted;
        quality = quality == null ? NpcBuildQuality.FACTION : quality;
    }

    static NpcFluxJudge of(String jobId, Collection<String> fittedWeaponIds, Set<NpcWeaponFamily> focusFamilies, NpcBuildQuality quality,
                           boolean phase) {
        NpcRoleProfile wanted = NpcJobs.wantedBy(jobId);
        return new NpcFluxJudge(focusFamilies, NpcJobGap.of(jobId, fittedWeaponIds, focusFamilies), phase ? burstLeaning(wanted) : wanted, quality);
    }

    private static NpcRoleProfile burstLeaning(NpcRoleProfile wanted) {
        if (wanted.isEmpty()) {
            return wanted;
        }
        float missingBurst = Math.max(0f, PHASE_BURST_WANT - wanted.score(NpcWeaponAxis.BURST));
        return wanted.plus(new NpcRoleProfile(Map.of(NpcWeaponAxis.BURST, missingBurst)));
    }

    NpcFluxStanding standingOf(WeaponSpecAPI weapon) {
        NpcWeaponProfile profile = NpcWeaponProfiles.of(weapon.getWeaponId());
        if (profile != null && focusFamilies.contains(profile.family())) {
            return NpcFluxStanding.FOCUS;
        }
        if (!quality.followsFocus() || profile != null && !jobGap.filledBy(profile).isEmpty()) {
            return NpcFluxStanding.SUPPLEMENT;
        }
        return NpcFluxStanding.STRAY;
    }

    Set<NpcWeaponAxis> gapFilledBy(WeaponSpecAPI weapon) {
        NpcWeaponProfile profile = NpcWeaponProfiles.of(weapon.getWeaponId());
        return profile == null ? EnumSet.noneOf(NpcWeaponAxis.class) : jobGap.filledBy(profile);
    }

    static NpcWeaponFamily familyOf(WeaponSpecAPI weapon) {
        return NpcWeaponProfiles.familyOf(weapon.getWeaponId());
    }

    boolean isFocus(WeaponSpecAPI weapon) {
        return weapon != null && standingOf(weapon) == NpcFluxStanding.FOCUS;
    }

    boolean protects(WeaponSpecAPI weapon) {
        return NpcFluxMeter.isPointDefense(weapon) && wanted.score(NpcWeaponAxis.POINT_DEFENSE) > 0f;
    }

    boolean clearsStrays() {
        return quality == NpcBuildQuality.ELITE;
    }

    float valueOf(WeaponSpecAPI weapon) {
        NpcWeaponProfile profile = NpcWeaponProfiles.of(weapon.getWeaponId());
        if (profile == null) {
            return 0f;
        }
        float servedWant = 0f;
        for (NpcWeaponAxis axis : NpcWeaponAxis.values()) {
            float want = wanted.isEmpty() ? 1f : wanted.score(axis);
            servedWant += want * profile.score(axis);
        }
        return NpcWeaponShare.mountWeight(weapon.getSize()) * servedWant;
    }
}
