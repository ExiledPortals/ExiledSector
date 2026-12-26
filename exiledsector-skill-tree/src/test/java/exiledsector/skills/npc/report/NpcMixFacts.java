package exiledsector.skills.npc.report;

import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.skills.npc.weapon.NpcArmamentRules;
import exiledsector.skills.npc.weapon.NpcWeaponAxis;

import java.util.List;
import java.util.Set;

record NpcMixFacts(boolean antiShipGuns, boolean fluxPressureNeeded, boolean fluxPressureCarried, boolean armourCrackingNeeded,
                   boolean armourCrackingCarried, ArmourExemption armourExemption) {

    enum ArmourExemption { NONE, NO_ANTI_SHIP_GUN, NO_JOB, PURE_CARRIER, JOB, BOMBERS, FEW_GUN_FRIGATE }

    static NpcMixFacts of(FleetMemberAPI member, String jobId, NpcArmamentRules rules) {
        List<WeaponSpecAPI> fitted = NpcArmamentRules.fittedWeapons(member.getVariant());
        long antiShipGuns = fitted.stream().filter(NpcArmamentRules::isAntiShip).count();
        Set<NpcWeaponAxis> needed = rules.neededMixAxes(fitted);
        Set<NpcWeaponAxis> carried = rules.mixCovered(fitted);
        return new NpcMixFacts(antiShipGuns > 0, needed.contains(NpcWeaponAxis.SHIELD_PRESSURE), carried.contains(NpcWeaponAxis.SHIELD_PRESSURE),
                needed.contains(NpcWeaponAxis.ARMOUR_CRACKING), carried.contains(NpcWeaponAxis.ARMOUR_CRACKING),
                armourExemption(member, jobId, antiShipGuns, needed));
    }

    private static ArmourExemption armourExemption(FleetMemberAPI member, String jobId, long antiShipGuns, Set<NpcWeaponAxis> needed) {
        if (antiShipGuns == 0) {
            return ArmourExemption.NO_ANTI_SHIP_GUN;
        }
        if (jobId == null) {
            return ArmourExemption.NO_JOB;
        }
        if (NpcArmamentRules.NO_FLUX_PRESSURE_JOBS.contains(jobId)) {
            return ArmourExemption.PURE_CARRIER;
        }
        if (!NpcArmamentRules.ARMOUR_CRACKING_JOBS.contains(jobId)) {
            return ArmourExemption.JOB;
        }
        if (NpcArmamentRules.ShipFacts.of(member).bombersCrackArmour()) {
            return ArmourExemption.BOMBERS;
        }
        return needed.contains(NpcWeaponAxis.ARMOUR_CRACKING) ? ArmourExemption.NONE : ArmourExemption.FEW_GUN_FRIGATE;
    }
}
