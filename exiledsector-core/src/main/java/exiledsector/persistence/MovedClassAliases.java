package exiledsector.persistence;

import com.thoughtworks.xstream.XStream;
import exiledsector.items.modifier.ModifierSlot;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.ui.bench.CraftingBenchSubmarket;

import java.util.Map;

public final class MovedClassAliases {

    static final Map<String, Class<?>> OLD_CLASS_NAMES = Map.of(
            "exiledsector.modifiers.ModifierSlot", ModifierSlot.class,
            "exiledsector.skills.ShipSkillData", ShipSkillData.class,
            "exiledsector.ui.market.CraftingBenchSubmarket", CraftingBenchSubmarket.class);

    private MovedClassAliases() {
    }

    public static void register(XStream xstream) {
        OLD_CLASS_NAMES.forEach(xstream::alias);
    }
}
