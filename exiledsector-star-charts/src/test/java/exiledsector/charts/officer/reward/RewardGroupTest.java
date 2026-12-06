package exiledsector.charts.officer.reward;

import exiledsector.TestCsv;
import exiledsector.charts.ChartTables;
import exiledsector.charts.atlas.AtlasLine;
import exiledsector.i18n.Translation;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RewardGroupTest {

    @Test
    void everyKindHasAGroup() {
        for (RewardKind kind : RewardKind.values()) {
            RewardGroup group = RewardGroup.of(CarriedItem.of(kind, "not_in_the_table"));

            assertNotNull(group, kind.name());
            assertEquals(kind, group.kind());
        }
        assertEquals(RewardGroup.FEEDSTOCK, RewardGroup.of(CarriedItem.of(RewardKind.FEEDSTOCK, "feedstock")));
        assertEquals(RewardGroup.STAR_CHART, RewardGroup.of(CarriedItem.of(RewardKind.STAR_CHART, "chart")));
    }

    @Test
    void everyShippedRewardRowFallsIntoTheGroupOfItsCategoryAndTier() throws Exception {
        TestCsv.load(OfficerRewardTable.ID_COLUMN, OfficerRewardTable.PATH, ChartTables.csvRows(OfficerRewardTable.PATH), OfficerRewardTable::load);
        for (RewardKind kind : List.of(RewardKind.CRAFTING_ITEM, RewardKind.INHIBITOR, RewardKind.FEEDSTOCK)) {
            for (String itemId : OfficerRewardTable.itemsIn(kind)) {
                RewardGroup group = RewardGroup.of(CarriedItem.of(kind, itemId));
                assertTrue(group.holds(kind, OfficerRewardTable.tierOf(itemId)), itemId + " in " + group);
            }
        }
    }

    @Test
    void entriesCountRewardsPickedUpSeparatelyNotTheHiddenCountsInside() throws Exception {
        TestCsv.load(OfficerRewardTable.ID_COLUMN, OfficerRewardTable.PATH, ChartTables.csvRows(OfficerRewardTable.PATH), OfficerRewardTable::load);
        CarriedItem seed = CarriedItem.of(RewardKind.CRAFTING_ITEM, "exiledSector_replicator_nanoseed");
        CarriedItem swarm = new CarriedItem(RewardKind.CRAFTING_ITEM, "exiledSector_augmentation_nanoswarm", null, 5);
        CarriedItem feedstock = new CarriedItem(RewardKind.FEEDSTOCK, "exiledSector_nanite_feedstock", null, 60);
        CarriedItem bridge = CarriedItem.of(RewardKind.HULL_ITEM, "bridge");

        Map<RewardGroup, Integer> counts = RewardGroup.entryCounts(List.of(bridge, seed, swarm, feedstock, seed, bridge.withCount(2)));

        assertEquals(List.of(RewardGroup.LOW_CRAFTING, RewardGroup.HIGH_CRAFTING, RewardGroup.FEEDSTOCK, RewardGroup.HULL_ITEM),
                List.copyOf(counts.keySet()));
        assertEquals(1, counts.get(RewardGroup.LOW_CRAFTING));
        assertEquals(2, counts.get(RewardGroup.HIGH_CRAFTING));
        assertEquals(1, counts.get(RewardGroup.FEEDSTOCK));
        assertEquals(3, counts.get(RewardGroup.HULL_ITEM));
        assertTrue(RewardGroup.entryCounts(List.of()).isEmpty());
    }

    @Test
    void countsAboveOneUseThePluralLabel() {
        String single = Translation.text(RewardGroup.FEEDSTOCK.labelKey());
        String plural = Translation.text(RewardGroup.FEEDSTOCK.pluralLabelKey());

        assertTrue(OfficerRewardText.groupCount(RewardGroup.FEEDSTOCK, 1).endsWith(single));
        assertFalse(OfficerRewardText.groupCount(RewardGroup.FEEDSTOCK, 1).endsWith(plural));
        assertTrue(OfficerRewardText.groupCount(RewardGroup.FEEDSTOCK, 2).endsWith(plural));
    }

    @Test
    void theCarriedLineUsesTheInTextNames() {
        AtlasLine line = OfficerRewardText.carriedLine(List.of(CarriedItem.of(RewardKind.HULL_ITEM, "bridge").withCount(2),
                CarriedItem.of(RewardKind.STAR_CHART, "chart")));

        assertTrue(line.plain().contains(Translation.text(RewardGroup.STAR_CHART.inTextKey())), line.plain());
        assertTrue(line.plain().contains(Translation.text(RewardGroup.HULL_ITEM.pluralInTextKey())), line.plain());
        assertEquals(Translation.text(RewardGroup.HULL_ITEM.labelKey()), OfficerRewardText.groupName(RewardGroup.HULL_ITEM));
    }
}
