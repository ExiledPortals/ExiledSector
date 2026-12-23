package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;
import exiledsector.skills.npc.level.NpcBuildQuality;
import exiledsector.skills.npc.plan.NpcSlotBuild;
import exiledsector.skills.npc.elitefleet.NpcElitePlan;

import java.util.ArrayList;
import java.util.List;

public final class NpcPaletteBiases {

    private NpcPaletteBiases() {
    }

    public record ShipToFit(FleetMemberAPI member, ShipVariantAPI template, String jobId, NpcBuildQuality quality, NpcElitePlan elitePlan,
                            NpcSlotBuild slot, boolean slotSafetyOverrides) {

        public ShipToFit {
            quality = quality == null ? NpcBuildQuality.FACTION : quality;
        }

        public ShipToFit(FleetMemberAPI member, ShipVariantAPI template, String jobId, NpcBuildQuality quality, NpcElitePlan elitePlan) {
            this(member, template, jobId, quality, elitePlan, null, false);
        }

        public boolean safetyOverridesBuild() {
            return slotSafetyOverrides || template != null && template.hasHullMod(HullMods.SAFETYOVERRIDES);
        }
    }

    public static List<NpcPaletteBias> forShip(ShipToFit shipToFit) {
        List<NpcPaletteBias> biases = new ArrayList<>();
        NpcSlotLean slotLean = NpcSlotLean.of(shipToFit.slot());
        if (slotLean != null) {
            biases.add(slotLean);
        }
        NpcPaletteLean jobLean = NpcPaletteLean.forJob(shipToFit.jobId(), shipToFit.safetyOverridesBuild());
        if (jobLean != null) {
            biases.add(jobLean);
        }
        NpcBuildaroundLean buildaroundLean = NpcBuildaroundLean.of(shipToFit.slot());
        if (buildaroundLean != null) {
            biases.add(buildaroundLean);
        }
        NpcFocusLean focusLean = NpcFocusLean.forShip(shipToFit);
        if (focusLean != null) {
            biases.add(focusLean);
        }
        NpcElitePlanLean planLean = NpcElitePlanLean.of(shipToFit.elitePlan());
        if (planLean != null) {
            biases.add(planLean);
        }
        NpcPlanWeaponLean weaponLean = NpcPlanWeaponLean.of(shipToFit.elitePlan());
        if (weaponLean != null) {
            biases.add(weaponLean);
        }
        return biases;
    }
}
