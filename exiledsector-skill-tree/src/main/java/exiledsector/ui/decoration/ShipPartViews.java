package exiledsector.ui.decoration;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.fleet.FleetMemberType;
import exiledsector.effects.SkillTreeHullMod;
import exiledsector.persistence.ShipRecords;
import org.apache.log4j.Logger;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

public final class ShipPartViews {

    private static final Logger LOG = Logger.getLogger(ShipPartViews.class);

    private final ShipVariantAPI parentVariant;
    private final List<ShipPart> parts;
    private final VanillaShipView[] views;
    private final boolean[] viewTried;

    private ShipPartViews(ShipVariantAPI parentVariant, List<ShipPart> parts) {
        this.parentVariant = parentVariant;
        this.parts = List.copyOf(parts);
        views = new VanillaShipView[parts.size()];
        viewTried = new boolean[parts.size()];
    }

    public static ShipPartViews of(ShipVariantAPI parentVariant, List<ShipPart> parts) {
        return new ShipPartViews(parentVariant, parts);
    }

    public boolean draw(int part, float pivotX, float pivotY, float screenScale, Color tint, float alpha) {
        VanillaShipView view = view(part);
        return view != null && view.draw(pivotX, pivotY, screenScale, RefitShipPortrait.REFIT_FACING_DEG + parts.get(part).angleDeg(), alpha, tint);
    }

    public void cleanup() {
        for (VanillaShipView view : views) {
            if (view != null) {
                view.cleanup();
            }
        }
    }

    private VanillaShipView view(int part) {
        if (!viewTried[part]) {
            viewTried[part] = true;
            views[part] = createView(parts.get(part));
        }
        return views[part];
    }

    private VanillaShipView createView(ShipPart part) {
        ShipVariantAPI partVariant = part.isCore() ? parentVariant : HullModules.moduleVariant(parentVariant, part.slotId());
        if (partVariant == null) {
            return null;
        }
        try {
            ShipVariantAPI shownVariant = displayCopy(partVariant);
            FleetMemberAPI shownMember = Global.getFactory().createFleetMember(FleetMemberType.SHIP, shownVariant);
            return VanillaShipView.of(shownMember, shownVariant, part.spriteWidth() / 2f - part.pivotX(), part.spriteHeight() / 2f - part.pivotY());
        } catch (RuntimeException e) {
            LOG.warn("Could not build the ship view for " + partVariant.getHullVariantId(), e);
            return null;
        }
    }

    static ShipVariantAPI displayCopy(ShipVariantAPI variant) {
        ShipVariantAPI copy = variant.clone();
        for (String slotId : new ArrayList<>(copy.getModuleSlots())) {
            copy.setModuleVariant(slotId, null);
        }
        copy.getStationModules().clear();
        for (String tag : new ArrayList<>(copy.getTags())) {
            if (tag.startsWith(ShipRecords.SHIP_TAG_PREFIX)) {
                copy.removeTag(tag);
            }
        }
        copy.removePermaMod(SkillTreeHullMod.ID);
        return copy;
    }
}
