package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;
import exiledsector.skills.npc.level.NpcBuildQuality;

import java.util.ArrayList;
import java.util.List;

public final class NpcPaletteBiases {

    private NpcPaletteBiases() {
    }

    public record ShipToFit(FleetMemberAPI member, ShipVariantAPI template, String fitRoleId, NpcBuildQuality quality) {

        public ShipToFit {
            quality = quality == null ? NpcBuildQuality.FACTION : quality;
        }

        public boolean safetyOverridesBuild() {
            return template != null && template.hasHullMod(HullMods.SAFETYOVERRIDES);
        }
    }

    public static List<NpcPaletteBias> forShip(ShipToFit shipToFit) {
        List<NpcPaletteBias> biases = new ArrayList<>();
        NpcPaletteLean roleLean = NpcPaletteLean.forFit(shipToFit.fitRoleId(), shipToFit.safetyOverridesBuild());
        if (roleLean != null) {
            biases.add(roleLean);
        }
        NpcFocusLean focusLean = NpcFocusLean.forShip(shipToFit);
        if (focusLean != null) {
            biases.add(focusLean);
        }
        return biases;
    }
}
