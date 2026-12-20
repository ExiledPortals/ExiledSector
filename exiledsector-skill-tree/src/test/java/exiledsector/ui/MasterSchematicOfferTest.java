package exiledsector.ui;

import com.fs.starfarer.api.campaign.CargoStackAPI;
import com.fs.starfarer.api.campaign.CustomUIPanelPlugin;
import com.fs.starfarer.api.campaign.SpecialItemData;
import com.fs.starfarer.api.input.InputEventAPI;
import com.fs.starfarer.api.ui.CustomPanelAPI;
import com.fs.starfarer.api.ui.PositionAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import exiledsector.items.ItemStore;
import exiledsector.items.schematic.MasterSchematic;
import exiledsector.items.schematic.MasterSchematicSetting;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestGame;
import exiledsector.ui.util.FramedPanelPlugin;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.input.Keyboard;
import org.mockito.ArgumentCaptor;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class MasterSchematicOfferTest {

    private static final String SHIP_ID = "locked-ship";

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private final TooltipMakerAPI dialogElement = mock(TooltipMakerAPI.class, RETURNS_DEEP_STUBS);
    private final List<CustomUIPanelPlugin> createdPlugins = new ArrayList<>();
    private final CustomPanelAPI hostPanel = mock(CustomPanelAPI.class, RETURNS_DEEP_STUBS);
    private final AtomicInteger usedCount = new AtomicInteger();
    private final AtomicInteger declinedCount = new AtomicInteger();
    private MasterSchematicOffer offer;

    @BeforeEach
    void setUp() {
        MasterSchematic.requiredWhen(MasterSchematicSetting::required);
        game.luna().set(MasterSchematicSetting.REQUIRED_FIELD_ID, true);
        MasterSchematicSetting.reloadSettings();
        when(game.cargo().getStacksCopy()).thenReturn(List.of());
        PositionAPI hostPosition = mock(PositionAPI.class);
        when(hostPosition.getWidth()).thenReturn(1920f);
        when(hostPosition.getHeight()).thenReturn(1080f);
        when(hostPanel.getPosition()).thenReturn(hostPosition);
        when(game.settings().createCustom(anyFloat(), anyFloat(), any())).thenAnswer(invocation -> {
            createdPlugins.add(invocation.getArgument(2));
            CustomPanelAPI created = mock(CustomPanelAPI.class, RETURNS_DEEP_STUBS);
            when(created.createUIElement(anyFloat(), anyFloat(), anyBoolean())).thenReturn(dialogElement);
            return created;
        });
    }

    private void openOffer() {
        offer = MasterSchematicOffer.open(hostPanel, SHIP_ID, usedCount::incrementAndGet, declinedCount::incrementAndGet);
    }

    private List<Object> buttonIds() {
        ArgumentCaptor<Object> ids = ArgumentCaptor.forClass(Object.class);
        verify(dialogElement, atLeastOnce()).addButton(anyString(), ids.capture(), anyFloat(), anyFloat(), anyFloat());
        return ids.getAllValues();
    }

    private void press(MasterSchematicOffer.Choice choice) {
        FramedPanelPlugin dialogPlugin = (FramedPanelPlugin) createdPlugins.stream().filter(FramedPanelPlugin.class::isInstance).findFirst()
                .orElseThrow();
        dialogPlugin.buttonPressed(choice);
        offer.advance(0f);
    }

    private static boolean treeOpened() {
        return ShipSkillDataManager.get(SHIP_ID).isMasterSchematicd();
    }

    @Test
    void usingOneOpensTheShipsTreeForGoodAndConsumesIt() {
        ItemStore.get().addMasterSchematics(2);
        openOffer();

        assertEquals(List.of(MasterSchematicOffer.Choice.USE, MasterSchematicOffer.Choice.DECLINE), buttonIds());
        press(MasterSchematicOffer.Choice.USE);

        assertTrue(treeOpened());
        assertEquals(1, ItemStore.get().masterSchematicCount());
        assertEquals(1, usedCount.get());
        assertEquals(0, declinedCount.get());
    }

    @Test
    void cancellingKeepsTheSchematicAndTheTreeLocked() {
        ItemStore.get().addMasterSchematics(1);
        openOffer();

        press(MasterSchematicOffer.Choice.DECLINE);

        assertFalse(treeOpened());
        assertEquals(1, ItemStore.get().masterSchematicCount());
        assertEquals(0, usedCount.get());
        assertEquals(1, declinedCount.get());
    }

    @Test
    void withNoneInStorageItRefusesWithOnlyAButtonToCloseIt() {
        openOffer();

        assertEquals(List.of(MasterSchematicOffer.Choice.DECLINE), buttonIds());
        press(MasterSchematicOffer.Choice.DECLINE);

        assertFalse(treeOpened());
        assertEquals(1, declinedCount.get());
    }

    @Test
    void aSchematicStillInCargoMovesToStorageAndCanBeUsed() {
        CargoStackAPI stack = mock(CargoStackAPI.class);
        when(stack.getSpecialDataIfSpecial()).thenReturn(new SpecialItemData(MasterSchematic.ITEM_ID, null));
        when(stack.getSize()).thenReturn(1f);
        when(game.cargo().getStacksCopy()).thenReturn(List.of(stack));

        openOffer();

        verify(game.cargo()).removeStack(stack);
        assertEquals(List.of(MasterSchematicOffer.Choice.USE, MasterSchematicOffer.Choice.DECLINE), buttonIds());
        press(MasterSchematicOffer.Choice.USE);
        assertTrue(treeOpened());
        assertEquals(0, ItemStore.get().masterSchematicCount());
    }

    @Test
    void escapeCancels() {
        ItemStore.get().addMasterSchematics(1);
        openOffer();
        InputEventAPI escape = mock(InputEventAPI.class);
        when(escape.isKeyboardEvent()).thenReturn(true);
        when(escape.isKeyDownEvent()).thenReturn(true);
        when(escape.getEventValue()).thenReturn(Keyboard.KEY_ESCAPE);

        offer.processInput(List.of(escape));
        offer.advance(0f);

        verify(escape).consume();
        assertEquals(1, declinedCount.get());
        assertEquals(1, ItemStore.get().masterSchematicCount());
    }

    @Test
    void aShipOpenedMeanwhileIsNotChargedASecondSchematic() {
        ItemStore.get().addMasterSchematics(1);
        openOffer();
        ShipSkillDataManager.get(SHIP_ID).unlockSkillTree();

        press(MasterSchematicOffer.Choice.USE);

        assertEquals(1, ItemStore.get().masterSchematicCount());
        assertEquals(0, usedCount.get());
        assertEquals(1, declinedCount.get());
    }
}
