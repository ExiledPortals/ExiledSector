package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.skills.npc.weapon.NpcJobs;
import exiledsector.skills.npc.weapon.NpcWeaponAxis;
import exiledsector.skills.npc.weapon.NpcWeaponProfile;
import exiledsector.skills.npc.weapon.NpcWeaponProfiles;

record NpcBurstLean(float burstWant) {

    static final float BURST_WEIGHT = 3f;
    static final NpcBurstLean NONE = new NpcBurstLean(0f);

    static NpcBurstLean forShip(FleetMemberAPI member, String jobId) {
        boolean phase = member != null && member.getHullSpec() != null && member.getHullSpec().isPhase();
        float burstWant = NpcJobs.burstWant(jobId, phase);
        return burstWant > 0f ? new NpcBurstLean(burstWant) : NONE;
    }

    float weightFor(WeaponSpecAPI weapon) {
        NpcWeaponProfile profile = weapon == null ? null : NpcWeaponProfiles.of(weapon.getWeaponId());
        float burstScore = profile == null ? 0f : profile.score(NpcWeaponAxis.BURST);
        return 1f + BURST_WEIGHT * burstWant * burstScore;
    }
}
