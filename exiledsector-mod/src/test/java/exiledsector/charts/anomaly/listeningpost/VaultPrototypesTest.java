package exiledsector.charts.anomaly.listeningpost;

import exiledsector.TestCsv;
import exiledsector.items.ItemData;
import exiledsector.items.TestItemRows;
import exiledsector.items.hull.SectionItem;
import exiledsector.items.modifier.ItemImplicits;
import exiledsector.items.modifier.ItemModifiers;
import exiledsector.items.modifier.PrototypeImplicits;
import exiledsector.items.modifier.TestImplicits;
import exiledsector.items.subroutine.SubroutineDefinitions;
import exiledsector.skills.skilleffect.EffectAliases;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static exiledsector.ProjectFiles.csvRows;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class VaultPrototypesTest {

    @BeforeEach
    void loadRealData() throws Exception {
        TestCsv.load("alias", EffectAliases.dataPath(), csvRows(EffectAliases.dataPath()), EffectAliases::load);
        ItemModifiers.register(csvRows(ItemModifiers.dataPath()));
        TestItemRows.register(csvRows(SubroutineDefinitions.dataPath()), csvRows(SectionItem.definitionsPath()));
        TestImplicits.load(csvRows(ItemImplicits.dataPath()), null, csvRows(PrototypeImplicits.dataPath()));
    }

    @Test
    void theVaultOffersThreePrototypesOfDifferentBases() {
        List<ItemData> offered = VaultPrototypes.roll(VaultPrototypes.PICKS, 42L, definition -> true);

        assertEquals(VaultPrototypes.PICKS, offered.size());
        assertEquals(VaultPrototypes.PICKS, offered.stream().map(ItemData::definitionId).distinct().count());
        offered.forEach(prototype -> assertNotNull(PrototypeImplicits.prototypeImplicit(prototype.preview()), prototype.definitionId()));
    }

    @Test
    void theSameVaultOffersTheSamePrototypes() {
        assertEquals(encoded(VaultPrototypes.roll(VaultPrototypes.PICKS, 42L, definition -> true)), encoded(VaultPrototypes.roll(VaultPrototypes.PICKS, 42L, definition -> true)));
    }

    @Test
    void theOfferStopsWhenTheBasesRunOut() {
        int baseCount = PrototypeImplicits.bases().size();

        assertEquals(baseCount, VaultPrototypes.roll(baseCount + 5, 7L, definition -> true).size());
    }

    @Test
    void basesThatCannotDropAreNeverOffered() {
        String blocked = PrototypeImplicits.bases().get(0);
        List<ItemData> offered = VaultPrototypes.roll(PrototypeImplicits.bases().size(), 42L, definition -> !definition.id().equals(blocked));

        assertEquals(PrototypeImplicits.bases().size() - 1, offered.size());
        offered.forEach(prototype -> assertNotEquals(blocked, prototype.definitionId()));
    }

    private static List<String> encoded(List<ItemData> prototypes) {
        return prototypes.stream().map(ItemData::encode).toList();
    }

}
