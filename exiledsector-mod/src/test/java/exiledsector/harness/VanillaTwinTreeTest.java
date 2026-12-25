package exiledsector.harness;

import com.fs.starfarer.api.campaign.BattleAPI;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.campaign.FleetInflater;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.characters.MutableCharacterStatsAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.fleets.DefaultFleetInflater;
import com.fs.starfarer.api.impl.campaign.fleets.DefaultFleetInflaterParams;
import com.fs.starfarer.api.loading.VariantSource;
import com.fs.starfarer.campaign.rules.Memory;
import exiledsector.effectsource.SkillTreeHullMod;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.layout.SkillNodeDecoration;
import exiledsector.skills.npc.inflate.NpcInflaterPlugin;
import exiledsector.skills.npc.level.NpcTreeConfig;
import exiledsector.skills.npc.record.NpcTreeRecords;
import exiledsector.skills.npc.record.NpcTreeTag;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static exiledsector.skills.TestTrees.type;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class VanillaTwinTreeTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private final LocationAPI location = mock(LocationAPI.class);
    private CampaignFleetAPI playerFleet;

    @BeforeEach
    void setUp() {
        SkillTree.register(new SkillNode("root_1", type("root", SkillTier.ROOT).build(), List.of(), 0f, 0f, SkillNodeDecoration.NONE, List.of()));
        SkillTree.register(new SkillNode("a_1", type("a", SkillTier.SMALL).build(), List.of("root_1"), 0f, 0f, SkillNodeDecoration.NONE, List.of()));
        MutableCharacterStatsAPI playerStats = mock(MutableCharacterStatsAPI.class);
        when(playerStats.getLevel()).thenReturn(15);
        when(game.sector().getPlayerStats()).thenReturn(playerStats);
        when(game.sector().getSeedString()).thenReturn("SEED-1");
        playerFleet = game.playerFleet();
        when(playerFleet.getContainingLocation()).thenReturn(location);
        when(playerFleet.getLocation()).thenReturn(new Vector2f(0f, 0f));
        game.luna().set(NpcTreeConfig.LEVEL_CAPS_FIELD_ID, true);
    }

    private static FleetMemberAPI officeredMember(String id) {
        Set<String> hullMods = new LinkedHashSet<>();
        List<String> tags = new ArrayList<>();
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        ShipHullSpecAPI hullSpec = mock(ShipHullSpecAPI.class);
        when(hullSpec.getHullSize()).thenReturn(HullSize.DESTROYER);
        when(hullSpec.getShieldType()).thenReturn(ShieldType.FRONT);
        when(variant.getHullSpec()).thenReturn(hullSpec);
        when(variant.getSource()).thenReturn(VariantSource.REFIT);
        when(variant.getHullMods()).thenAnswer(invocation -> new LinkedHashSet<>(hullMods));
        when(variant.hasHullMod(anyString())).thenAnswer(invocation -> hullMods.contains((String) invocation.getArgument(0)));
        doAnswer(invocation -> hullMods.add(invocation.getArgument(0))).when(variant).addMod(anyString());
        doAnswer(invocation -> hullMods.remove((String) invocation.getArgument(0))).when(variant).removeMod(anyString());
        when(variant.getTags()).thenAnswer(invocation -> new ArrayList<>(tags));
        doAnswer(invocation -> tags.add(invocation.getArgument(0))).when(variant).addTag(anyString());
        doAnswer(invocation -> tags.remove((String) invocation.getArgument(0))).when(variant).removeTag(anyString());
        PersonAPI captain = mock(PersonAPI.class);
        when(captain.isDefault()).thenReturn(false);
        return TestMember.member(id).variant(variant).captain(captain).build();
    }

    private CampaignFleetAPI npcFleet(String fleetId, FleetMemberAPI member) {
        CampaignFleetAPI npcFleet = mock(CampaignFleetAPI.class);
        when(npcFleet.getId()).thenReturn(fleetId);
        when(npcFleet.getContainingLocation()).thenReturn(location);
        when(npcFleet.getLocation()).thenReturn(new Vector2f(100f, 0f));
        FleetDataAPI fleetData = mock(FleetDataAPI.class);
        when(fleetData.getMembersListCopy()).thenReturn(List.of(member));
        when(npcFleet.getFleetData()).thenReturn(fleetData);
        when(npcFleet.getFaction()).thenReturn(mock(FactionAPI.class));
        when(npcFleet.getMemoryWithoutUpdate()).thenReturn(new Memory());
        return npcFleet;
    }

    @Test
    void aVanillaTwinPulledIntoABattleKeepsItsVanillaFitAndGetsNoTreeWhileItsOpponentDoes() {
        FleetMemberAPI twinMember = officeredMember("twin_1");
        CampaignFleetAPI twin = npcFleet("twin", twinMember);
        TestFleet.inflatesThrough(twin, new DefaultFleetInflater(new DefaultFleetInflaterParams()));
        assertNull(PipelineFleetStep.keepVanillaAutofit(twin));
        twin.setInflated(true);
        FleetInflater vanillaInflater = twin.getInflater();
        FleetMemberAPI opponentMember = officeredMember("opponent_1");
        CampaignFleetAPI opponent = npcFleet("opponent", opponentMember);
        BattleAPI battle = mock(BattleAPI.class);
        when(battle.getBothSides()).thenReturn(List.of(playerFleet, twin, opponent));
        when(twin.getBattle()).thenReturn(battle);

        new NpcInflaterPlugin().pickBattleCreationPlugin(twin);

        assertNotNull(NpcTreeTag.find(opponentMember.getVariant()));
        assertSame(vanillaInflater, twin.getInflater());
        assertEquals(NpcTreeRecords.NOT_LEVELLED, NpcTreeRecords.of(twin.getMemoryWithoutUpdate()).get("twin_1"));
        assertNull(NpcTreeTag.find(twinMember.getVariant()));
        assertFalse(twinMember.getVariant().getHullMods().contains(SkillTreeHullMod.ID));
        assertTrue(twin.isInflated());
    }
}
