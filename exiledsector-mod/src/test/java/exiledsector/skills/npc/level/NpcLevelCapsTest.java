package exiledsector.skills.npc.level;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.ids.Factions;
import com.fs.starfarer.api.impl.campaign.intel.PersonBountyIntel;
import exiledsector.charts.ChartIds;
import exiledsector.skills.progression.ShipLevelConfig;
import exiledsector.testkit.TestGame;
import org.json.JSONArray;
import org.junit.jupiter.api.BeforeEach;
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
import java.util.function.Supplier;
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

class NpcLevelCapsTest {

    private static final String VANILLA_ROWS = "[{\"id\": \"pirate\", \"category\": \"pirate\", \"cap\": \"\"},"
            + "{\"id\": \"faction\", \"category\": \"faction\", \"cap\": \"\"},"
            + "{\"id\": \"ai\", \"category\": \"ai\", \"cap\": \"\"},"
            + "{\"id\": \"remnant\", \"category\": \"ai\", \"cap\": \"\"}]";

    private static final int PIRATE_CAP = NpcLevelCategory.PIRATE.defaultCap();
    private static final int FACTION_CAP = NpcLevelCategory.FACTION.defaultCap();
    private static final int AI_CAP = NpcLevelCategory.AI.defaultCap();
    private static final int BOUNTY_TOP_CAP = NpcLevelCaps.BOUNTY_TOP_CAP;
    private static final int FLAGSHIP_LEVELS = NpcLevelCaps.BOUNTY_FLAGSHIP_LEVELS;
    private static final Supplier<Random> NEVER_ROLLED = () -> {
        throw new AssertionError("a fleet with an elite chance of 0 or 1 rolled for it");
    };

    @RegisterExtension
    final TestGame game = new TestGame();

    @BeforeEach
    void setUp() {
        capsSwitchedOn(true);
    }

    private void capsSwitchedOn(boolean on) {
        game.luna().set(NpcTreeConfig.LEVEL_CAPS_FIELD_ID, on);
    }

    private static NpcLevelLimit bountyLimitWithTopCap(int bountyCap) {
        return new NpcLevelLimit(bountyCap, bountyCap + FLAGSHIP_LEVELS, FLAGSHIP_LEVELS);
    }

    static Stream<Arguments> fleetCategories() {
        return Stream.of(
                Arguments.of("pirate flag", "modded_raiders", true, false, NpcLevelCategory.PIRATE),
                Arguments.of("AI core commander beats the pirate flag", "modded_raiders", true, true, NpcLevelCategory.AI),
                Arguments.of("AI core commander", "modded_ai", false, true, NpcLevelCategory.AI),
                Arguments.of("AI faction row", "remnant", false, false, NpcLevelCategory.AI),
                Arguments.of("player faction", Factions.PLAYER, false, false, NpcLevelCategory.FACTION),
                Arguments.of("any other faction", "hegemony", false, false, NpcLevelCategory.FACTION));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("fleetCategories")
    void theFactionFlagAndCommanderPickTheCategoryAndItsCap(String situation, String factionId, boolean pirateBehavior, boolean aiCommander,
                                                           NpcLevelCategory expected) throws Exception {
        TestLevelCaps.load(game.settings(), new JSONArray(VANILLA_ROWS));

        assertEquals(expected, NpcLevelCaps.categoryFor(factionId, pirateBehavior, aiCommander));
        assertEquals(expected.defaultCap(), NpcLevelCaps.capFor(factionId, pirateBehavior, aiCommander));
        assertEquals(expected.defaultCap(), NpcLevelCaps.limitFor(fleet(factionId, pirateBehavior, aiCommander)).cap());
    }

    @Test
    void aFixedFleetLevelOverridesEveryCategoryUpToTheMaxLevel() throws Exception {
        TestLevelCaps.load(game.settings(), new JSONArray(VANILLA_ROWS));
        int maxLevelCap = Math.min(ShipLevelConfig.maxLevel(), ShipLevelConfig.maxAllocatedNodesBesidesRoot());
        CampaignFleetAPI pirates = fleet("pirate", true, false);
        CampaignFleetAPI remnants = fleet("remnant", false, true);
        when(pirates.getMemoryWithoutUpdate().get(NpcLevelCaps.FIXED_LEVEL_MEMORY_KEY)).thenReturn(20);
        when(remnants.getMemoryWithoutUpdate().get(NpcLevelCaps.FIXED_LEVEL_MEMORY_KEY)).thenReturn(maxLevelCap + 50);

        assertEquals(new NpcLevelLimit(20, 20, 0, 20), NpcLevelCaps.limitFor(pirates));
        assertEquals(new NpcLevelLimit(maxLevelCap, maxLevelCap, 0, maxLevelCap), NpcLevelCaps.limitFor(remnants));
        NpcLevelCaps.fixLevel(pirates, -3);
        verify(pirates.getMemoryWithoutUpdate()).set(NpcLevelCaps.FIXED_LEVEL_MEMORY_KEY, 0);
    }

    @Test
    void noFactionOrNoFleetCountsAsAFaction() {
        assertEquals(NpcLevelCategory.FACTION, NpcLevelCaps.categoryFor(null, false, false));
        assertEquals(FACTION_CAP, NpcLevelCaps.limitFor(null).cap());
    }

    @Test
    void categoryCapsComeFromLunaLibUnlessACsvRowSetsOne() throws Exception {
        TestLevelCaps.load(game.settings(), new JSONArray("[{\"id\": \"ai\", \"category\": \"ai\", \"cap\": \"40\"}]"));
        game.luna().set(NpcLevelCategory.PIRATE.capFieldId(), 10);
        game.luna().set(NpcLevelCategory.AI.capFieldId(), 20);

        assertEquals(10, NpcLevelCaps.capOf(NpcLevelCategory.PIRATE));
        assertEquals(FACTION_CAP, NpcLevelCaps.capOf(NpcLevelCategory.FACTION));
        assertEquals(40, NpcLevelCaps.capOf(NpcLevelCategory.AI));
    }

    @Test
    void withCapsSwitchedOffShipsFollowYourFleetUpToTheMaxLevelElitesGoPastItAndFixedRangesKeepTheirCaps() throws Exception {
        TestLevelCaps.load(game.settings(), new JSONArray(VANILLA_ROWS
                .replace("]", ",{\"id\": \"elite_guard\", \"category\": \"\", \"cap\": \"30\", \"min\": \"20\", \"mode\": \"fixed\"}]")));
        capsSwitchedOn(false);
        int maxLevelCap = Math.min(ShipLevelConfig.maxLevel(), ShipLevelConfig.maxAllocatedNodesBesidesRoot());
        CampaignFleetAPI pirateBounty = fleet("pirates", true, false);
        when(pirateBounty.hasTag(NpcBounties.MAGICLIB_TARGET_TAG)).thenReturn(true);

        assertEquals(NpcLevelLimit.of(maxLevelCap), NpcLevelCaps.limitFor(fleet("pirates", true, false)));
        assertEquals(NpcLevelLimit.of(maxLevelCap), NpcLevelCaps.limitFor(fleet("remnant", false, false)));
        assertEquals(NpcLevelLimit.of(maxLevelCap), NpcLevelCaps.limitFor((CampaignFleetAPI) null));
        int eliteCap = NpcElite.nodeCap(maxLevelCap, 1f);
        assertEquals(new NpcLevelLimit(eliteCap, eliteCap, FLAGSHIP_LEVELS), NpcLevelCaps.limitFor(pirateBounty));
        assertEquals(new NpcLevelLimit(30, 30, 0, 20), NpcLevelCaps.limitFor(fleet("elite_guard", false, false)));
    }

    @Test
    void csvRowsOverrideCategoryCapsAndSingleFactions() throws Exception {
        TestLevelCaps.load(game.settings(), new JSONArray("[{\"id\": \"pirate\", \"category\": \"pirate\", \"cap\": \"12\"},"
                + "{\"id\": \"wrongly_flagged\", \"category\": \"faction\", \"cap\": \"\"},"
                + "{\"id\": \"elite_guard\", \"category\": \"\", \"cap\": \"30\"},"
                + "{\"id\": \"elite_raiders\", \"category\": \"pirate\", \"cap\": \"20\"},"
                + "{\"id\": \"typo\", \"category\": \"pirat\", \"cap\": \"5\"},"
                + "{\"id\": \"bad_cap\", \"category\": \"\", \"cap\": \"lots\"},"
                + "{\"id\": \"empty\", \"category\": \"\", \"cap\": \"\"}]"));

        assertEquals(12, NpcLevelCaps.capOf(NpcLevelCategory.PIRATE));
        assertEquals(12, NpcLevelCaps.capFor("raiders", true, false));
        assertEquals(NpcLevelCategory.FACTION, NpcLevelCaps.categoryFor("wrongly_flagged", true, true));
        assertEquals(FACTION_CAP, NpcLevelCaps.capFor("wrongly_flagged", true, true));
        assertEquals(30, NpcLevelCaps.capFor("elite_guard", false, false));
        assertEquals(NpcLevelCategory.PIRATE, NpcLevelCaps.categoryFor("elite_raiders", false, false));
        assertEquals(20, NpcLevelCaps.capFor("elite_raiders", false, false));
        assertEquals(12, NpcLevelCaps.capFor("typo", true, false));
        assertEquals(FACTION_CAP, NpcLevelCaps.capFor("bad_cap", false, false));
        assertEquals(FACTION_CAP, NpcLevelCaps.capFor("empty", false, false));
    }

    @Test
    void fixedRangesComeFromTheFactionRowThenTheCategoryRowThenLunaLib() throws Exception {
        TestLevelCaps.load(game.settings(), new JSONArray("[{\"id\": \"pirate\", \"category\": \"pirate\", \"cap\": \"15\", \"min\": \"5\", \"mode\": \"fixed\"},"
                + "{\"id\": \"elite_guard\", \"category\": \"\", \"cap\": \"30\", \"min\": \"20\", \"mode\": \"Fixed\"},"
                + "{\"id\": \"scaled_raiders\", \"category\": \"pirate\", \"mode\": \"player\"}]"));

        assertEquals(new NpcLevelLimit(15, 15, 0, 5), NpcLevelCaps.limitFor(fleet("pirates", true, false)));
        assertEquals(new NpcLevelLimit(30, 30, 0, 20), NpcLevelCaps.limitFor(fleet("elite_guard", false, false)));
        assertEquals(NpcLevelLimit.of(PIRATE_CAP), NpcLevelCaps.limitFor(fleet("scaled_raiders", false, false)));
        assertEquals(NpcLevelLimit.of(FACTION_CAP), NpcLevelCaps.limitFor(fleet("hegemony", false, false)));

        game.luna().set(NpcTreeConfig.LEVEL_MODE_FIELD_ID, NpcTreeConfig.FIXED_RANGE);
        int defaultMinimum = Math.round(FACTION_CAP * NpcTreeConfig.DEFAULT_FIXED_MIN_PERCENT / 100f);
        assertEquals(new NpcLevelLimit(FACTION_CAP, FACTION_CAP, 0, defaultMinimum), NpcLevelCaps.limitFor(fleet("hegemony", false, false)));
        assertEquals(NpcLevelLimit.of(PIRATE_CAP), NpcLevelCaps.limitFor(fleet("scaled_raiders", false, false)));
        game.luna().set(NpcTreeConfig.FIXED_MIN_PERCENT_FIELD_ID, 100);
        assertEquals(new NpcLevelLimit(FACTION_CAP, FACTION_CAP, 0, FACTION_CAP), NpcLevelCaps.limitFor(fleet("hegemony", false, false)));
    }

    @Test
    void aMinimumAboveTheCapIsClampedAndABountyRaisesOnlyTheTopOfTheRange() throws Exception {
        TestLevelCaps.load(game.settings(), new JSONArray("[{\"id\": \"pirate\", \"category\": \"pirate\", \"min\": \"5\", \"mode\": \"fixed\"},"
                + "{\"id\": \"backwards\", \"category\": \"\", \"cap\": \"10\", \"min\": \"40\", \"mode\": \"fixed\"}]"));
        CampaignFleetAPI pirateBounty = fleet("pirates", true, false);
        when(pirateBounty.hasTag(NpcBounties.MAGICLIB_TARGET_TAG)).thenReturn(true);

        assertEquals(new NpcLevelLimit(10, 10, 0, 10), NpcLevelCaps.limitFor(fleet("backwards", false, false)));
        assertEquals(new NpcLevelLimit(BOUNTY_TOP_CAP, BOUNTY_TOP_CAP + FLAGSHIP_LEVELS, FLAGSHIP_LEVELS, 5), NpcLevelCaps.limitFor(pirateBounty));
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
    void rowsWithAnUnknownModeKeepTreeOrMinAreIgnored() throws Exception {
        TestLevelCaps.load(game.settings(), new JSONArray("[{\"id\": \"bad_mode\", \"category\": \"\", \"cap\": \"5\", \"mode\": \"static\"},"
                + "{\"id\": \"bad_keep\", \"category\": \"\", \"cap\": \"5\", \"keep_tree\": \"yes\"},"
                + "{\"id\": \"bad_min\", \"category\": \"\", \"cap\": \"5\", \"min\": \"some\"}]"));

        assertEquals(FACTION_CAP, NpcLevelCaps.capFor("bad_mode", false, false));
        assertEquals(FACTION_CAP, NpcLevelCaps.capFor("bad_keep", false, false));
        assertEquals(FACTION_CAP, NpcLevelCaps.capFor("bad_min", false, false));
    }

    @Test
    void keepTreeComesFromTheFactionOrCategoryRowAndIsCarriedOnTheVariant() throws Exception {
        TestLevelCaps.load(game.settings(), new JSONArray("[{\"id\": \"pirate\", \"category\": \"pirate\", \"keep_tree\": \"wipe\"},"
                + "{\"id\": \"salvagers\", \"category\": \"pirate\", \"keep_tree\": \"keep\"}]"));
        List<String> tags = new ArrayList<>();
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        when(variant.getTags()).thenAnswer(invocation -> new ArrayList<>(tags));
        doAnswer(invocation -> tags.add(invocation.getArgument(0))).when(variant).addTag(anyString());
        doAnswer(invocation -> tags.remove((String) invocation.getArgument(0))).when(variant).removeTag(anyString());

        assertEquals(Boolean.FALSE, NpcLevelCaps.keepTreeSetting(fleet("pirates", true, false)));
        assertEquals(Boolean.TRUE, NpcLevelCaps.keepTreeSetting(fleet("salvagers", true, false)));
        assertNull(NpcLevelCaps.keepTreeSetting(fleet("hegemony", false, false)));

        assertTrue(NpcLevelCaps.keepsTreeOnRecovery(variant));
        NpcLevelCaps.tagRecovery(variant, false);
        assertFalse(NpcLevelCaps.keepsTreeOnRecovery(variant));
        NpcLevelCaps.tagRecovery(variant, true);
        assertEquals(List.of(NpcLevelCaps.RECOVERY_TAG_PREFIX + "keep"), tags);
        NpcLevelCaps.tagRecovery(variant, null);
        assertEquals(List.of(), tags);
    }

    @Test
    void capsNeverExceedTheMaxLevelSetting() throws Exception {
        TestLevelCaps.load(game.settings(), new JSONArray(VANILLA_ROWS));
        int maxLevel = (PIRATE_CAP + FACTION_CAP) / 2;
        game.luna().set(ShipLevelConfig.MAX_LEVEL_FIELD_ID, maxLevel);

        assertEquals(PIRATE_CAP, NpcLevelCaps.capOf(NpcLevelCategory.PIRATE));
        assertEquals(maxLevel, NpcLevelCaps.capOf(NpcLevelCategory.FACTION));
        assertEquals(maxLevel, NpcLevelCaps.capFor("remnant", false, false));
    }

    @Test
    void capsNeverExceedTheMaxAllocatedNodes() throws Exception {
        TestLevelCaps.load(game.settings(), new JSONArray(VANILLA_ROWS));
        game.luna().set(ShipLevelConfig.MAX_ALLOCATED_NODES_FIELD_ID, 31);

        assertEquals(30, NpcLevelCaps.capOf(NpcLevelCategory.AI));
    }

    @Test
    void membersUseTheirFleetsCapAndFallBackToTheFactionCap() {
        CampaignFleetAPI pirateFleet = fleet("pirates", true, false);
        FleetMemberAPI member = mock(FleetMemberAPI.class);
        FleetDataAPI fleetData = mock(FleetDataAPI.class);
        when(fleetData.getFleet()).thenReturn(pirateFleet);
        when(member.getFleetData()).thenReturn(fleetData);

        assertEquals(PIRATE_CAP, NpcLevelCaps.capFor(member));
        assertEquals(FACTION_CAP, NpcLevelCaps.capFor(mock(FleetMemberAPI.class)));
        assertEquals(FACTION_CAP, NpcLevelCaps.capFor(null));
    }

    @Test
    void aCapTagOnTheVariantWinsOverTheLiveFleetAndCanBeReplacedOrRemoved() {
        List<String> tags = new ArrayList<>();
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        when(variant.getTags()).thenAnswer(invocation -> new ArrayList<>(tags));
        doAnswer(invocation -> tags.add(invocation.getArgument(0))).when(variant).addTag(anyString());
        doAnswer(invocation -> tags.remove((String) invocation.getArgument(0))).when(variant).removeTag(anyString());

        assertEquals(FACTION_CAP, NpcLevelCaps.capFor(null, variant));
        NpcLevelCaps.tag(variant, 35);
        NpcLevelCaps.tag(variant, 15);
        NpcLevelCaps.tag(variant, 15);

        assertEquals(List.of(NpcLevelCaps.TAG_PREFIX + "15"), tags);
        assertEquals(15, NpcLevelCaps.capFor(null, variant));
        NpcLevelCaps.tag(variant, NpcLevelCaps.UNCAPPED);
        assertEquals(NpcLevelCaps.UNCAPPED, NpcLevelCaps.capFor(null, variant));
        NpcLevelCaps.removeTag(variant);
        assertEquals(List.of(), tags);
    }

    @Test
    void bountyCapsRiseFromTheCategoryCapToTwentyFiveWithDifficultyAndTheFlagshipGetsThreeMore() {
        assertEquals(bountyLimitWithTopCap(PIRATE_CAP), NpcLevelCaps.bountyLimit(PIRATE_CAP, 0f));
        assertEquals(bountyLimitWithTopCap(Math.round((PIRATE_CAP + BOUNTY_TOP_CAP) / 2f)), NpcLevelCaps.bountyLimit(PIRATE_CAP, 0.5f));
        assertEquals(bountyLimitWithTopCap(BOUNTY_TOP_CAP), NpcLevelCaps.bountyLimit(PIRATE_CAP, 1f));
        assertEquals(bountyLimitWithTopCap(BOUNTY_TOP_CAP), NpcLevelCaps.bountyLimit(BOUNTY_TOP_CAP, 0f));
        assertEquals(bountyLimitWithTopCap(AI_CAP), NpcLevelCaps.bountyLimit(AI_CAP, 1f));
    }

    @Test
    void bountyCapsStayWithinTheMaxLevel() {
        game.luna().set(ShipLevelConfig.MAX_LEVEL_FIELD_ID, 20);

        assertEquals(new NpcLevelLimit(20, 20, FLAGSHIP_LEVELS), NpcLevelCaps.bountyLimit(PIRATE_CAP, 1f));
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
    void aBountyFleetIsCappedByItsDifficulty() {
        CampaignFleetAPI pirateBounty = fleet("pirates", true, false);
        when(pirateBounty.hasTag(NpcBounties.MAGICLIB_TARGET_TAG)).thenReturn(true);

        assertEquals(bountyLimitWithTopCap(BOUNTY_TOP_CAP), NpcLevelCaps.limitFor(pirateBounty));
        assertEquals(NpcLevelLimit.of(PIRATE_CAP), NpcLevelCaps.limitFor(fleet("pirates", true, false)));
    }

    @Test
    void aPersonBountyCountsAsPiratesEvenWhileItsFleetIsStillNeutralAndItsFlagshipFallsBackToTheFlagshipCap() {
        CampaignFleetAPI neutralBounty = fleet("neutral", false, false);
        PersonBountyIntel personBounty = mock(PersonBountyIntel.class);
        when(personBounty.getLevel()).thenReturn(0);
        when(neutralBounty.getEventListeners()).thenReturn(List.of(personBounty));
        FleetMemberAPI flagship = mock(FleetMemberAPI.class);
        when(flagship.isFlagship()).thenReturn(true);
        FleetDataAPI fleetData = mock(FleetDataAPI.class);
        when(fleetData.getFleet()).thenReturn(neutralBounty);
        when(flagship.getFleetData()).thenReturn(fleetData);

        assertEquals(bountyLimitWithTopCap(PIRATE_CAP), NpcLevelCaps.limitFor(neutralBounty));
        assertEquals(PIRATE_CAP + FLAGSHIP_LEVELS, NpcLevelCaps.capFor(flagship));
    }

    @Test
    void withCapsSwitchedOffAnEliteFleetGoesPastYourNodeCapButCapsStillHoldIt() throws Exception {
        TestLevelCaps.load(game.settings(), new JSONArray("[{\"id\": \"omega\", \"category\": \"ai\", \"elite\": \"100\"}]"));
        int playerNodeCap = ShipLevelConfig.maxAllocatedNodesBesidesRoot();
        int eliteCap = Math.round(playerNodeCap * (1f + NpcElite.DEFAULT_NODE_CAP_BONUS_PERCENT / 100f));

        assertEquals(NpcLevelLimit.of(AI_CAP), NpcLevelCaps.limitFor(fleet("omega", false, false)));
        capsSwitchedOn(false);
        assertEquals(NpcLevelLimit.of(eliteCap), NpcLevelCaps.limitFor(fleet("omega", false, false)));
        assertTrue(eliteCap > playerNodeCap);
    }

    @Test
    void eliteComesFromTheFactionOrCategoryRowAndABountyCountsByItsDifficulty() throws Exception {
        TestLevelCaps.load(game.settings(), new JSONArray("[{\"id\": \"ai\", \"category\": \"ai\", \"elite\": \"40\"},"
                + "{\"id\": \"omega\", \"category\": \"ai\", \"elite\": \"100\"},"
                + "{\"id\": \"zea_dusk\", \"category\": \"\", \"elite\": \"250\"},"
                + "{\"id\": \"bad_elite\", \"category\": \"\", \"elite\": \"very\"}]"));
        CampaignFleetAPI personBounty = fleet("pirates", true, false);
        PersonBountyIntel bountyIntel = mock(PersonBountyIntel.class);
        when(bountyIntel.getLevel()).thenReturn(5);
        when(personBounty.getEventListeners()).thenReturn(List.of(bountyIntel));
        CampaignFleetAPI eliteBounty = fleet("omega", false, false);
        when(eliteBounty.getEventListeners()).thenReturn(List.of(bountyIntel));

        assertEquals(0f, NpcLevelCaps.eliteShare(fleet("hegemony", false, false)));
        assertEquals(0.4f, NpcLevelCaps.eliteShare(fleet("modded_ai", false, true)), 0.0001f);
        assertEquals(1f, NpcLevelCaps.eliteShare(fleet("omega", false, false)));
        assertEquals(1f, NpcLevelCaps.eliteShare(fleet("zea_dusk", false, false)));
        assertEquals(0f, NpcLevelCaps.eliteShare(fleet("bad_elite", false, false)));
        assertEquals(0.5f, NpcLevelCaps.eliteShare(personBounty), 0.0001f);
        assertEquals(1f, NpcLevelCaps.eliteShare(eliteBounty));
        assertEquals(0f, NpcLevelCaps.eliteShare((CampaignFleetAPI) null));
    }

    @Test
    void chartFleetsAreNeverElite() throws Exception {
        TestLevelCaps.load(game.settings(), new JSONArray("[{\"id\": \"omega\", \"category\": \"ai\", \"elite\": \"100\"}]"));
        CampaignFleetAPI chartFleet = fleet("omega", false, false);
        when(chartFleet.getMemoryWithoutUpdate().get(ChartIds.TIER_MEMORY_KEY)).thenReturn(3);

        assertEquals(0f, NpcLevelCaps.eliteShare(chartFleet));
    }

    @Test
    void theEliteShareIsCarriedOnTheVariantAndRemovedWithTheOtherTags() {
        List<String> tags = new ArrayList<>();
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        when(variant.getTags()).thenAnswer(invocation -> new ArrayList<>(tags));
        doAnswer(invocation -> tags.add(invocation.getArgument(0))).when(variant).addTag(anyString());
        doAnswer(invocation -> tags.remove((String) invocation.getArgument(0))).when(variant).removeTag(anyString());

        assertEquals(0f, NpcLevelCaps.eliteShareOf(variant));
        NpcLevelCaps.tagElite(variant, 0f);
        assertEquals(List.of(), tags);
        NpcLevelCaps.tagElite(variant, 0.25f);
        NpcLevelCaps.tagElite(variant, 0.75f);
        assertEquals(List.of(NpcLevelCaps.ELITE_TAG_PREFIX + "75"), tags);
        assertEquals(0.75f, NpcLevelCaps.eliteShareOf(variant), 0.0001f);
        NpcLevelCaps.removeTag(variant);
        assertEquals(List.of(), tags);
    }

    @Test
    void buildQualityFollowsTheLevelCapAndTheEliteShareNotThePirateCategoryABountyForces() throws Exception {
        TestLevelCaps.load(game.settings(), new JSONArray(VANILLA_ROWS.replace("]", ",{\"id\": \"omega\", \"category\": \"ai\", \"elite\": \"100\"}]")));
        CampaignFleetAPI chartFleet = fleet("pirates", true, false);
        when(chartFleet.getMemoryWithoutUpdate().get(ChartIds.TIER_MEMORY_KEY)).thenReturn(3);

        assertEquals(NpcBuildQuality.UNCAPPED, NpcBuildQuality.rolled(personBountyFleet(9), rollOf(0.8f)));
        assertEquals(NpcBuildQuality.FACTION, NpcBuildQuality.rolled(personBountyFleet(9), rollOf(0.82f)));
        assertEquals(NpcBuildQuality.LOW, NpcBuildQuality.rolled(personBountyFleet(0), NEVER_ROLLED));
        assertEquals(NpcBuildQuality.UNCAPPED, NpcBuildQuality.rolled(personBountyFleet(10), NEVER_ROLLED));
        assertEquals(NpcBuildQuality.LOW, NpcBuildQuality.rolled(fleet("luddic_path", true, false), NEVER_ROLLED));
        assertEquals(NpcBuildQuality.LOW, NpcBuildQuality.rolled(fleet("pirates", true, false), NEVER_ROLLED));
        assertEquals(NpcBuildQuality.FACTION, NpcBuildQuality.rolled(fleet("hegemony", false, false), NEVER_ROLLED));
        assertEquals(NpcBuildQuality.FACTION, NpcBuildQuality.rolled(fleet("remnant", false, true), NEVER_ROLLED));
        assertEquals(NpcBuildQuality.UNCAPPED, NpcBuildQuality.rolled(fleet("omega", false, true), NEVER_ROLLED));
        assertEquals(NpcBuildQuality.UNCAPPED, NpcBuildQuality.rolled(chartFleet, NEVER_ROLLED));
    }

    private static Supplier<Random> rollOf(float rolledValue) {
        return () -> new Random() {
            @Override
            public float nextFloat() {
                return rolledValue;
            }
        };
    }

    private static CampaignFleetAPI personBountyFleet(int bountyLevel) {
        CampaignFleetAPI bountyFleet = fleet("independent", false, false);
        PersonBountyIntel personBounty = mock(PersonBountyIntel.class);
        when(personBounty.getLevel()).thenReturn(bountyLevel);
        when(bountyFleet.getEventListeners()).thenReturn(List.of(personBounty));
        return bountyFleet;
    }

    @Test
    void chartFleetsAreNotCapped() {
        CampaignFleetAPI chartFleet = fleet("pirates", true, false);
        when(chartFleet.getMemoryWithoutUpdate().get(ChartIds.TIER_MEMORY_KEY)).thenReturn(3);

        assertEquals(NpcLevelCaps.UNCAPPED, NpcLevelCaps.limitFor(chartFleet).cap());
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
