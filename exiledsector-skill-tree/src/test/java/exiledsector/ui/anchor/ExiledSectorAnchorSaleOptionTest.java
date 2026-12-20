package exiledsector.ui.anchor;

import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.OptionPanelAPI;
import com.fs.starfarer.api.campaign.RepLevel;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.SpecialItemData;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.characters.RelationshipAPI;
import com.fs.starfarer.api.impl.campaign.rulecmd.AddRemoveCommodity;
import com.fs.starfarer.api.impl.campaign.rulecmd.FireAll;
import com.fs.starfarer.api.util.Misc;
import com.fs.starfarer.api.util.MutableValue;
import exiledsector.items.ItemData;
import exiledsector.items.anchor.AnchorRows;
import exiledsector.items.anchor.JanusDevice;
import exiledsector.items.anchor.WormholeAnchorDefinitions;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillTreeSetting;
import exiledsector.skills.TestTrees;
import exiledsector.skills.layout.SkillNodeDecoration;
import exiledsector.skills.unlock.NodeGates;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestGame;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class ExiledSectorAnchorSaleOptionTest {

    private static final String ANCHOR = "wormhole_anchor_redacted";
    private static final String OPTION_ID = ExiledSectorAnchorSaleOption.OPTION_ID_PREFIX + ANCHOR;
    private static final String WITHHELD_FLAG = "$test_remnantFought";
    private static final int PRICE = 200000;

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private MockedStatic<AddRemoveCommodity> addRemoveMock;
    private MockedStatic<FireAll> fireAllMock;
    private final MutableValue credits = new MutableValue(PRICE);
    private CargoAPI cargo;
    private InteractionDialogAPI dialog;
    private OptionPanelAPI options;
    private RepLevel midnightLevel = RepLevel.FRIENDLY;
    private final ExiledSectorAnchorSaleOption command = new ExiledSectorAnchorSaleOption(new Random(5L));

    @BeforeEach
    void setUp() throws Exception {
        addRemoveMock = Mockito.mockStatic(AddRemoveCommodity.class);
        fireAllMock = Mockito.mockStatic(FireAll.class);
        when(game.sector().getPlayerMemoryWithoutUpdate()).thenReturn(game.memory());
        game.memory().set(JanusDevice.FLAG, true);
        game.memory().set(WITHHELD_FLAG, true);
        game.settings();
        cargo = game.cargo();
        when(cargo.getCredits()).thenReturn(credits);
        when(cargo.getStacksCopy()).thenReturn(List.of());
        NodeGates.register(new JSONObject("{\"gate_remnant_fought\": {\"unlockConditions\": [{\"type\": \"memoryFlag\", \"key\": \""
                + WITHHELD_FLAG + "\"}]}}"));
        SkillTree.register(new SkillNode("REDACTED_2", TestTrees.registered(TestTrees.type("wormhole_exit", "Wormhole Exit", SkillTier.WORMHOLE_EXIT).build()),
                List.of(), 0f, 0f, SkillNodeDecoration.NONE, List.of("REDACTED", "gate_remnant_fought")));
        WormholeAnchorDefinitions.register(new JSONArray().put(AnchorRows.row(ANCHOR, "REDACTED", "REDACTED_2").put("price", String.valueOf(PRICE))));
        dialog = mock(InteractionDialogAPI.class);
        options = mock(OptionPanelAPI.class);
        when(dialog.getOptionPanel()).thenReturn(options);
        RelationshipAPI relationship = mock(RelationshipAPI.class);
        when(relationship.isAtWorst(any())).thenAnswer(call -> midnightLevel.isAtWorst(call.getArgument(0)));
        PersonAPI midnight = mock(PersonAPI.class);
        when(midnight.getRelToPlayer()).thenReturn(relationship);
        when(midnight.getNameString()).thenReturn("Midnight");
        SectorEntityToken station = mock(SectorEntityToken.class);
        when(station.getActivePerson()).thenReturn(midnight);
        when(dialog.getInteractionTarget()).thenReturn(station);
    }

    @AfterEach
    void tearDown() {
        fireAllMock.close();
        addRemoveMock.close();
    }

    private boolean run(String... params) {
        List<Misc.Token> tokens = Arrays.stream(params).map(param -> new Misc.Token(param, Misc.TokenType.LITERAL)).toList();
        return command.execute("rule", dialog, tokens, Map.of());
    }

    @Test
    void anAffordableAnchorIsOfferedBehindAConfirmation() {
        assertTrue(run(ANCHOR, "FRIENDLY"));

        verify(options).addOption(anyString(), eq(OPTION_ID), anyString());
        verify(options).addOptionConfirmation(eq(OPTION_ID), anyString(), anyString(), anyString());
        verify(options, never()).setEnabled(eq(OPTION_ID), eq(false));
    }

    @Test
    void anAnchorThePlayerCannotAffordIsShownDisabled() {
        credits.set(PRICE - 1f);

        assertTrue(run(ANCHOR, "FRIENDLY"));

        verify(options).addOption(anyString(), eq(OPTION_ID), anyString());
        verify(options).setEnabled(OPTION_ID, false);
    }

    @Test
    void nothingIsOfferedWhileTheAnchorIsWithheldOrTheSkillTreeIsOff() {
        game.memory().set(WITHHELD_FLAG, false);
        assertFalse(run(ANCHOR, "FRIENDLY"));

        game.memory().set(WITHHELD_FLAG, true);
        SkillTreeSetting.setEnabledForTests(false);
        assertFalse(run(ANCHOR, "FRIENDLY"));

        verify(options, never()).addOption(anyString(), anyString(), anyString());
    }

    @Test
    void belowTheRequiredStandingTheOptionIsGreyedOutWithTheRequirement() {
        midnightLevel = RepLevel.WELCOMING;

        assertTrue(run(ANCHOR, "FRIENDLY"));

        ArgumentCaptor<String> tooltip = ArgumentCaptor.forClass(String.class);
        verify(options).addOption(anyString(), eq(OPTION_ID), tooltip.capture());
        assertTrue(tooltip.getValue().contains("Midnight") && tooltip.getValue().contains(RepLevel.FRIENDLY.getDisplayName()), tooltip.getValue());
        verify(options).setEnabled(OPTION_ID, false);
        verify(options, never()).addOptionConfirmation(anyString(), anyString(), anyString(), anyString());
    }

    @Test
    void buyingBelowTheRequiredStandingChangesNothing() {
        midnightLevel = RepLevel.WELCOMING;

        assertTrue(run(ANCHOR, "FRIENDLY", ExiledSectorAnchorSaleOption.BUY));

        assertEquals(PRICE, credits.get());
        verify(cargo, never()).addSpecial(any(), anyFloat());
    }

    @Test
    void buyingTakesThePriceAndAddsTheAnchorToTheCargo() {
        assertTrue(run(ANCHOR, "FRIENDLY", ExiledSectorAnchorSaleOption.BUY));

        assertEquals(0f, credits.get());
        ArgumentCaptor<SpecialItemData> bought = ArgumentCaptor.forClass(SpecialItemData.class);
        verify(cargo).addSpecial(bought.capture(), eq(1f));
        assertEquals(ANCHOR, ItemData.of(bought.getValue()).definitionId());
        assertFalse(ItemData.isMarketListing(bought.getValue()));
        fireAllMock.verify(() -> FireAll.fire(null, dialog, Map.of(), ExiledSectorAnchorSaleOption.POPULATE_OPTIONS));
    }

    @Test
    void buyingWithoutEnoughCreditsChangesNothing() {
        credits.set(PRICE - 1f);

        assertTrue(run(ANCHOR, "FRIENDLY", ExiledSectorAnchorSaleOption.BUY));

        assertEquals(PRICE - 1f, credits.get());
        verify(cargo, never()).addSpecial(any(), anyFloat());
    }
}
