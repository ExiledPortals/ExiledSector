package exiledsector.charts.loot;

import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.impl.campaign.procgen.SalvageEntityGenDataSpec.DropData;
import exiledsector.charts.generation.ChartGenContext.AppliedEffect;
import exiledsector.charts.generation.ChartGenContext;
import exiledsector.charts.content.ChartPoi;
import exiledsector.charts.ChartTables;
import exiledsector.charts.generation.ChartTiers;
import exiledsector.charts.effect.ChartModifier;
import exiledsector.loot.DropType;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class ChartLootTest {

    private static final Set<String> KNOWN_GROUPS = Set.of("weapons1", "weapons2", "basic", "goods", "ai_cores3", "rare_tech", "blueprints_low");

    private static JSONObject row(String id, String dropType, String scope, String group, String mode, String amount, String minTier) throws Exception {
        return new JSONObject().put("id", id).put("drop_type", dropType).put("scope", scope).put("group", group).put("mode", mode)
                .put("amount", amount).put("min_tier", minTier);
    }

    private static JSONObject mapping(String dropType, String group) throws Exception {
        return row(group, dropType, "", group, "", "", "");
    }

    private static void registerTable() throws Exception {
        TestChartLoot.use(new JSONArray().put(mapping("weapon", "weapons1")).put(mapping("weapon", "weapons2"))
                .put(mapping("resource", "basic")).put(mapping("resource", "goods")).put(mapping("ai_core", "ai_cores3"))
                .put(row("derelict_weapons1", "weapon", "derelict", "weapons1", "random", "2", "1"))
                .put(row("derelict_basic", "resource", "derelict", "basic", "value", "1500", "6"))
                .put(row("fleet_weapons1", "weapon", "fleet", "weapons1", "random", "1", "1"))
                .put(row("fleet_ai_cores3", "ai_core", "fleet", "ai_cores3", "random", "2", "1")), KNOWN_GROUPS);
    }

    private static ChartGenContext context(ChartModifier effect, float value) {
        return ChartGenContext.of(List.of(new AppliedEffect(effect, value)));
    }

    /*
     * @sps chart-loot-test.random-drops-added
     * @what Inspect random loot registrations separately from value-based drops.
     * @params holder - Mockito entity whose addDropRandom calls are under test.
     * @pre The holder must be a mock or spy.
     * @sideEffects Verifies matching invocations in Mockito and captures their arguments.
     * @returns The random drop arguments in invocation order, including an empty list when there were no calls.
     */
    private static List<DropData> randomDropsAddedTo(SectorEntityToken holder) {
        ArgumentCaptor<DropData> added = ArgumentCaptor.forClass(DropData.class);
        verify(holder, org.mockito.Mockito.atLeast(0)).addDropRandom(added.capture());
        return added.getAllValues();
    }

    private static List<DropData> valueDropsAddedTo(SectorEntityToken holder) {
        ArgumentCaptor<DropData> added = ArgumentCaptor.forClass(DropData.class);
        verify(holder, org.mockito.Mockito.atLeast(0)).addDropValue(added.capture());
        return added.getAllValues();
    }

    @Test
    void theShippedTableParsesAndEveryBaseEntryUsesAGroupOfItsOwnDropType() throws Exception {
        JSONArray rows = ChartTables.csvRows(ChartLoot.PATH);
        TestChartLoot.use(rows);

        Set<DropType> mappedTypes = new HashSet<>();
        for (int i = 0; i < rows.length(); i++) {
            DropType mapped = ChartLoot.typeOfGroup(rows.getJSONObject(i).optString("group", "").trim());
            if (mapped != null) {
                mappedTypes.add(mapped);
            }
        }
        for (DropType type : DropType.values()) {
            if (type.isVanilla()) {
                assertTrue(mappedTypes.contains(type), type.name());
            }
        }
        for (String scope : ChartLoot.scopes()) {
            for (ChartLoot.Entry entry : ChartLoot.entriesFor(scope, ChartTiers.HIGHEST_DROP_TIER)) {
                assertEquals(entry.type(), ChartLoot.typeOfGroup(entry.group()), entry.toString());
            }
        }
        assertNull(ChartLoot.typeOfGroup("rare_tech"), "colony item groups are never mapped, so no bonus scales them");
    }

    @Test
    void baseEntriesGoOnlyToTheirCategoryFromTheirMinTierScaledByTheBonus() throws Exception {
        registerTable();
        SectorEntityToken lowTierWreck = mock(SectorEntityToken.class);
        SectorEntityToken highTierWreck = mock(SectorEntityToken.class);
        SectorEntityToken cache = mock(SectorEntityToken.class);
        ChartGenContext moreWeapons = context(ChartModifier.CHART_WEAPON_PERCENT, 50f);

        ChartVanillaLoot.addToSite(lowTierWreck, ChartPoi.Kind.DERELICT, ChartVanillaLoot.SiteDrops.NONE, moreWeapons, 3, new Random(1L));
        ChartVanillaLoot.addToSite(highTierWreck, ChartPoi.Kind.DERELICT, ChartVanillaLoot.SiteDrops.NONE, moreWeapons, 6, new Random(1L));
        ChartVanillaLoot.addToSite(cache, ChartPoi.Kind.CACHE, ChartVanillaLoot.SiteDrops.NONE, moreWeapons, 6, new Random(1L));

        List<DropData> lowRandom = randomDropsAddedTo(lowTierWreck);
        assertEquals(1, lowRandom.size());
        assertEquals("weapons1", lowRandom.get(0).group);
        assertEquals(3, lowRandom.get(0).chances);
        assertEquals(1f, lowRandom.get(0).valueMult, 1e-5f);
        assertEquals(List.of(), valueDropsAddedTo(lowTierWreck));
        List<DropData> highValue = valueDropsAddedTo(highTierWreck);
        assertEquals(1, highValue.size());
        assertEquals(1500, highValue.get(0).value);
        assertEquals(1f, highValue.get(0).valueMult, 1e-5f);
        verify(cache, never()).addDropRandom(any(DropData.class));
    }
}
