package exiledsector.data;

import exiledsector.ProjectFiles;
import exiledsector.TestCsv;
import exiledsector.i18n.LocaleChain;
import exiledsector.i18n.RealCatalogue;
import exiledsector.items.crafting.HullItemCraftRefusals;
import exiledsector.items.crafting.InfusedCraft;
import exiledsector.items.crafting.InfusedCraftCosts;
import exiledsector.skills.tags.ThemeTagScope;
import exiledsector.skills.tags.ThemeTags;
import exiledsector.skills.tags.ThemeTagsExtension;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

@ExtendWith(ThemeTagsExtension.class)
class InfusedCraftDataTest {

    private static final List<String> SHIPPED_LOCALES = List.of(LocaleChain.ENGLISH, LocaleChain.SIMPLIFIED_CHINESE);
    private static final List<String> HULL_ITEM_CRAFT_REFUSALS = List.of("loadFirst", "itemType", "mirrored", "corrupted", "locked",
            "tag", "unique", "inhibited");
    private static final String THREAT = "exiledSector_threat_feedstock";
    private static final String SHROUD = "exiledSector_shroud_feedstock";
    private static final String PHASE = "exiledSector_phase_feedstock";
    private static final Set<String> CHILD_TAGS_WITH_THEIR_OWN_CRAFTS = Set.of("ballistic", "non_beam_energy", "beam", "missile", "range",
            "rate_of_fire", "ammo");
    private static final Set<String> ROOT_TAGS_WITHOUT_CRAFTS = Set.of("weapon", "repair", "d_mods", "fleet", "conditional",
            "damage_type", "combat_readiness");
    private static final Set<String> THREAT_TAGS = Set.of("ballistic", "non_beam_energy", "beam", "missile", "strikecraft");
    private static final Set<String> SHROUD_TAGS = Set.of("defence", "range", "ammo", "logistics");

    @Test
    void everyKeyTheInfusedCraftsBuildExistsInEveryShippedLocale() {
        List<String> builtKeys = new ArrayList<>();
        for (InfusedCraft craft : InfusedCraft.values()) {
            builtKeys.add("ui.infusedCraft." + craft.id() + ".name");
            builtKeys.add("ui.infusedCraft." + craft.id() + ".description");
            builtKeys.add(HullItemCraftRefusals.PREFIX + craft.id());
        }
        HULL_ITEM_CRAFT_REFUSALS.forEach(reason -> builtKeys.add(HullItemCraftRefusals.PREFIX + reason));
        List<String> violations = new ArrayList<>();
        for (String locale : SHIPPED_LOCALES) {
            Map<String, String> catalogue = RealCatalogue.entries(locale);
            builtKeys.stream().filter(key -> !catalogue.containsKey(key)).forEach(key -> violations.add(locale + ": " + key));
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void theOfferedParentAndWeaponTagsOfferTheTaggedReforgeAndTheExchange() throws Exception {
        loadInfusedCraftCosts();
        List<String> offeredTags = ThemeTags.ids().stream()
                .filter(tag -> ThemeTags.allows(tag, ThemeTagScope.SHIP))
                .filter(tag -> ThemeTags.parent(tag) == null ? !ROOT_TAGS_WITHOUT_CRAFTS.contains(tag) : CHILD_TAGS_WITH_THEIR_OWN_CRAFTS.contains(tag))
                .toList();
        List<String> violations = new ArrayList<>();
        for (InfusedCraft craft : List.of(InfusedCraft.REFORGE_WITH_TAG, InfusedCraft.ADD_AND_REMOVE)) {
            if (!offeredTags.equals(craft.tags())) {
                violations.add(craft.id() + " offers " + craft.tags() + ", designed " + offeredTags);
            }
        }

        assertEquals(List.of(), violations);
    }

    @Test
    void everyOfferedTagUsesTheFeedstockOfItsFamily() throws Exception {
        loadInfusedCraftCosts();
        List<String> violations = new ArrayList<>();
        for (String tag : InfusedCraft.REFORGE_WITH_TAG.tags()) {
            List<String> feedstocks = InfusedCraft.REFORGE_WITH_TAG.cost(tag).feedstockIds();
            if (!expectedFeedstocks(tag).equals(feedstocks)) {
                violations.add(tag + " uses " + feedstocks + ", expected " + expectedFeedstocks(tag));
            }
        }

        assertEquals(List.of(), violations);
    }

    private static void loadInfusedCraftCosts() throws Exception {
        TestCsv.load("tag", InfusedCraftCosts.dataPath(), ProjectFiles.csvRows(InfusedCraftCosts.dataPath()), InfusedCraftCosts::load);
    }

    private static List<String> expectedFeedstocks(String tag) {
        if ("affinity".equals(tag)) {
            return List.of(THREAT, SHROUD, PHASE);
        }
        if (THREAT_TAGS.contains(tag)) {
            return List.of(THREAT);
        }
        return List.of(SHROUD_TAGS.contains(tag) ? SHROUD : PHASE);
    }
}
