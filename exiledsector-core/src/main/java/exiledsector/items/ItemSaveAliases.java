package exiledsector.items;

import exiledsector.items.modifier.RolledLine;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.items.name.FrozenName;
import exiledsector.items.doctrine.FrozenDoctrineNodes;
import exiledsector.items.modifier.ModifierSlot;
import com.thoughtworks.xstream.XStream;

import java.util.List;
import java.util.Map;

public final class ItemSaveAliases {

    static final String UNRESOLVED_ITEM_ALIAS = "exiledSector.Socketable";
    static final Map<String, Class<?>> ALIASES = Map.of(
            "exiledSector.SocketableStore", ItemStore.class,
            "exiledSector.RolledEffect", RolledLine.class,
            "exiledSector.FrozenName", FrozenName.class,
            "exiledSector.RolledModifier", RolledModifier.class,
            "exiledSector.ModifierSlot", ModifierSlot.class,
            "exiledSector.FrozenDoctrineNodes", FrozenDoctrineNodes.class);
    static final Map<String, Class<?>> MOVED_CLASSES = Map.of(
            "exiledsector.modifiers.ModifierSlot", ModifierSlot.class);
    static final List<FieldAlias> FIELD_ALIASES = List.of(new FieldAlias("locked", RolledModifier.class, "immutable"),
            new FieldAlias("chartQuality", UnresolvedItem.class, "chartQuantity"));

    record FieldAlias(String savedName, Class<?> definedIn, String fieldName) {
    }

    private ItemSaveAliases() {
    }

    public static void register(XStream xstream) {
        xstream.alias(UNRESOLVED_ITEM_ALIAS, UnresolvedItem.class);
        MOVED_CLASSES.forEach(xstream::alias);
        ALIASES.forEach(xstream::alias);
        FIELD_ALIASES.forEach(alias -> xstream.aliasField(alias.savedName(), alias.definedIn(), alias.fieldName()));
        ItemTypes.all().forEach(support -> xstream.alias(support.saveAlias(), support.itemClass()));
    }
}
