package exiledsector.ui;

import com.fs.starfarer.api.EveryFrameScript;
import com.fs.starfarer.api.campaign.CustomUIPanelPlugin;
import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.ui.CustomPanelAPI;
import com.fs.starfarer.api.ui.PositionAPI;
import com.fs.starfarer.api.ui.UIPanelAPI;
import exiledsector.items.schematic.MasterSchematic;
import exiledsector.persistence.ShipRecords;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestVariant;
import lunalib.backend.ui.refit.RefitButtonAdder;
import lunalib.lunaRefit.LunaRefitManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SkillTreeRefitButtonTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    private final SkillTreeRefitButton button = new SkillTreeRefitButton();
    private final FleetMemberAPI parent = TestMember.create();
    private final FleetDataAPI fleetData = fleetOf(parent);
    private final FleetMemberAPI module = TestMember.member().fleetData(fleetData).build();

    private static FleetDataAPI fleetOf(FleetMemberAPI member) {
        FleetDataAPI fleetData = mock(FleetDataAPI.class);
        when(fleetData.getMembersListCopy()).thenReturn(List.of(member));
        return fleetData;
    }

    @Test
    void aPlainModuleTabOpensItsParentsTree() {
        when(parent.getFleetData()).thenReturn(fleetData);
        ShipVariantAPI plainVariant = TestVariant.create();

        assertTrue(button.hasPanel(parent, null, null));
        assertTrue(button.hasPanel(module, plainVariant, null));
        assertFalse(SkillTreeRefitButton.opensThroughParent(parent, null));
        assertTrue(SkillTreeRefitButton.opensThroughParent(module, plainVariant));
    }

    @Test
    void aModuleWithItsOwnModuleTreeOpensItsParentsTreeToo() {
        String moduleRecordId = ShipRecords.moduleRecordId("parent-1", "WS0001");
        ShipVariantAPI moduleVariant = TestVariant.variant().tags(ShipRecords.SHIP_TAG_PREFIX + moduleRecordId).build();

        try (MockedStatic<ShipSkillDataManager> records = Mockito.mockStatic(ShipSkillDataManager.class)) {
            records.when(() -> ShipSkillDataManager.find(moduleRecordId)).thenReturn(new ShipSkillData());

            assertTrue(SkillTreeRefitButton.opensThroughParent(module, moduleVariant));
        }
    }

    @Test
    void opensOnTheModuleTabOfAShipDockedWithATreeOfItsOwn() {
        ShipVariantAPI dockedVariant = TestVariant.variant().tags(ShipRecords.SHIP_TAG_PREFIX + "docked-core").build();

        try (MockedStatic<ShipSkillDataManager> records = Mockito.mockStatic(ShipSkillDataManager.class)) {
            records.when(() -> ShipSkillDataManager.find("docked-core")).thenReturn(new ShipSkillData());

            assertTrue(button.hasPanel(module, dockedVariant, null));
            assertFalse(SkillTreeRefitButton.opensThroughParent(module, dockedVariant));
        }
    }

    private final List<CustomUIPanelPlugin> createdPlugins = new ArrayList<>();

    private void requireMasterSchematics() {
        game.sector();
        MasterSchematic.requiredWhen(() -> true);
    }

    private CustomPanelAPI recordingCreatedPanels() {
        when(game.settings().createCustom(anyFloat(), anyFloat(), any())).thenAnswer(invocation -> {
            createdPlugins.add(invocation.getArgument(2));
            return panelWithSize();
        });
        return panelWithSize();
    }

    private static CustomPanelAPI panelWithSize() {
        CustomPanelAPI panel = mock(CustomPanelAPI.class, RETURNS_DEEP_STUBS);
        PositionAPI panelPosition = mock(PositionAPI.class);
        when(panelPosition.getWidth()).thenReturn(1920f);
        when(panelPosition.getHeight()).thenReturn(1080f);
        when(panel.getPosition()).thenReturn(panelPosition);
        return panel;
    }

    private boolean offered() {
        return createdPlugins.stream().anyMatch(MasterSchematicOffer.class::isInstance);
    }

    @Test
    void aLockedShipsButtonStaysClickableAndItsTooltipSaysHowToOpenIt() {
        requireMasterSchematics();
        ShipVariantAPI variant = parent.getVariant();

        assertTrue(button.isClickable(parent, variant, null));
        assertTrue(button.hasTooltip(parent, variant, null));
        assertSame(parent, SkillTreeRefitButton.lockedTreeOwner(parent, variant));

        ShipSkillDataManager.get(parent.getId()).unlockSkillTree();

        assertFalse(button.hasTooltip(parent, variant, null));
        assertNull(SkillTreeRefitButton.lockedTreeOwner(parent, variant));
    }

    @Test
    void nothingIsLockedWhileMasterSchematicsAreNotRequired() {
        game.sector();
        MasterSchematic.requiredWhen(() -> false);

        assertNull(SkillTreeRefitButton.lockedTreeOwner(parent, parent.getVariant()));
        assertFalse(button.hasTooltip(parent, parent.getVariant(), null));
    }

    @Test
    void openingTheTreeOnALockedShipFromTheRefitScreenOffersAMasterSchematicFirst() {
        requireMasterSchematics();
        recordingCreatedPanels();
        ShipVariantAPI variant = parent.getVariant();
        UIPanelAPI corePanel = mock(UIPanelAPI.class, RETURNS_DEEP_STUBS);
        RefitButtonAdder adder = mock(RefitButtonAdder.class);
        when(adder.getMember()).thenReturn(parent);
        when(adder.getVariant()).thenReturn(variant);
        when(adder.getCorePanel()).thenReturn(corePanel);
        List<EveryFrameScript> transientScripts = List.of(adder);
        when(game.sector().getTransientScripts()).thenReturn(transientScripts);

        try (MockedStatic<LunaRefitManager> refitButtons = Mockito.mockStatic(LunaRefitManager.class)) {
            refitButtons.when(() -> LunaRefitManager.getFirstButtonOfClass(SkillTreeRefitButton.class)).thenReturn(button);

            assertTrue(SkillTreeRefitButton.openPanel(null));
        }

        assertTrue(offered());
        assertFalse(createdPlugins.stream().anyMatch(SkillTreeCanvasPlugin.class::isInstance));
    }

    @Test
    void theLunaLibRefitButtonOnALockedShipOffersAMasterSchematicInsteadOfTheTree() {
        requireMasterSchematics();
        CustomPanelAPI backgroundPanel = recordingCreatedPanels();

        button.initPanel(backgroundPanel, parent, parent.getVariant(), null);

        assertTrue(offered());
        assertEquals(1, createdPlugins.stream().filter(MasterSchematicOffer.class::isInstance).count());
    }

    @Test
    void aModulesTreeIsLockedAndOpenedByItsParentsMasterSchematic() {
        requireMasterSchematics();
        when(game.playerFleetData().getMembersListCopy()).thenReturn(List.of(parent));
        FleetMemberAPI moduleMember = TestMember.member(ShipRecords.moduleRecordId(parent.getId(), "WS0001")).build();
        ShipSkillDataManager.get(moduleMember.getId()).unlockSkillTree();

        assertSame(parent, SkillTreeRefitButton.lockedTreeOwner(moduleMember, moduleMember.getVariant()));

        ShipSkillDataManager.get(parent.getId()).unlockSkillTree();

        assertNull(SkillTreeRefitButton.lockedTreeOwner(moduleMember, moduleMember.getVariant()));
    }
}
