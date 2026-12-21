package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.npc.weapon.NpcJobs;
import exiledsector.skills.npc.weapon.NpcWeaponAxis;
import exiledsector.skills.npc.weapon.NpcWeaponProfile;
import exiledsector.skills.npc.weapon.NpcWeaponProfiles;

import java.util.Set;

record NpcBurstLean(float burstWant, Set<NpcWeaponFamily> spikeGroups) {

    static final float BURST_WEIGHT = 3f;
    static final NpcBurstLean NONE = new NpcBurstLean(0f, null);

    NpcBurstLean(float burstWant) {
        this(burstWant, null);
    }

    static NpcBurstLean forShip(FleetMemberAPI member, String jobId) {
        return forShip(member, jobId, null);
    }

    static NpcBurstLean forShip(FleetMemberAPI member, String jobId, Set<NpcWeaponFamily> spikeGroups) {
        boolean phase = member != null && member.getHullSpec() != null && member.getHullSpec().isPhase();
        float burstWant = NpcJobs.burstWant(jobId, phase);
        boolean spikes = spikeGroups == null || !spikeGroups.isEmpty();
        return burstWant > 0f && spikes ? new NpcBurstLean(burstWant, spikeGroups) : NONE;
    }

    float weightFor(WeaponSpecAPI weapon) {
        NpcWeaponProfile profile = weapon == null ? null : NpcWeaponProfiles.of(weapon.getWeaponId());
        boolean spike = profile != null && (spikeGroups == null || profile.family() != null && spikeGroups.contains(profile.family()));
        float burstScore = spike ? profile.score(NpcWeaponAxis.BURST) : 0f;
        return 1f + BURST_WEIGHT * burstWant * burstScore;
    }
}
