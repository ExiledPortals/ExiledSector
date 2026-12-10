package exiledsector;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class VariantTagsTest {

    @Test
    void theFirstTagWithAPrefixIsFoundAndAMissingOneIsNull() {
        ShipVariantAPI variant = TestVariant.variant().tags("other", "exiledSector_ship_a").build();

        assertEquals("exiledSector_ship_a", VariantTags.first(variant, "exiledSector_ship_"));
        assertNull(VariantTags.first(variant, "exiledSector_module_"));
        assertNull(VariantTags.first(null, "exiledSector_ship_"));
    }

    @Test
    void everyTagStartingWithAnyPrefixIsRemovedAndTheRestStay() {
        ShipVariantAPI variant = TestVariant.variant().tags("keep", "a_1", "a_2", "b_1").build();

        VariantTags.removeStartingWith(variant, "a_", "b_");

        assertEquals(Set.of("keep"), Set.copyOf(variant.getTags()));
    }
}
