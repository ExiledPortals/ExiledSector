package exiledsector.persistence;

import com.thoughtworks.xstream.XStream;
import exiledsector.TestSaves;
import exiledsector.items.ItemSaveAliases;
import exiledsector.items.modifier.ModifierSlot;
import exiledsector.ui.bench.CraftingBenchSubmarket;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MovedClassAliasesTest {

    private static XStream gameLike() {
        XStream xstream = TestSaves.plain();
        MovedClassAliases.register(xstream);
        ItemSaveAliases.register(xstream);
        return xstream;
    }

    @Test
    void aBenchSubmarketSavedUnderItsOldPackageLoadsAndIsSavedAgainUnderThatName() {
        Object loaded = gameLike().fromXML("<exiledsector.ui.market.CraftingBenchSubmarket/>");

        assertInstanceOf(CraftingBenchSubmarket.class, loaded);
        assertTrue(gameLike().toXML(loaded).startsWith("<exiledsector.ui.market.CraftingBenchSubmarket"));
    }

    @Test
    void aModifierSlotSavedUnderItsOldPackageLoadsAndIsSavedAgainUnderItsStableName() {
        Object loaded = gameLike().fromXML("<exiledsector.modifiers.ModifierSlot>SUFFIX</exiledsector.modifiers.ModifierSlot>");

        assertEquals(ModifierSlot.SUFFIX, loaded);
        assertEquals("<exiledSector.ModifierSlot>SUFFIX</exiledSector.ModifierSlot>", gameLike().toXML(loaded));
    }
}
