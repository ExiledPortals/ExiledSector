package exiledsector.items;

import com.fs.starfarer.api.campaign.SectorAPI;
import exiledsector.items.modifier.RolledModifier;

import java.util.List;

record UnregisteredItemType(ItemType type) implements ItemTypeSupport {

    @Override
    public Class<? extends Item> itemClass() {
        return UnresolvedItem.class;
    }

    @Override
    public String saveAlias() {
        return null;
    }

    @Override
    public Item create(String id, String definitionId, long seed, List<RolledModifier> explicitModifiers) {
        return new UnresolvedItem(id, definitionId, seed, explicitModifiers);
    }

    @Override
    public Item convert(Item source) {
        return new UnresolvedItem(source);
    }

    @Override
    public boolean available(SectorAPI sector) {
        return false;
    }

    @Override
    public boolean takesCraftingItem() {
        return type != null;
    }
}
