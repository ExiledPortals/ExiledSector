package exiledsector.effects;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.characters.MutableCharacterStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.fleet.MutableFleetStatsAPI;
import com.fs.starfarer.api.loading.HullModSpecAPI;
import com.fs.starfarer.api.loading.VariantSource;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.PhantomHullModStatus;
import exiledsector.skills.ShipSkillData;
import exiledsector.skills.ShipTrees;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTreeSetting;
import exiledsector.skills.TestTrees;
import exiledsector.skills.progression.ShipLevelConfig;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestMember;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ShipTreeSyncTest {

    private static final String MILITARIZED_SUBSYSTEMS = "militarized_subsystems";

    @RegisterExtension
    final TestGame game = new TestGame();

    private FleetDataAPI fleetData;

    @BeforeEach
    void setUp() {
        CampaignFleetAPI playerFleet = game.playerFleet();
        fleetData = game.playerFleetData();
        MutableFleetStatsAPI fleetStats = mock(MutableFleetStatsAPI.class);
        when(playerFleet.getStats()).thenReturn(fleetStats);
        when(fleetStats.getDetectedRangeMod()).thenReturn(mock(StatBonus.class));
        when(playerFleet.isTransponderOn()).thenReturn(true);
        game.settings();
        when(fleetData.getMembersListCopy()).thenReturn(List.of());
        game.luna().set(ShipLevelConfig.LEVEL_FLOOR_PERCENT_FIELD_ID, 100);
    }

    static FleetMemberAPI mockMember(String id, boolean hasHullMod) {
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        when(variant.hasHullMod(SkillTreeHullMod.ID)).thenReturn(hasHullMod);
        when(variant.getSource()).thenReturn(VariantSource.REFIT);
        return TestMember.member(id).hullSpec(TestHullSpec.of(HullSize.FRIGATE)).variant(variant).build();
    }

    private CampaignFleetAPI playerFleet() {
        return game.playerFleet();
    }

    private static FleetMemberAPI recoveredNpc(String id, Set<String> hullMods, List<String> tags) {
        FleetMemberAPI member = mockMember(id, false);
        ShipVariantAPI variant = member.getVariant();
        when(variant.hasHullMod(anyString())).thenAnswer(invocation -> hullMods.contains((String) invocation.getArgument(0)));
        doAnswer(invocation -> hullMods.add(invocation.getArgument(0))).when(variant).addPermaMod(anyString());
        doAnswer(invocation -> hullMods.remove((String) invocation.getArgument(0))).when(variant).removeMod(anyString());
        when(variant.getTags()).thenAnswer(invocation -> new ArrayList<>(tags));
        doAnswer(invocation -> tags.remove((String) invocation.getArgument(0))).when(variant).removeTag(anyString());
        return member;
    }

    private static void registerNpcTreeNodes() {
        TestTrees.root("root_1", "Root");
        TestTrees.small("a_1", "root_1");
    }

    private static void registerChain(String... nodeIds) {
        String previous = "a_1";
        for (String nodeId : nodeIds) {
            TestTrees.small(nodeId, previous);
            previous = nodeId;
        }
    }

    @Test
    void aCapturedPaidNodeHoldingTheTreeTogetherStaysAndBecomesFreeInsteadOfANewerLeaf() {
        registerNpcTreeNodes();
        registerChain("b_1", "c_1");
        Set<String> hullMods = new HashSet<>(Set.of(SkillTreeHullMod.ID));
        List<String> tags = new ArrayList<>(List.of("exiledSector_npcTree|generated|2|root_1,a_1,c_1,b_1"));
        FleetMemberAPI member = recoveredNpc("captured", hullMods, tags);
        when(fleetData.getMembersListCopy()).thenReturn(List.of(member));

        ShipTreeSync.fleetChanged(playerFleet());

        ShipSkillData adopted = ShipSkillDataManager.get("captured");
        assertEquals(List.of("root_1", "a_1", "b_1"), List.copyOf(adopted.getAllocatedNodeIds()));
        assertEquals(0, ShipTrees.paidNodeCount(adopted));
        assertEquals(0, adopted.getBankedFreeAllocations());
    }

    @Test
    void aShipThatAlreadyHasSavedProgressKeepsItAndOnlyLosesTheNpcTag() {
        registerNpcTreeNodes();
        ShipSkillDataManager.get("returning").addXp(40f);
        List<String> tags = new ArrayList<>(List.of("exiledSector_npcTree|bulwark|3|root_1,a_1"));
        FleetMemberAPI member = recoveredNpc("returning", new HashSet<>(), tags);
        when(fleetData.getMembersListCopy()).thenReturn(List.of(member));

        ShipTreeSync.fleetChanged(playerFleet());

        ShipSkillData saved = ShipSkillDataManager.get("returning");
        assertTrue(saved.getAllocatedNodeIds().isEmpty());
        assertEquals(40f, saved.getXp());
        assertTrue(tags.isEmpty());
    }

    private static SkillNode registerMilitarizedNode() {
        PhantomHullModStatus.markActive(MILITARIZED_SUBSYSTEMS);
        return TestTrees.node("militarized_subsystems_1", TestTrees.type(MILITARIZED_SUBSYSTEMS, "Militarized Subsystems", SkillTier.NOTABLE)
                .phantomHullModIds(List.of(MILITARIZED_SUBSYSTEMS)).build());
    }

    @Test
    void syncingAVariantPlacesTheShipTagTheReserveAndThePhantomsInOnePass() {
        ShipTrees.allocate(ShipSkillDataManager.get("ship"), registerMilitarizedNode(), 1);
        when(game.settings().getHullModSpec(startsWith("exiledSector_opReserve_"))).thenReturn(mock(HullModSpecAPI.class));
        FleetMemberAPI member = mockMember("ship", true);
        ShipVariantAPI variant = member.getVariant();

        assertTrue(ShipTreeSync.syncVariant(member, variant));

        verify(variant).addTag("exiledSector_ship_ship");
        verify(variant).addMod(startsWith("exiledSector_opReserve_"));
        verify(variant).addPermaMod(MILITARIZED_SUBSYSTEMS);
        verify(variant).addTag("exiledSector_installed_" + MILITARIZED_SUBSYSTEMS);
    }

    @Test
    void whileASaveLoadsAShipWhoseTreeIsNotReadableYetKeepsItsTagAndPhantoms() {
        FleetMemberAPI loading = mockMember("loading-ship", true);
        ShipVariantAPI variant = loading.getVariant();
        when(variant.getTags()).thenReturn(List.of("exiledSector_ship_loading-ship"));
        Global.LOADING_SAVE = true;
        try {
            assertFalse(ShipTreeSync.syncVariant(loading, variant));
        } finally {
            Global.LOADING_SAVE = false;
        }

        verify(variant, never()).removeTag(anyString());
        verify(variant, never()).removePermaMod(anyString());
    }

    @Test
    void afterAnEngagementARecoveredNpcShipKeepsItsTreeAndIsRaisedToThePlayersLevel() {
        playerLevel(10);
        registerNpcTreeNodes();
        List<String> tags = new ArrayList<>(List.of("exiledSector_npcTree|bulwark|3|root_1,a_1"));
        FleetMemberAPI member = recoveredNpc("recovered", new HashSet<>(Set.of(SkillTreeHullMod.ID)), tags);
        when(fleetData.getMembersListCopy()).thenReturn(List.of(member));

        ShipTreeSync.afterPlayerEngagement(playerFleet());

        ShipSkillData data = ShipSkillDataManager.get("recovered");
        assertEquals(List.of("root_1", "a_1"), List.copyOf(data.getAllocatedNodeIds()));
        assertEquals(10, data.getLevel());
        assertEquals(9, data.getBankedFreeAllocations());
    }

    @Test
    void withTheTreeSwitchedOffAFleetPassStripsThePhantomsAndTheReserveButKeepsTheNodes() {
        ShipTrees.allocate(ShipSkillDataManager.get("ship"), registerMilitarizedNode(), 1);
        FleetMemberAPI member = mockMember("ship", true);
        ShipVariantAPI variant = member.getVariant();
        when(variant.getHullMods()).thenReturn(List.of(MILITARIZED_SUBSYSTEMS, "exiledSector_opReserve_1", SkillTreeHullMod.ID));
        when(variant.getTags()).thenReturn(List.of("exiledSector_installed_" + MILITARIZED_SUBSYSTEMS));
        when(variant.hasTag("exiledSector_installed_" + MILITARIZED_SUBSYSTEMS)).thenReturn(true);
        when(variant.hasHullMod(MILITARIZED_SUBSYSTEMS)).thenReturn(true);
        when(fleetData.getMembersListCopy()).thenReturn(List.of(member));
        SkillTreeSetting.setEnabledForTests(false);

        assertTrue(ShipTreeSync.fleetChanged(playerFleet()));

        verify(variant).removePermaMod(MILITARIZED_SUBSYSTEMS);
        verify(variant).removeMod("exiledSector_opReserve_1");
        verify(variant, never()).addPermaMod(MILITARIZED_SUBSYSTEMS);
        verify(member).setStatUpdateNeeded(true);
        verify(fleetData).setSyncNeeded();
        assertEquals(List.of("militarized_subsystems_1"), List.copyOf(ShipSkillDataManager.get("ship").getAllocatedNodeIds()));
    }

    private void playerLevel(int level) {
        MutableCharacterStatsAPI playerStats = mock(MutableCharacterStatsAPI.class);
        when(playerStats.getLevel()).thenReturn(level);
        when(game.sector().getPlayerStats()).thenReturn(playerStats);
    }
}
