package exiledsector.data;

import exiledsector.i18n.LocaleChain;
import exiledsector.i18n.RealCatalogue;
import exiledsector.items.crafting.HullItemCraftRefusals;
import exiledsector.items.crafting.InfusedCraft;
import exiledsector.skills.tags.ThemeTags;
import exiledsector.skills.tags.ThemeTagsExtension;
import exiledsector.ui.socket.SocketPanelStringKeys;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

@ExtendWith(ThemeTagsExtension.class)
class LocaleDataTest {

    private static final List<String> SHIPPED_LOCALES = List.of(LocaleChain.ENGLISH, LocaleChain.SIMPLIFIED_CHINESE);
    private static final List<String> HULL_ITEM_CRAFT_REFUSALS = List.of("loadFirst", "itemType", "mirrored", "corrupted", "locked",
            "tag", "unique", "inhibited");

    @Test
    void everyKeyTheCodeBuildsExistsInEveryShippedLocale() {
        List<String> builtKeys = new ArrayList<>(SocketPanelStringKeys.builtKeys());
        for (InfusedCraft craft : InfusedCraft.values()) {
            builtKeys.add("ui.infusedCraft." + craft.id() + ".name");
            builtKeys.add("ui.infusedCraft." + craft.id() + ".description");
            builtKeys.add(HullItemCraftRefusals.PREFIX + craft.id());
        }
        HULL_ITEM_CRAFT_REFUSALS.forEach(reason -> builtKeys.add(HullItemCraftRefusals.PREFIX + reason));
        ThemeTags.ids().forEach(tag -> builtKeys.add("tag." + tag));
        List<String> violations = new ArrayList<>();
        for (String locale : SHIPPED_LOCALES) {
            Map<String, String> catalogue = RealCatalogue.entries(locale);
            builtKeys.stream().filter(key -> !catalogue.containsKey(key)).forEach(key -> violations.add(locale + ": " + key));
        }

        assertEquals(List.of(), violations);
    }
}
