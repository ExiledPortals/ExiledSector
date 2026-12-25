package exiledsector.ui.atlas;

import exiledsector.charts.atlas.TestAtlasRules;
import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import exiledsector.charts.anomaly.ChartAnomalies;
import exiledsector.charts.anomaly.stellarflares.StellarFlares;
import exiledsector.charts.anomaly.relay.RelayStages;
import exiledsector.charts.anomaly.relay.RelayNetwork;
import exiledsector.charts.ChartTables;
import exiledsector.charts.anomaly.skirmish.FactionSkirmish;
import exiledsector.charts.atlas.AtlasAnomalies;
import exiledsector.charts.atlas.AtlasAnomalyRecord;
import exiledsector.charts.atlas.AtlasCell;
import exiledsector.charts.atlas.AtlasLine;
import exiledsector.charts.content.ChartFactions;
import exiledsector.charts.atlas.TestAtlasData;
import exiledsector.charts.atlas.AtlasDevTools;
import exiledsector.charts.atlas.AtlasGenerator;
import exiledsector.charts.atlas.AtlasRegion;
import exiledsector.charts.atlas.AtlasRules;
import exiledsector.charts.atlas.AtlasSpecial;
import exiledsector.charts.atlas.AtlasState;
import exiledsector.charts.atlas.AtlasEffects;
import exiledsector.charts.atlas.TestBorders;
import exiledsector.charts.atlas.TestBorders.Border;
import exiledsector.charts.officer.OfficerText;
import exiledsector.charts.officer.turn.Intent;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AtlasNodeTextTest {

    private static final long SEED = 0xa71a5L;

    private static AtlasGenerator generator(AtlasState state) {
        List<AtlasRegion> regions = List.of(TestAtlasRules.region(AtlasRegion.NORMAL, 1f));
        List<AtlasSpecial> specials = List.of(
                new AtlasSpecial("bastion", AtlasSpecial.Kind.BASTION, AtlasSpecial.Placement.FIXED, 0f, 1f, 0f, 3, 25f, "", "", ""));
        AtlasRules rules = TestAtlasRules.over(regions).specials(specials).build();
        return new AtlasGenerator(SEED, rules, TestAtlasRules.NO_UNLOCKS, AtlasEffects.NONE, state);
    }

    @Test
    void aReachableBastionNamesItsChartRequirementBeforeInvitingAClick() {
        AtlasState state = new AtlasState(SEED);
        AtlasGenerator generator = generator(state);
        AtlasCell bastion = AtlasDevTools.nearestOpenSite(generator, state, "bastion");

        assertEquals(List.of(), AtlasNodeText.stateLines(generator, state, bastion, false));

        AtlasDevTools.reach(generator, state, bastion);

        assertEquals(List.of(new AtlasLine("A Bastion needs a tier 15 chart.", AtlasLine.Tone.MARKER),
                        new AtlasLine("Click to pick a Star Chart for this system", AtlasLine.Tone.GOOD)),
                AtlasNodeText.stateLines(generator, state, bastion, true));

        state.add(bastion, AtlasState.COMPLETED);

        assertEquals(List.of(new AtlasLine("Completed", AtlasLine.Tone.GOOD)), AtlasNodeText.stateLines(generator, state, bastion, false));
    }

    @Test
    void aSkirmishSystemNamesBothOfficersAndOffersNoSideToJoin() {
        ChartTables.useAnomalies(List.of(new ChartAnomalies.Definition(FactionSkirmish.ANOMALY_ID, 1f, 1, 15, "", "", true, Set.of(), false,
                List.of(), Set.of(), 0f)));
        AtlasState state = new AtlasState(TestBorders.SEED);
        AtlasGenerator generator = TestBorders.generator(state);
        Border border = TestBorders.border(generator, state, "tritachyon", "hegemony");
        AtlasCell cell = border.contested();
        state.setDeclaredIntents(List.of(Intent.push(border.attacker().recordId(), cell, border.defender().recordId()).encode()));
        assertTrue(AtlasAnomalies.insert(generator, state, cell, FactionSkirmish.ANOMALY_ID, AtlasAnomalyRecord.Source.WORLD, null).check().allows());
        String attackerFaction = ChartFactions.displayName(border.attacker().factionId());
        String defenderFaction = ChartFactions.displayName(border.defender().factionId());

        assertTrue(AtlasNodeText.markers(generator, state, cell, generator.node(cell)).contains(new AtlasLine(OfficerText.title(border.attacker()) + " of "
                + attackerFaction + " attacks " + OfficerText.title(border.defender()) + " of " + defenderFaction, AtlasLine.Tone.PLAIN)));
        assertTrue(AtlasNodeText.confirmLines(generator, state, cell, itemId -> 0).contains("Completing the system ends the fight permanently."));
        assertEquals(List.of(), AtlasNodeText.entryChoices(generator, state, cell));
        assertEquals(List.of(), AtlasNodeText.entryChoices(generator, state, AtlasCell.ORIGIN));
    }

    @Test
    void anAnomalysRewardLineFollowsItsDescription() throws Exception {
        ChartTables.loadAnomalies();
        String flares = AtlasNodeText.anomalyBody(StellarFlares.ANOMALY_ID).plain();
        String description = Translation.text("chart.atlas.anomaly." + StellarFlares.ANOMALY_ID + ".description");
        String reward = Translation.styled("chart.atlas.anomaly." + StellarFlares.ANOMALY_ID + ".reward").plain();

        assertTrue(flares.startsWith(description), flares);
        assertTrue(flares.endsWith("\n" + reward), flares);
    }

    @Test
    void aRelayStageSystemShowsItsStageAndItsLines() throws Exception {
        ChartTables.loadAnomalies();
        TestAtlasData.loadNodeEffects(new JSONArray().put(new JSONObject().put("id", RelayStages.STAGE_EFFECTS_ID)
                .put("effects", "CHART_FLEET_SIZE_PERCENT:20; CHART_QUANTITY_PERCENT:25")));
        AtlasState state = new AtlasState(SEED);
        AtlasGenerator generator = generator(state);
        AtlasCell cell = generator.lanes(AtlasCell.ORIGIN).get(0);
        AtlasAnomalies.insert(generator, state, cell, RelayNetwork.ANOMALY_ID, AtlasAnomalyRecord.Source.WORLD, null,
                new AtlasAnomalyRecord.Chain(3, 3, AtlasCell.ORIGIN));

        List<AtlasLine> markers = AtlasNodeText.markers(generator, state, cell, generator.node(cell));

        assertTrue(markers.contains(new AtlasLine("Stage 3 of 3", AtlasLine.Tone.PLAIN)), markers.toString());
        assertTrue(markers.stream().noneMatch(line -> line.plain().contains("unique")), markers.toString());
        List<String> styledLines = markers.stream().filter(line -> line.tone() == AtlasLine.Tone.STYLED).map(AtlasLine::plain).toList();
        assertEquals(List.of("40% increased enemy fleet size",
                "50% increased quantity of items found in the system"), styledLines);
        assertTrue(AtlasNodeText.confirmLines(generator, state, cell, itemId -> 0).stream().noneMatch(line -> line.contains("<")));
        assertTrue(AtlasNodeText.anomalyBody(generator, state, cell, RelayNetwork.ANOMALY_ID).plain().contains("Stage 3 of 3"));
        assertEquals(List.of(), AtlasNodeText.card(generator, state, cell, true).notes());
        assertEquals(StyledText.parse("<bad>40%</bad> x"), new AtlasLine("<bad>40%</bad> x", AtlasLine.Tone.STYLED).styled());
    }
}
