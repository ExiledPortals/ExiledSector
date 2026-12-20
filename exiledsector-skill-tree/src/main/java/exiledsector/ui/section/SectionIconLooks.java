package exiledsector.ui.section;

import exiledsector.items.HullItemType;
import exiledsector.items.Item;
import exiledsector.items.hull.SectionItem;
import exiledsector.ui.cargo.CargoIconLook;
import exiledsector.ui.cargo.ItemIconLooks;

import java.awt.Color;

public final class SectionIconLooks implements ItemIconLooks {

    public static final SectionIconLooks INSTANCE = new SectionIconLooks();

    private SectionIconLooks() {
    }

    @Override
    public CargoIconLook decorated(Item item, CargoIconLook look) {
        return item instanceof SectionItem hullItem && hullItem.section() != null ? look.withBadge(SectionFlair.colorOf(hullItem.section())) : look;
    }

    @Override
    public Color kindColor(HullItemType kind) {
        return kind != null && kind.isSection() ? SectionFlair.colorOf(kind) : null;
    }
}
