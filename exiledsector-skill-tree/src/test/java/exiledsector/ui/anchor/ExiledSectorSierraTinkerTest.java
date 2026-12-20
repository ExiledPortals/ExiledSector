package exiledsector.ui.anchor;

import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.SpecialItemData;
import com.fs.starfarer.api.campaign.TextPanelAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.rulecmd.AddRemoveCommodity;
import com.fs.starfarer.api.ui.LabelAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.items.ItemData;
import exiledsector.items.anchor.AnchorRows;
import exiledsector.items.anchor.WormholeAnchorDefinitions;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTreeSetting;
import exiledsector.skills.TestTrees;
import exiledsector.skills.tags.SkillTags;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestMember;
import org.json.JSONArray;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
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
class ExiledSectorSierraTinkerTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private MockedStatic<AddRemoveCommodity> addRemoveMock;
    private CargoAPI cargo;
    private InteractionDialogAPI dialog;
    private LabelAPI label;
    private final List<FleetMemberAPI> members = new ArrayList<>();
    private boolean melodicEnabled = true;
    private final ExiledSectorSierraTinker command = new ExiledSectorSierraTinker(new Random(5L), () -> melodicEnabled);

    @BeforeEach
    void setUp() throws Exception {
        addRemoveMock = Mockito.mockStatic(AddRemoveCommodity.class);
        when(game.playerFleetData().getMembersListCopy()).thenAnswer(call -> new ArrayList<>(members));
        game.settings();
        cargo = game.cargo();
        when(cargo.getStacksCopy()).thenReturn(List.of());
        TestTrees.taggedNode("melodic_wormhole_1", SkillTier.WORMHOLE_EXIT, SkillTags.MELODIC_VOLUME);
        WormholeAnchorDefinitions.register(new JSONArray().put(AnchorRows.row(ExiledSectorSierraTinker.ANCHOR_ID, SkillTags.MELODIC_VOLUME,
                "melodic_wormhole_1").put("story_only", "true")));
        dialog = mock(InteractionDialogAPI.class);
        TextPanelAPI text = mock(TextPanelAPI.class);
        label = mock(LabelAPI.class);
        when(text.addPara(anyString(), (Color) any(), (Color) any(), anyString())).thenReturn(label);
        when(dialog.getTextPanel()).thenReturn(text);
    }

    @AfterEach
    void tearDown() {
        addRemoveMock.close();
    }

    private boolean run(String... params) {
        List<Misc.Token> tokens = Arrays.stream(params).map(param -> new Misc.Token(param, Misc.TokenType.LITERAL)).toList();
        return command.execute("rule", dialog, tokens, Map.of());
    }

    private void addMember(String baseHullId) {
        members.add(TestMember.member().hullSpec(TestHullSpec.hullSpec().baseHullId(baseHullId).build()).build());
    }

    @Test
    void theTopicsAreOfferedOnlyWhileTheMelodicVolumeAndTheSkillTreeAreOn() {
        assertTrue(run(ExiledSectorSierraTinker.NEXT, ExiledSectorSierraTinker.PLEDGE));

        melodicEnabled = false;
        assertFalse(run(ExiledSectorSierraTinker.NEXT, ExiledSectorSierraTinker.PLEDGE));

        melodicEnabled = true;
        SkillTreeSetting.setEnabledForTests(false);
        assertFalse(run(ExiledSectorSierraTinker.NEXT, ExiledSectorSierraTinker.PLEDGE));
    }

    @Test
    void onlyTheFirstTopicStillOwedIsOfferedSoTheyPlayInOrder() {
        addMember(ExiledSectorSierraTinker.VOW_HULL_ID);
        addMember(ExiledSectorSierraTinker.RAPHAEL_HULL_ID);
        game.memory().set(ExiledSectorSierraTinker.DAYS_WITH_SIERRA_KEY, 200f);

        for (String topic : ExiledSectorSierraTinker.TOPICS) {
            assertTrue(run(ExiledSectorSierraTinker.NEXT, topic), topic);
            ExiledSectorSierraTinker.TOPICS.stream().filter(later -> !later.equals(topic))
                    .forEach(other -> assertFalse(run(ExiledSectorSierraTinker.NEXT, other), topic + " before " + other));
            assertTrue(run(ExiledSectorSierraTinker.GIVE, topic), topic);
        }

        assertNull(ExiledSectorSierraTinker.nextTopic(game.memory(), game.playerFleet()));
    }

    @Test
    void aTopicWhoseShipOrTimeIsMissingIsSkippedUntilItIsDue() {
        game.memory().set(ExiledSectorSierraTinker.givenFlag(ExiledSectorSierraTinker.PLEDGE), true);
        addMember(ExiledSectorSierraTinker.RAPHAEL_HULL_ID);

        assertTrue(run(ExiledSectorSierraTinker.NEXT, ExiledSectorSierraTinker.RAPHAEL));

        addMember(ExiledSectorSierraTinker.VOW_HULL_ID);
        assertTrue(run(ExiledSectorSierraTinker.NEXT, ExiledSectorSierraTinker.VOW));
        assertFalse(run(ExiledSectorSierraTinker.NEXT, ExiledSectorSierraTinker.RAPHAEL));
    }

    @Test
    void theGivenFlagsKeepTheirSavedNames() {
        assertEquals("$exiledSector_sierraTinkeredPledge", ExiledSectorSierraTinker.givenFlag(ExiledSectorSierraTinker.PLEDGE));
        assertEquals("$exiledSector_sierraTinkeredMusing", ExiledSectorSierraTinker.givenFlag(ExiledSectorSierraTinker.MUSING));
    }

    @Test
    void sierraHandsOverTheMelodicAnchorWithHerLineHighlighted() {
        assertTrue(run(ExiledSectorSierraTinker.GIVE, "vow"));

        ArgumentCaptor<SpecialItemData> given = ArgumentCaptor.forClass(SpecialItemData.class);
        verify(cargo).addSpecial(given.capture(), eq(1f));
        assertEquals(ExiledSectorSierraTinker.ANCHOR_ID, ItemData.of(given.getValue()).definitionId());
        ArgumentCaptor<String[]> highlights = ArgumentCaptor.forClass(String[].class);
        verify(label).setHighlight(highlights.capture());
        assertEquals(2, highlights.getValue().length);
    }

    @Test
    void everyTopicHasALineAndAnUnknownTopicGivesNothing() {
        for (String topic : ExiledSectorSierraTinker.TOPICS) {
            assertTrue(run(ExiledSectorSierraTinker.GIVE, topic), topic);
        }
        verify(cargo, Mockito.times(ExiledSectorSierraTinker.TOPICS.size())).addSpecial(any(), anyFloat());

        assertFalse(run(ExiledSectorSierraTinker.GIVE, "covenant"));
        verify(cargo, Mockito.times(ExiledSectorSierraTinker.TOPICS.size())).addSpecial(any(), anyFloat());
    }

    @Test
    void nothingIsGivenWhileTheMelodicVolumeIsOff() {
        melodicEnabled = false;

        assertFalse(run(ExiledSectorSierraTinker.GIVE, "pledge"));

        verify(cargo, never()).addSpecial(any(), anyFloat());
    }
}
