package exiledsector.ui.anchor;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.ModManagerAPI;
import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.SpecialItemData;
import com.fs.starfarer.api.campaign.TextPanelAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.impl.campaign.rulecmd.AddRemoveCommodity;
import com.fs.starfarer.api.ui.LabelAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.MockSector;
import exiledsector.items.ItemData;
import exiledsector.items.anchor.AnchorRows;
import exiledsector.items.anchor.WormholeAnchorDefinitions;
import exiledsector.skills.ClearedSkillTreeExtension;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillTreeSetting;
import exiledsector.skills.SkillType;
import exiledsector.skills.layout.SkillNodeDecoration;
import exiledsector.skills.tags.SkillTags;
import lunalib.lunaSettings.LunaSettings;
import org.json.JSONArray;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.awt.Color;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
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

@ExtendWith(ClearedSkillTreeExtension.class)
class ExiledSectorSierraTinkerTest {

    private MockedStatic<LunaSettings> lunaSettingsMock;
    private MockedStatic<AddRemoveCommodity> addRemoveMock;
    private MockSector mockSector;
    private CargoAPI cargo;
    private InteractionDialogAPI dialog;
    private LabelAPI label;
    private boolean melodicEnabled = true;
    private final ExiledSectorSierraTinker command = new ExiledSectorSierraTinker(new Random(5L), () -> melodicEnabled);

    @BeforeEach
    void setUp() throws Exception {
        lunaSettingsMock = Mockito.mockStatic(LunaSettings.class);
        lunaSettingsMock.when(() -> LunaSettings.getBoolean(anyString(), anyString())).thenReturn(null);
        addRemoveMock = Mockito.mockStatic(AddRemoveCommodity.class);
        mockSector = new MockSector();
        when(mockSector.sector.getMemoryWithoutUpdate()).thenReturn(mock(MemoryAPI.class));
        SettingsAPI settings = mock(SettingsAPI.class);
        when(settings.getModManager()).thenReturn(mock(ModManagerAPI.class));
        mockSector.global.when(Global::getSettings).thenReturn(settings);
        cargo = mockSector.cargo();
        when(cargo.getStacksCopy()).thenReturn(List.of());
        SkillType exitType = new SkillType.Builder("wormhole_exit", "Wormhole Exit", "", SkillTier.WORMHOLE_EXIT).build();
        SkillTree.registerType(exitType);
        SkillTree.register(new SkillNode("melodic_wormhole_1", exitType, List.of(), 0f, 0f, SkillNodeDecoration.NONE,
                List.of(SkillTags.MELODIC_VOLUME)));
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
        SkillTreeSetting.setEnabledForTests(SkillTreeSetting.DEFAULT_ENABLED);
        WormholeAnchorDefinitions.clear();
        mockSector.close();
        addRemoveMock.close();
        lunaSettingsMock.close();
    }

    private boolean run(String... params) {
        List<Misc.Token> tokens = Arrays.stream(params).map(param -> new Misc.Token(param, Misc.TokenType.LITERAL)).toList();
        return command.execute("rule", dialog, tokens, Map.of());
    }

    @Test
    void theTopicsAreOfferedOnlyWhileTheMelodicVolumeAndTheSkillTreeAreOn() {
        assertTrue(run());

        melodicEnabled = false;
        assertFalse(run());

        melodicEnabled = true;
        SkillTreeSetting.setEnabledForTests(false);
        assertFalse(run());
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

    @Test
    void quotesAreFoundInEnglishAndChineseLines() {
        assertArrayEquals(new String[]{"\"Hi,\"", "\"there.\""}, ExiledSectorSierraTinker.quotes("\"Hi,\" she says. \"there.\""));
        assertArrayEquals(new String[]{"“你好”"}, ExiledSectorSierraTinker.quotes("塔拉说：“你好”"));
    }
}
