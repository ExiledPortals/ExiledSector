package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;
import exiledsector.skills.npc.level.NpcBuildQuality;
import exiledsector.skills.npc.plan.NpcPlanSlot;
import exiledsector.skills.npc.theme.NpcFleetTheme;

import java.util.ArrayList;
import java.util.List;

public final class NpcPaletteBiases {

    private NpcPaletteBiases() {
    }

    public record ShipToFit(FleetMemberAPI member, ShipVariantAPI template, String jobId, NpcBuildQuality quality, NpcFleetTheme theme,
                            NpcPlanSlot slot, boolean slotSafetyOverrides) {

        public ShipToFit {
            quality = quality == null ? NpcBuildQuality.FACTION : quality;
        }

        public ShipToFit(FleetMemberAPI member, ShipVariantAPI template, String jobId, NpcBuildQuality quality, NpcFleetTheme theme) {
            this(member, template, jobId, quality, theme, null, false);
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
        NpcFocusLean focusLean = NpcFocusLean.forShip(shipToFit);
        if (focusLean != null) {
            biases.add(focusLean);
        }
        NpcThemeLean themeLean = NpcThemeLean.of(shipToFit.theme());
        if (themeLean != null) {
            biases.add(themeLean);
        }
        return biases;
    }
}
