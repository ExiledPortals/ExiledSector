package exiledsector.items.unlocked;

import exiledsector.i18n.Catalogue;
import exiledsector.i18n.I18n;
import exiledsector.i18n.LocaleChain;
import exiledsector.i18n.RealCatalogue;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemType;
import exiledsector.items.TestItemDefinition;
import exiledsector.items.modifier.Modifier;
import exiledsector.items.modifier.ModifierLine;
import exiledsector.items.modifier.ModifierSlot;
import exiledsector.items.unlocked.spec.SpecRegistry;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class UnlockedFixtures {

    public static final class MapRegistry<S> implements SpecRegistry<S> {

        private final Map<String, S> specsById = new LinkedHashMap<>();

        public Map<String, S> specsById() {
            return specsById;
        }

        @Override
        public S find(String specId) {
            return specsById.get(specId);
        }

        @Override
        public void put(String specId, S spec) {
            specsById.put(specId, spec);
        }
    }

    private UnlockedFixtures() {
    }

    public static void uniqueTranslatedForUiOnly(String uniqueId, String uiName, String uiDescription) {
        Map<String, String> uiTranslations = Map.of("socketable." + uniqueId + ".name", uiName, "socketable." + uniqueId + ".description", uiDescription);
        I18n.install(Catalogue.layered(LocaleChain.SIMPLIFIED_CHINESE, List.of(RealCatalogue.entries(LocaleChain.ENGLISH), uiTranslations)),
                RealCatalogue.english());
    }

    public static ItemDefinition pooled(ItemType itemType, String definitionId) {
        return TestItemDefinition.definition(definitionId).type(itemType)
                .prefixes(modifier(ModifierSlot.PREFIX, "HULL_MULT"), modifier(ModifierSlot.PREFIX, "ARMOR_PERCENT"))
                .suffixes(modifier(ModifierSlot.SUFFIX, "HULL_PERCENT"), modifier(ModifierSlot.SUFFIX, "SENSOR_PROFILE_PERCENT"))
                .build();
    }

    private static Modifier modifier(ModifierSlot slot, String effectName) {
        return Modifier.single(slot, ModifierLine.range(effectName, 5f, 10f));
    }
}
