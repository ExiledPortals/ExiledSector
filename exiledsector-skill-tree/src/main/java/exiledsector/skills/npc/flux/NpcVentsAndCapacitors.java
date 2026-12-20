package exiledsector.skills.npc.flux;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import exiledsector.skills.npc.inflate.NpcOrdnance;

final class NpcVentsAndCapacitors {

    private NpcVentsAndCapacitors() {
    }

    static void moveVentsIntoCapacitors(ShipVariantAPI variant, NpcOrdnance ordnance) {
        int moved = Math.max(0, Math.min(variant.getNumFluxVents(), ordnance.maxCapacitors(variant) - variant.getNumFluxCapacitors()));
        variant.setNumFluxVents(variant.getNumFluxVents() - moved);
        variant.setNumFluxCapacitors(variant.getNumFluxCapacitors() + moved);
    }

    static int addVents(ShipVariantAPI variant, NpcOrdnance ordnance, int op) {
        int added = Math.max(0, Math.min(op, ordnance.maxVents(variant) - variant.getNumFluxVents()));
        variant.setNumFluxVents(variant.getNumFluxVents() + added);
        return added;
    }

    static int addCapacitors(ShipVariantAPI variant, NpcOrdnance ordnance, int op) {
        int added = Math.max(0, Math.min(op, ordnance.maxCapacitors(variant) - variant.getNumFluxCapacitors()));
        variant.setNumFluxCapacitors(variant.getNumFluxCapacitors() + added);
        return added;
    }
}
