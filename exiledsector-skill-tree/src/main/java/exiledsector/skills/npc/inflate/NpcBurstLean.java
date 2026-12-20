package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.skills.npc.weapon.NpcJobs;
import exiledsector.skills.npc.weapon.NpcWeaponAxis;
import exiledsector.skills.npc.weapon.NpcWeaponProfile;
import exiledsector.skills.npc.weapon.NpcWeaponProfiles;

record NpcBurstLean(float burstWant) implements NpcPaletteBias {

    static final int FAVOURED = 1;

    static NpcBurstLean forShip(NpcPaletteBiases.ShipToFit shipToFit) {
        FleetMemberAPI member = shipToFit.member();
        boolean phase = member != null && member.getHullSpec() != null && member.getHullSpec().isPhase();
        float burstWant = NpcJobs.burstWant(shipToFit.jobId(), phase);
        return burstWant > 0f ? new NpcBurstLean(burstWant) : null;
    }

    @Override
    public int preferenceFor(WeaponSpecAPI weapon) {
        NpcWeaponProfile profile = weapon == null ? null : NpcWeaponProfiles.of(weapon.getWeaponId());
        return profile != null && profile.score(NpcWeaponAxis.BURST) >= burstWant ? FAVOURED : NEUTRAL;
    }
}
