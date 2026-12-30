package exiledsector.effects;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.characters.MutableCharacterStatsAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.ids.Factions;
import com.fs.starfarer.api.loading.VariantSource;
import com.fs.starfarer.campaign.rules.Memory;
import exiledsector.charts.ChartIds;
import exiledsector.items.anchor.WormholeAnchorDefinitions;
import exiledsector.items.anchor.WormholeAnchorLinks;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.ShipSkillData;
import exiledsector.skills.ShipTreeLinks;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.layout.SkillNodeDecoration;
import exiledsector.skills.npc.faction.TestFactionVolumes;
import exiledsector.skills.npc.level.NpcLevelCaps;
import exiledsector.skills.npc.level.NpcLevelCategory;
import exiledsector.skills.npc.level.NpcTreeConfig;
import exiledsector.skills.npc.record.NpcTreeRecords;
import exiledsector.skills.npc.record.NpcTreeTag;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.lwjgl.util.vector.Vector2f;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

import static exiledsector.skills.TestTrees.type;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class NpcFleetLevellerTest {

    private final AtomicLong sweepClockNanos = new AtomicLong();

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private MutableCharacterStatsAPI playerStats;
    private CampaignFleetAPI playerFleet;
    private LocationAPI location;

    @BeforeEach
    void setUp() {
        SkillTree.register(new SkillNode("root_1", type("root", SkillTier.ROOT).build(), List.of(), 0f, 0f, SkillNodeDecoration.NONE, List.of()));
        SkillTree.register(new SkillNode("a_1", type("a", SkillTier.SMALL).build(), List.of("root_1"), 0f, 0f, SkillNodeDecoration.NONE, List.of()));
        SkillTree.register(new SkillNode("armor_1", type("heavyarmor", SkillTier.NOTABLE)
                .exclusiveHullModIds(List.of("heavyarmor")).build(), List.of("a_1"), 0f, 0f, SkillNodeDecoration.NONE, List.of()));

        playerStats = mock(MutableCharacterStatsAPI.class);
        when(playerStats.getLevel()).thenReturn(15);
        location = mock(LocationAPI.class);
        playerFleet = game.playerFleet();
        when(playerFleet.getContainingLocation()).thenReturn(location);
        when(playerFleet.getLocation()).thenReturn(new Vector2f(0f, 0f));
        when(game.sector().getPlayerStats()).thenReturn(playerStats);
        when(game.sector().getSeedString()).thenReturn("SEED-1");
        game.luna().set(NpcTreeConfig.LEVEL_CAPS_FIELD_ID, true);
    }

    private static ShipVariantAPI statefulVariant(Set<String> hullMods, List<String> tags) {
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
        return variant;
    }

    private static FleetMemberAPI member(String id, ShipVariantAPI variant, boolean officered) {
        PersonAPI captain = mock(PersonAPI.class);
        when(captain.isDefault()).thenReturn(!officered);
        return TestMember.member(id).variant(variant).captain(captain).build();
    }

    private static CampaignFleetAPI fleet(String id, List<FleetMemberAPI> members, LocationAPI location, Vector2f position) {
        CampaignFleetAPI fleet = mock(CampaignFleetAPI.class);
        when(fleet.getId()).thenReturn(id);
        when(fleet.getContainingLocation()).thenReturn(location);
        when(fleet.getLocation()).thenReturn(position);
        when(fleet.getVisibilityLevelToPlayerFleet()).thenReturn(SectorEntityToken.VisibilityLevel.SENSOR_CONTACT);
        FleetDataAPI fleetData = mock(FleetDataAPI.class);
        when(fleetData.getMembersListCopy()).thenReturn(members);
        when(fleet.getFleetData()).thenReturn(fleetData);
        FactionAPI faction = mock(FactionAPI.class);
        when(fleet.getFaction()).thenReturn(faction);
        when(fleet.getMemoryWithoutUpdate()).thenReturn(Mockito.spy(new Memory()));
        return fleet;
    }

    private CampaignFleetAPI fleetOf(FleetMemberAPI... members) {
        return fleet("fleet-1", List.of(members), location, new Vector2f(100f, 0f));
    }

    private static Map<String, String> records(CampaignFleetAPI fleet) {
        return NpcTreeRecords.of(fleet.getMemoryWithoutUpdate());
    }

    private void setOtherShipChance(int percent) {
        game.luna().set(NpcTreeConfig.OTHER_SHIP_CHANCE_FIELD_ID, percent);
    }

    @Test
    void anOfficeredNpcShipGetsItsTreeTaggedOnItsVariantAndItsConvertedHullmodStripped() {
        Set<String> hullMods = new LinkedHashSet<>(List.of("heavyarmor", "hardenedshieldemitter"));
        List<String> tags = new ArrayList<>();
        FleetMemberAPI officered = member("m1", statefulVariant(hullMods, tags), true);

        NpcFleetLeveller.ensure(fleetOf(officered));

        String tag = NpcTreeTag.find(officered.getVariant());
        assertNotNull(tag);
        assertTrue(tag.endsWith("root_1,a_1,armor_1"));
        assertTrue(hullMods.contains(SkillTreeHullMod.ID));
        assertFalse(hullMods.contains("heavyarmor"));
        assertTrue(hullMods.contains("hardenedshieldemitter"));
    }

    @Test
    void aVariantRebuiltByReinflationGetsTheSameTreeReapplied() {
        Set<String> hullMods = new LinkedHashSet<>(List.of("heavyarmor"));
        List<String> tags = new ArrayList<>();
        FleetMemberAPI officered = member("m1", statefulVariant(hullMods, tags), true);
        CampaignFleetAPI fleet = fleetOf(officered);
        NpcFleetLeveller.ensure(fleet);
        String tag = NpcTreeTag.find(officered.getVariant());

        hullMods.clear();
        hullMods.add("heavyarmor");
        tags.clear();
        NpcFleetLeveller.ensure(fleet);

        assertEquals(tag, NpcTreeTag.find(officered.getVariant()));
        assertTrue(hullMods.contains(SkillTreeHullMod.ID));
        assertFalse(hullMods.contains("heavyarmor"));
    }

    @Test
    void identicalFleetsGetIdenticalTrees() {
        setOtherShipChance(100);
        FleetMemberAPI first = member("m1", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), false);
        FleetMemberAPI second = member("m1", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), false);

        NpcFleetLeveller.ensure(fleetOf(first));
        NpcFleetLeveller.ensure(fleetOf(second));

        assertEquals(NpcTreeTag.find(first.getVariant()), NpcTreeTag.find(second.getVariant()));
    }

    @Test
    void yourShipsDetachedIntoATaskGroupKeepTheirOwnTreeAndHullMods() {
        Set<String> hullMods = new LinkedHashSet<>(List.of("heavyarmor", SkillTreeHullMod.ID));
        ShipVariantAPI yourVariant = statefulVariant(hullMods, new ArrayList<>());
        when(yourVariant.getPermaMods()).thenReturn(new LinkedHashSet<>(List.of(SkillTreeHullMod.ID)));
        FleetMemberAPI yourShip = member("yours", yourVariant, true);
        ShipSkillData progress = new ShipSkillData();
        progress.addXp(10f);
        ShipSkillDataManager.put("levelled", progress);
        FleetMemberAPI yourLevelledShip = member("levelled", statefulVariant(new LinkedHashSet<>(List.of("heavyarmor")), new ArrayList<>()), true);
        CampaignFleetAPI taskGroup = fleetOf(yourShip, yourLevelledShip);
        when(taskGroup.getFaction().isPlayerFaction()).thenReturn(true);

        NpcFleetLeveller.ensure(taskGroup);

        assertNull(NpcTreeTag.find(yourShip.getVariant()));
        assertNull(NpcTreeTag.find(yourLevelledShip.getVariant()));
        assertTrue(hullMods.contains("heavyarmor"));
        assertTrue(yourLevelledShip.getVariant().hasHullMod("heavyarmor"));
        assertTrue(records(taskGroup).isEmpty());
    }

    @Test
    void aTreeGrownOverManyFramesMatchesOneBuiltInASingleFrame() {
        String singleFrameTag = secondMemberTagOfAFreshlyLevelledFleet();
        FleetMemberAPI first = member("first", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        FleetMemberAPI second = member("second", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        CampaignFleetAPI nearFleet = fleet("near-fleet", List.of(first, second), location, new Vector2f(100f, 0f));
        when(location.getFleets()).thenReturn(List.of(nearFleet));

        advanceUntilTagged(oneStepPerFrameSweep(), second);

        assertEquals(singleFrameTag, NpcTreeTag.find(second.getVariant()));
    }

    @Test
    void aMemberThatBecomesYourShipWhileItsTreeIsGrowingDoesNotHoldUpTheRest() {
        FleetMemberAPI first = member("first", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        FleetMemberAPI second = member("second", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        CampaignFleetAPI nearFleet = fleet("near-fleet", List.of(first, second), location, new Vector2f(100f, 0f));
        when(location.getFleets()).thenReturn(List.of(nearFleet));
        NpcFleetSweepScript script = oneStepPerFrameSweep();
        script.advance(0f);
        script.advance(0.01f);
        ShipSkillData progress = new ShipSkillData();
        progress.addXp(10f);
        ShipSkillDataManager.put("first", progress);

        advanceUntilTagged(script, second);

        assertNull(NpcTreeTag.find(first.getVariant()));
        assertNotNull(NpcTreeTag.find(second.getVariant()));
    }

    private NpcFleetSweepScript oneStepPerFrameSweep() {
        return new NpcFleetSweepScript(() -> sweepClockNanos.addAndGet(NpcFleetSweepScript.GENERATION_BUDGET_NANOS));
    }

    private int advanceUntilTagged(NpcFleetSweepScript script, FleetMemberAPI member) {
        int frames = 0;
        while (NpcTreeTag.find(member.getVariant()) == null) {
            assertTrue(frames < 10_000, "tree never finished growing");
            sweepClockNanos.addAndGet(NpcFleetSweepScript.BUDGET_REFILL_NANOS);
            script.advance(0.01f);
            frames++;
        }
        return frames;
    }

    private String secondMemberTagOfAFreshlyLevelledFleet() {
        FleetMemberAPI second = member("second", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        NpcFleetLeveller.ensure(fleet("near-fleet", List.of(member("first", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true), second),
                location, new Vector2f(100f, 0f)));
        return NpcTreeTag.find(second.getVariant());
    }

    @Test
    void aFactionShipSocketsItsFactionsRealAnchorToReachANotableInItsVolume() throws Exception {
        SkillTree.register(new SkillNode("socket_1", type("socket", SkillTier.SOCKET).build(), List.of("a_1"), 0f, 0f,
                SkillNodeDecoration.NONE, List.of("core")));
        SkillTree.register(new SkillNode("gate_far", type("wormhole_exit", SkillTier.WORMHOLE_EXIT).build(), List.of(), 0f, 0f,
                SkillNodeDecoration.NONE, List.of("hegemony")));
        SkillTree.register(new SkillNode("hegemony_notable", type("pride", SkillTier.NOTABLE).build(), List.of("gate_far"), 0f, 0f,
                SkillNodeDecoration.NONE, List.of("hegemony")));
        TestFactionVolumes.load(game.settings(), new JSONArray("[{\"faction\": \"hegemony\", \"volume\": \"hegemony\"}]"));
        WormholeAnchorDefinitions.register(new JSONArray().put(new JSONObject().put("id", "wormhole_anchor_hegemony").put("volume", "hegemony")
                .put("exit_node", "gate_far").put("name", "Hegemony Anchor").put("icon", "graphics/exiledSector/tree/base/nav_relay.png").put("rarity", "10")
                .put("description", "Opens a wormhole.")));
        WormholeAnchorLinks.install();
        FleetMemberAPI officered = member("m1", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        CampaignFleetAPI fleet = fleetOf(officered);
        when(fleet.getFaction().getId()).thenReturn("hegemony");

        NpcFleetLeveller.ensure(fleet);

        String tag = NpcTreeTag.find(officered.getVariant());
        assertTrue(tag.contains("socket_1") && tag.contains("gate_far") && tag.contains("hegemony_notable"), tag);
        assertTrue(tag.endsWith("|sockets:socket_1=npc:wormhole_anchor_hegemony/0"), tag);
        assertEquals("gate_far", ShipTreeLinks.anchorExit(NpcTreeTag.decode(tag), "socket_1"));
    }

    @Test
    void chartFleetsSeedTheirTreesFromTheChartNotFromRandomFleetAndShipIds() {
        String previous = "armor_1";
        for (int i = 0; i < 12; i++) {
            String id = "branch_" + i;
            SkillTree.register(new SkillNode(id, type(id, SkillTier.SMALL).build(), List.of(i % 2 == 0 ? "a_1" : previous), 0f, 0f, SkillNodeDecoration.NONE, List.of()));
            previous = id;
        }
        List<String> trees = new ArrayList<>();
        for (String ids : List.of("first", "second")) {
            FleetMemberAPI officered = member("ship_" + ids, statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
            CampaignFleetAPI fleet = fleet("fleet_" + ids, List.of(officered), location, new Vector2f(100f, 0f));
            fleet.getMemoryWithoutUpdate().set(ChartIds.TIER_MEMORY_KEY, 8);
            fleet.getMemoryWithoutUpdate().set(ChartIds.SEED_MEMORY_KEY, "chartseed");
            NpcFleetLeveller.ensure(fleet);
            trees.add(NpcTreeTag.find(officered.getVariant()));
        }

        assertNotNull(trees.get(0));
        assertEquals(trees.get(0), trees.get(1));
    }

    @Test
    void levelledShipsCarryTheirFleetsCapSoMergedBattleFleetsKeepIt() {
        FleetMemberAPI officered = member("m1", statefulVariant(new LinkedHashSet<>(), new ArrayList<>()), true);
        CampaignFleetAPI pirateFleet = fleetOf(officered);
        when(pirateFleet.getFaction().getCustomBoolean(Factions.CUSTOM_PIRATE_BEHAVIOR)).thenReturn(true);
        NpcFleetLeveller.ensure(pirateFleet);
        CampaignFleetAPI combinedFleet = fleetOf();
        FleetDataAPI combinedFleetData = mock(FleetDataAPI.class);
        when(combinedFleetData.getFleet()).thenReturn(combinedFleet);
        when(officered.getFleetData()).thenReturn(combinedFleetData);

        assertEquals(NpcLevelCategory.PIRATE.defaultCap(), NpcLevelCaps.capFor(officered, officered.getVariant()));
        assertEquals(NpcLevelCategory.FACTION.defaultCap(), NpcLevelCaps.capFor(officered));
    }
}
