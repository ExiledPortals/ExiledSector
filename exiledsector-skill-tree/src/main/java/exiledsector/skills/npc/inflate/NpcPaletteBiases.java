package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;

import java.util.ArrayList;
import java.util.List;

public final class NpcPaletteBiases {

    private NpcPaletteBiases() {
    }

    public record ShipToFit(FleetMemberAPI member, ShipVariantAPI template, String fitRoleId) {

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
        return biases;
    }
}
