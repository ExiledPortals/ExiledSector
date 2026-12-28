package exiledsector.skills.npc.level;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.impl.campaign.ids.Factions;
import com.fs.starfarer.api.impl.campaign.intel.PersonBountyIntel;
import exiledsector.charts.ChartIds;
import exiledsector.skills.progression.ShipLevelConfig;
import exiledsector.testkit.TestGame;
import org.json.JSONArray;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class NpcFleetRulesTest {

    private static final String VANILLA_ROWS = "[{\"id\": \"pirate\", \"category\": \"pirate\"},"
            + "{\"id\": \"faction\", \"category\": \"faction\"},"
            + "{\"id\": \"ai\", \"category\": \"ai\"},"
            + "{\"id\": \"remnant\", \"category\": \"ai\"}]";
    private static final int FLAGSHIP_LEVELS = NpcFleetRules.BOUNTY_FLAGSHIP_LEVELS;

    @RegisterExtension
    final TestGame game = new TestGame();

    static Stream<Arguments> fleetCategories() {
        return Stream.of(
                Arguments.of("pirate flag", "modded_raiders", true, false, NpcFleetCategory.PIRATE),
                Arguments.of("AI core commander beats the pirate flag", "modded_raiders", true, true, NpcFleetCategory.AI),
                Arguments.of("AI core commander", "modded_ai", false, true, NpcFleetCategory.AI),
                Arguments.of("AI faction row", "remnant", false, false, NpcFleetCategory.AI),
                Arguments.of("player faction", Factions.PLAYER, false, false, NpcFleetCategory.FACTION),
                Arguments.of("any other faction", "hegemony", false, false, NpcFleetCategory.FACTION));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("fleetCategories")
    void theFactionFlagAndCommanderPickTheCategory(String situation, String factionId, boolean pirateBehavior, boolean aiCommander,
                                                   NpcFleetCategory expected) throws Exception {
        TestFleetRules.load(game.settings(), new JSONArray(VANILLA_ROWS));

        assertEquals(expected, NpcFleetRules.categoryFor(factionId, pirateBehavior, aiCommander));
        assertEquals(expected, NpcFleetRules.categoryOf(fleet(factionId, pirateBehavior, aiCommander)));
    }

    @Test
    void noFactionCountsAsAFaction() {
        assertEquals(NpcFleetCategory.FACTION, NpcFleetRules.categoryFor(null, false, false));
    }

    @Test
    void shipsFollowYourFleetUpToTheMaxLevelElitesGoPastItAndBountyFlagshipsGetThreeMoreLevels() throws Exception {
        TestFleetRules.load(game.settings(), new JSONArray(VANILLA_ROWS));
        int maxLevelCap = Math.min(ShipLevelConfig.maxLevel(), ShipLevelConfig.maxAllocatedNodesBesidesRoot());
        CampaignFleetAPI pirateBounty = fleet("pirates", true, false);
        when(pirateBounty.hasTag(NpcBounties.MAGICLIB_TARGET_TAG)).thenReturn(true);
        int eliteCap = NpcElite.nodeCap(maxLevelCap, 1f);

        assertEquals(NpcLevelLimit.of(maxLevelCap), NpcFleetRules.limitFor(fleet("pirates", true, false)));
        assertEquals(NpcLevelLimit.of(maxLevelCap), NpcFleetRules.limitFor(fleet("remnant", false, false)));
        assertEquals(NpcLevelLimit.of(maxLevelCap), NpcFleetRules.limitFor((CampaignFleetAPI) null));
        assertEquals(new NpcLevelLimit(eliteCap, eliteCap, FLAGSHIP_LEVELS), NpcFleetRules.limitFor(pirateBounty));
        assertTrue(eliteCap > maxLevelCap);
    }

    @Test
    void aFixedFleetLevelHoldsEveryCategoryAtThatLevelUpToTheMaxLevel() throws Exception {
        TestFleetRules.load(game.settings(), new JSONArray(VANILLA_ROWS));
        int maxLevelCap = Math.min(ShipLevelConfig.maxLevel(), ShipLevelConfig.maxAllocatedNodesBesidesRoot());
        CampaignFleetAPI pirates = fleet("pirate", true, false);
        CampaignFleetAPI remnants = fleet("remnant", false, true);
        when(pirates.getMemoryWithoutUpdate().get(NpcFleetRules.FIXED_LEVEL_MEMORY_KEY)).thenReturn(20);
        when(remnants.getMemoryWithoutUpdate().get(NpcFleetRules.FIXED_LEVEL_MEMORY_KEY)).thenReturn(maxLevelCap + 50);

        assertEquals(new NpcLevelLimit(20, 20, 0, 20), NpcFleetRules.limitFor(pirates));
        assertEquals(new NpcLevelLimit(maxLevelCap, maxLevelCap, 0, maxLevelCap), NpcFleetRules.limitFor(remnants));
        NpcFleetRules.fixLevel(pirates, -3);
        verify(pirates.getMemoryWithoutUpdate()).set(NpcFleetRules.FIXED_LEVEL_MEMORY_KEY, 0);
    }

    @Test
    void aFixedLimitRollsEveryLevelFromItsMinimumToItsCap() {
        NpcLevelLimit limit = NpcLevelLimit.of(12).fixedFrom(10);
        Set<Integer> rolled = new TreeSet<>();
        Random random = new Random(1);
        for (int roll = 0; roll < 200; roll++) {
            rolled.add(limit.rollFixed(random));
        }

        assertEquals(Set.of(10, 11, 12), rolled);
        assertEquals(new NpcLevelLimit(12, 12, 0, 0), NpcLevelLimit.of(12).fixedFrom(-3));
    }

    @Test
    void theFlagshipBonusAddsToTheRollAndItsOwnCap() {
        NpcLevelLimit bountyLimit = new NpcLevelLimit(15, 18, 3);

        assertEquals(10, bountyLimit.nodeCount(10, 59, false));
        assertEquals(13, bountyLimit.nodeCount(10, 59, true));
        assertEquals(15, bountyLimit.nodeCount(30, 59, false));
        assertEquals(18, bountyLimit.nodeCount(30, 59, true));
        assertEquals(16, bountyLimit.nodeCount(30, 16, true));
    }

    @Test
    void chartFleetsHaveNoLevelLimit() {
        CampaignFleetAPI chartFleet = fleet("pirates", true, false);
        when(chartFleet.getMemoryWithoutUpdate().get(ChartIds.TIER_MEMORY_KEY)).thenReturn(3);

        assertEquals(NpcLevelLimit.UNCAPPED, NpcFleetRules.limitFor(chartFleet));
    }

    @Test
    void rowsWithAnUnknownCategoryKeepTreeOrEliteOrThatSetNothingAreIgnored() throws Exception {
        TestFleetRules.load(game.settings(), new JSONArray("[{\"id\": \"bad_category\", \"category\": \"robots\"},"
                + "{\"id\": \"bad_keep\", \"category\": \"ai\", \"keep_tree\": \"yes\"},"
                + "{\"id\": \"bad_elite\", \"category\": \"ai\", \"elite\": \"very\"},"
                + "{\"id\": \"empty\", \"category\": \"\"}]"));

        assertEquals(NpcFleetCategory.FACTION, NpcFleetRules.categoryFor("bad_category", false, false));
        assertEquals(NpcFleetCategory.FACTION, NpcFleetRules.categoryFor("bad_keep", false, false));
        assertEquals(NpcFleetCategory.FACTION, NpcFleetRules.categoryFor("bad_elite", false, false));
        assertFalse(NpcFleetRules.isAutomatedFaction("bad_keep"));
    }

    @Test
    void keepTreeComesFromTheFactionOrCategoryRowAndIsCarriedOnTheVariant() throws Exception {
        TestFleetRules.load(game.settings(), new JSONArray("[{\"id\": \"pirate\", \"category\": \"pirate\", \"keep_tree\": \"wipe\"},"
                + "{\"id\": \"salvagers\", \"category\": \"pirate\", \"keep_tree\": \"keep\"}]"));
        List<String> tags = new ArrayList<>();
        ShipVariantAPI variant = taggedVariant(tags);

        assertEquals(Boolean.FALSE, NpcFleetRules.keepTreeSetting(fleet("pirates", true, false)));
        assertEquals(Boolean.TRUE, NpcFleetRules.keepTreeSetting(fleet("salvagers", true, false)));
        assertNull(NpcFleetRules.keepTreeSetting(fleet("hegemony", false, false)));

        assertTrue(NpcFleetRules.keepsTreeOnRecovery(variant));
        NpcFleetRules.tagRecovery(variant, false);
        assertFalse(NpcFleetRules.keepsTreeOnRecovery(variant));
        NpcFleetRules.tagRecovery(variant, true);
        assertEquals(List.of(NpcFleetRules.RECOVERY_TAG_PREFIX + "keep"), tags);
        NpcFleetRules.tagRecovery(variant, null);
        assertEquals(List.of(), tags);
    }

    @Test
    void eliteComesFromTheFactionOrCategoryRowAndABountyCountsByItsDifficulty() throws Exception {
        TestFleetRules.load(game.settings(), new JSONArray("[{\"id\": \"ai\", \"category\": \"ai\", \"elite\": \"40\"},"
                + "{\"id\": \"omega\", \"category\": \"ai\", \"elite\": \"100\"},"
                + "{\"id\": \"zea_dusk\", \"category\": \"\", \"elite\": \"250\"},"
                + "{\"id\": \"bad_elite\", \"category\": \"\", \"elite\": \"very\"}]"));
        CampaignFleetAPI personBounty = fleet("pirates", true, false);
        PersonBountyIntel bountyIntel = mock(PersonBountyIntel.class);
        when(bountyIntel.getLevel()).thenReturn(5);
        when(personBounty.getEventListeners()).thenReturn(List.of(bountyIntel));
        CampaignFleetAPI eliteBounty = fleet("omega", false, false);
        when(eliteBounty.getEventListeners()).thenReturn(List.of(bountyIntel));

        assertEquals(0f, NpcFleetRules.eliteShare(fleet("hegemony", false, false)));
        assertEquals(0.4f, NpcFleetRules.eliteShare(fleet("modded_ai", false, true)), 0.0001f);
        assertEquals(1f, NpcFleetRules.eliteShare(fleet("omega", false, false)));
        assertEquals(1f, NpcFleetRules.eliteShare(fleet("zea_dusk", false, false)));
        assertEquals(0f, NpcFleetRules.eliteShare(fleet("bad_elite", false, false)));
        assertEquals(0.5f, NpcFleetRules.eliteShare(personBounty), 0.0001f);
        assertEquals(1f, NpcFleetRules.eliteShare(eliteBounty));
        assertEquals(0f, NpcFleetRules.eliteShare((CampaignFleetAPI) null));
    }

    @Test
    void regularChartFleetsAreNeverEliteAndChartBossesAlwaysFullyElite() throws Exception {
        TestFleetRules.load(game.settings(), new JSONArray("[{\"id\": \"omega\", \"category\": \"ai\", \"elite\": \"100\"}]"));
        CampaignFleetAPI chartFleet = fleet("omega", false, false);
        when(chartFleet.getMemoryWithoutUpdate().get(ChartIds.TIER_MEMORY_KEY)).thenReturn(3);
        CampaignFleetAPI chartBoss = fleet("hegemony", false, false);
        when(chartBoss.getMemoryWithoutUpdate().get(ChartIds.TIER_MEMORY_KEY)).thenReturn(3);
        when(chartBoss.getMemoryWithoutUpdate().get(ChartIds.BOSS_MEMORY_KEY)).thenReturn(true);

        assertEquals(0f, NpcFleetRules.eliteShare(chartFleet));
        assertEquals(1f, NpcFleetRules.eliteShare(chartBoss));
        assertFalse(NpcFleetRules.isElite(chartFleet));
        assertTrue(NpcFleetRules.isElite(chartBoss));
    }

    @Test
    void theEliteShareIsCarriedOnTheVariantAndRemovedWithTheOtherTags() {
        List<String> tags = new ArrayList<>();
        ShipVariantAPI variant = taggedVariant(tags);

        assertEquals(0f, NpcFleetRules.eliteShareOf(variant));
        NpcFleetRules.tagElite(variant, 0f);
        assertEquals(List.of(), tags);
        NpcFleetRules.tagElite(variant, 0.25f);
        NpcFleetRules.tagElite(variant, 0.75f);
        assertEquals(List.of(NpcFleetRules.ELITE_TAG_PREFIX + "75"), tags);
        assertEquals(0.75f, NpcFleetRules.eliteShareOf(variant), 0.0001f);
        NpcFleetRules.removeTag(variant);
        assertEquals(List.of(), tags);
    }

    @Test
    void aLevelledShipIsTaggedOnceAndAnOldLevelCapTagStillCountsAsTagged() {
        List<String> tags = new ArrayList<>();
        ShipVariantAPI variant = taggedVariant(tags);
        List<String> oldTags = new ArrayList<>(List.of(NpcFleetRules.OLD_LEVEL_CAP_TAG_PREFIX + "25"));
        ShipVariantAPI oldVariant = taggedVariant(oldTags);

        assertFalse(NpcFleetRules.isTagged(variant));
        NpcFleetRules.tag(variant, false, 0.5f);
        assertTrue(NpcFleetRules.isTagged(variant));
        assertEquals(List.of(NpcFleetRules.LEVELLED_TAG, NpcFleetRules.RECOVERY_TAG_PREFIX + "wipe", NpcFleetRules.ELITE_TAG_PREFIX + "50"), tags);
        assertTrue(NpcFleetRules.isTagged(oldVariant));
        NpcFleetRules.removeTag(variant);
        NpcFleetRules.removeTag(oldVariant);
        assertEquals(List.of(), tags);
        assertEquals(List.of(), oldTags);
    }

    @Test
    void everyEliteFleetBuildsUncappedPirateFleetsBuildLowAndOtherFleetsAtTheirFactionQuality() throws Exception {
        TestFleetRules.load(game.settings(), new JSONArray(VANILLA_ROWS.replace("]", ",{\"id\": \"omega\", \"category\": \"ai\", \"elite\": \"100\"}]")));
        CampaignFleetAPI chartFleet = fleet("pirates", true, false);
        when(chartFleet.getMemoryWithoutUpdate().get(ChartIds.TIER_MEMORY_KEY)).thenReturn(3);

        assertEquals(NpcBuildQuality.UNCAPPED, NpcBuildQuality.rolled(personBountyFleet(1)));
        assertEquals(NpcBuildQuality.UNCAPPED, NpcBuildQuality.rolled(personBountyFleet(9)));
        assertEquals(NpcBuildQuality.LOW, NpcBuildQuality.rolled(personBountyFleet(0)));
        assertEquals(NpcBuildQuality.LOW, NpcBuildQuality.rolled(fleet("luddic_path", true, false)));
        assertEquals(NpcBuildQuality.LOW, NpcBuildQuality.rolled(fleet("pirates", true, false)));
        assertEquals(NpcBuildQuality.FACTION, NpcBuildQuality.rolled(fleet("hegemony", false, false)));
        assertEquals(NpcBuildQuality.FACTION, NpcBuildQuality.rolled(fleet("remnant", false, true)));
        assertEquals(NpcBuildQuality.UNCAPPED, NpcBuildQuality.rolled(fleet("omega", false, true)));
        assertEquals(NpcBuildQuality.UNCAPPED, NpcBuildQuality.rolled(chartFleet));
    }

    private static CampaignFleetAPI personBountyFleet(int bountyLevel) {
        CampaignFleetAPI bountyFleet = fleet("independent", false, false);
        PersonBountyIntel personBounty = mock(PersonBountyIntel.class);
        when(personBounty.getLevel()).thenReturn(bountyLevel);
        when(bountyFleet.getEventListeners()).thenReturn(List.of(personBounty));
        return bountyFleet;
    }

    private static ShipVariantAPI taggedVariant(List<String> tags) {
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        when(variant.getTags()).thenAnswer(invocation -> new ArrayList<>(tags));
        when(variant.hasTag(anyString())).thenAnswer(invocation -> tags.contains(invocation.<String>getArgument(0)));
        doAnswer(invocation -> tags.add(invocation.getArgument(0))).when(variant).addTag(anyString());
        doAnswer(invocation -> tags.remove((String) invocation.getArgument(0))).when(variant).removeTag(anyString());
        return variant;
    }

    private static CampaignFleetAPI fleet(String factionId, boolean pirateBehavior, boolean aiCommander) {
        CampaignFleetAPI fleet = mock(CampaignFleetAPI.class);
        FactionAPI faction = mock(FactionAPI.class);
        when(faction.getId()).thenReturn(factionId);
        when(faction.getCustomBoolean(Factions.CUSTOM_PIRATE_BEHAVIOR)).thenReturn(pirateBehavior);
        when(fleet.getFaction()).thenReturn(faction);
        PersonAPI commander = mock(PersonAPI.class);
        when(commander.isAICore()).thenReturn(aiCommander);
        when(fleet.getCommander()).thenReturn(commander);
        when(fleet.getMemoryWithoutUpdate()).thenReturn(mock(MemoryAPI.class));
        return fleet;
    }
}
