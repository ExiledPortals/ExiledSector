package exiledsector;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.loading.VariantSource;

public final class OwnedVariants {

    private OwnedVariants() {
    }

    public static ShipVariantAPI of(FleetMemberAPI member) {
        ShipVariantAPI currentVariant = member.getVariant();
        if (currentVariant.getSource() == VariantSource.REFIT) {
            return currentVariant;
        }
        ShipVariantAPI refitCopy = currentVariant.clone();
        refitCopy.setSource(VariantSource.REFIT);
        member.setVariant(refitCopy, false, true);
        return refitCopy;
    }

    public static ShipVariantAPI ofModule(ShipVariantAPI parentVariant, String slotId, ShipVariantAPI moduleVariant) {
        if (moduleVariant.getSource() == VariantSource.REFIT) {
            return moduleVariant;
        }
        ShipVariantAPI refitCopy = moduleVariant.clone();
        refitCopy.setSource(VariantSource.REFIT);
        parentVariant.setModuleVariant(slotId, refitCopy);
        return refitCopy;
    }
}
