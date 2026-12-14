package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.PluginPick;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CampaignPlugin.PickPriority;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.campaign.FleetInflater;
import com.fs.starfarer.api.impl.campaign.fleets.DefaultFleetInflaterParams;
import com.fs.starfarer.api.impl.campaign.ids.Factions;
import exiledsector.compat.VariantsLibCompat;
import exiledsector.skills.SkillTreeSetting;
import exiledsector.skills.npc.level.NpcTreeConfig;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class NpcInflaterPluginTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private final NpcInflaterPlugin plugin = new NpcInflaterPlugin();

    private static CampaignFleetAPI npcFleet() {
        return TestFleet.of(TestMember.create());
    }

    private static DefaultFleetInflaterParams paramsFor(String factionId) {
        DefaultFleetInflaterParams params = new DefaultFleetInflaterParams();
        params.factionId = factionId;
        return params;
    }

    @Test
    void npcFleetsAreFittedByOurInflaterAheadOfVanillas() {
        PluginPick<FleetInflater> pick = plugin.pickFleetInflater(npcFleet(), paramsFor(Factions.HEGEMONY));

        assertInstanceOf(NpcFleetInflater.class, pick.plugin);
        assertEquals(PickPriority.MOD_GENERAL, pick.priority);
    }

    @Test
    void thePlayersFleetAndPlayerFactionShipsKeepTheVanillaInflater() {
        FactionAPI playerFaction = mock(FactionAPI.class);
        when(playerFaction.isPlayerFaction()).thenReturn(true);
        when(game.sector().getFaction(Factions.PLAYER)).thenReturn(playerFaction);
        CampaignFleetAPI playerFactionFleet = npcFleet();
        when(playerFactionFleet.getFaction()).thenReturn(playerFaction);

        assertNull(plugin.pickFleetInflater(TestFleet.fleet().player().members(TestMember.create()).build(), paramsFor(Factions.PLAYER)));
        assertNull(plugin.pickFleetInflater(playerFactionFleet, paramsFor(null)));
        assertNull(plugin.pickFleetInflater(npcFleet(), paramsFor(Factions.PLAYER)));
    }

    @Test
    void aTemporaryFleetThePlayerCommandsKeepsTheVanillaInflater() {
        PersonAPI player = mock(PersonAPI.class);
        when(player.isPlayer()).thenReturn(true);
        CampaignFleetAPI productionFleet = TestFleet.fleet().commander(player).members(TestMember.create()).build();

        assertNull(plugin.pickFleetInflater(productionFleet, paramsFor(Factions.HEGEMONY)));
    }

    @Test
    void otherInflaterParamsAndMissingFleetsAreLeftAlone() {
        assertNull(plugin.pickFleetInflater(npcFleet(), new Object()));
        assertNull(plugin.pickFleetInflater(npcFleet(), null));
        assertNull(plugin.pickFleetInflater(null, paramsFor(Factions.HEGEMONY)));
    }

    @Test
    void fleetsVariantsLibFitsWithoutAutofitAreLeftAlone() {
        CampaignFleetAPI fleet = npcFleet();
        fleet.getMemoryWithoutUpdate().set(VariantsLibCompat.NO_AUTOFIT_APPLIED_KEY, true);

        assertNull(plugin.pickFleetInflater(fleet, paramsFor(Factions.HEGEMONY)));
    }

    @Test
    void switchingOffNpcTreesOrTheSkillTreeDomainKeepsTheVanillaInflater() {
        game.luna().set(NpcTreeConfig.ENABLED_FIELD_ID, false);
        NpcTreeConfig.reloadSettings();
        assertNull(plugin.pickFleetInflater(npcFleet(), paramsFor(Factions.HEGEMONY)));

        game.luna().set(NpcTreeConfig.ENABLED_FIELD_ID, true);
        NpcTreeConfig.reloadSettings();
        SkillTreeSetting.setEnabledForTests(false);
        assertNull(plugin.pickFleetInflater(npcFleet(), paramsFor(Factions.HEGEMONY)));
    }
}
