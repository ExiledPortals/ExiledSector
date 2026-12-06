package exiledsector.items.crafting.material;

import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ArachnophobiaModeTest {

    private static final String SPIDER_ICON = "graphics/exiledSector/items/crafting/tuning_nanoswarm.png";

    @RegisterExtension
    final TestGame game = new TestGame();

    @Test
    void keepsSpidersWhileOff() {
        arachnophobiaMode(false);

        assertEquals(SPIDER_ICON, ArachnophobiaMode.iconPath(Nanoswarm.TUNING.itemId(), SPIDER_ICON));
    }

    @Test
    void swapsNanoswarmsToTheirOldIconsWhileOn() {
        arachnophobiaMode(true);

        assertEquals(ArachnophobiaMode.ICON_FOLDER + "tuning_nanoswarm.png", ArachnophobiaMode.iconPath(Nanoswarm.TUNING.itemId(), SPIDER_ICON));
    }

    @Test
    void leavesOtherCraftingItemsAlone() {
        arachnophobiaMode(true);
        String inhibitorIcon = "graphics/exiledSector/items/crafting/prefix_inhibitor.png";

        assertEquals(inhibitorIcon, ArachnophobiaMode.iconPath(CraftingInhibitor.PREFIX.itemId(), inhibitorIcon));
    }

    private void arachnophobiaMode(boolean enabled) {
        game.luna().set(ArachnophobiaMode.FIELD_ID, enabled);
        ArachnophobiaMode.reloadSettings();
    }
}
