package exiledsector.items.subroutine.doctrine;

import com.fs.starfarer.api.campaign.FactionAPI;
import exiledsector.items.Item;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.TestItemRows;
import exiledsector.items.ItemFixtures;
import exiledsector.items.subroutine.SubroutineKind;
import exiledsector.testkit.TestGame;
import exiledsector.ui.cargo.AnchorLook;
import exiledsector.ui.cargo.CargoIconLook;
import exiledsector.ui.cargo.CargoIconLooks;
import exiledsector.ui.cargo.DoctrineIconFx;
import exiledsector.ui.cargo.DoctrineLook;
import exiledsector.ui.cargo.DoctrineScreen;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.awt.Color;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DoctrineIconLookTest {

    private static final String HEGEMONY = "doctrine_hegemony_test";
    private static final String MODDED = "doctrine_modded_test";
    private static final String PLAIN_ICON = "doctrine_plain_icon_test";
    private static final String NO_ARCHIVE = "doctrine_no_archive_test";
    private static final Color HEGEMONY_UI = new Color(245, 150, 30);
    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @BeforeEach
    void setUp() throws Exception {
        FactionAPI hegemony = mock(FactionAPI.class);
        when(hegemony.getBaseUIColor()).thenReturn(HEGEMONY_UI);
        when(game.sector().getFaction("hegemony")).thenReturn(hegemony);
        TestItemRows.register(new JSONArray()
                .put(stillRow(HEGEMONY, "hegemony"))
                .put(stillRow(MODDED, "modded"))
                .put(ItemFixtures.subroutineRow(PLAIN_ICON, SubroutineKind.DOCTRINE))
                .put(stillRow(NO_ARCHIVE, "hegemony")));
        DoctrineArchives.register(new JSONArray()
                .put(archiveRow(HEGEMONY, "hegemony"))
                .put(archiveRow(MODDED, "some_modded_faction"))
                .put(archiveRow(PLAIN_ICON, "hegemony")));
    }

    private static JSONObject stillRow(String id, String suffix) throws Exception {
        return ItemFixtures.subroutineRow(id, SubroutineKind.DOCTRINE).put("icon", DoctrineIconFx.STILL_PREFIX + suffix + ".png");
    }

    private static JSONObject archiveRow(String id, String factionId) throws Exception {
        return new JSONObject().put("id", id).put("behaviour", "REWRITE").put("radius", "large").put("faction", factionId)
                .put("notables", "some_notable");
    }

    private static Item doctrine(String definitionId) {
        return ItemData.rolled(ItemDefinitions.get(definitionId), 3L).create("socketable_3");
    }

    @Test
    void aDoctrineArchiveWithItsStillIconShowsItsFactionScreenInTheFactionUiColour() {
        CargoIconLook look = CargoIconLooks.forItem(doctrine(HEGEMONY));

        assertEquals(DoctrineLook.of(DoctrineScreen.SEAL, "hegemony"), look.art());
        assertEquals(HEGEMONY_UI, look.color());
        assertTrue(look.framed());
        assertTrue(look.ownArt());
        assertFalse(look.art() instanceof AnchorLook);
        assertEquals(look.art(), look.unframed().art());
        assertEquals(DoctrineIconFx.EMBLEM_PREFIX + "hegemony.png", ((DoctrineLook) look.art()).emblemPath());
    }

    @Test
    void aFactionWithNoScreenOfItsOwnGetsThePlainReadoutAndFallsBackToTheRarityColour() {
        Item modded = doctrine(MODDED);
        CargoIconLook look = CargoIconLooks.forItem(modded);

        assertEquals(DoctrineScreen.READOUT, ((DoctrineLook) look.art()).screen());
        assertEquals(modded.frameColor(), look.color());
    }

    @Test
    void aDoctrineWithAnotherIconOrNoArchiveRowKeepsTheRarityLook() {
        assertFalse(CargoIconLooks.forItem(doctrine(PLAIN_ICON)).art() instanceof DoctrineLook);
        assertFalse(CargoIconLooks.forItem(doctrine(NO_ARCHIVE)).art() instanceof DoctrineLook);
        assertFalse(CargoIconLooks.forItem(doctrine(PLAIN_ICON)).ownArt());
    }
}
