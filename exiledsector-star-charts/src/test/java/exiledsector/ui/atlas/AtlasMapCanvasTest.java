package exiledsector.ui.atlas;

import exiledsector.charts.ChartTables;
import exiledsector.charts.anomaly.ChartAnomalies;
import exiledsector.charts.anomaly.breach.SpatialBreach;
import exiledsector.charts.atlas.AtlasAnomalies;
import exiledsector.charts.atlas.AtlasAnomalyRecord;
import exiledsector.charts.atlas.AtlasCell;
import exiledsector.charts.atlas.AtlasDevTools;
import exiledsector.charts.atlas.AtlasGenerator;
import exiledsector.charts.atlas.AtlasRegion;
import exiledsector.charts.atlas.AtlasRules;
import exiledsector.charts.atlas.AtlasSpecial;
import exiledsector.charts.atlas.AtlasState;
import exiledsector.charts.atlas.AtlasEffects;
import exiledsector.charts.atlas.TestAtlasRules;
import exiledsector.ui.TreeViewport;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

class AtlasMapCanvasTest {

    private static final long SEED = 0xa71a5L;

    private static AtlasGenerator generator(AtlasState state) {
        List<AtlasRegion> regions = List.of(TestAtlasRules.region(AtlasRegion.NORMAL, 1f));
        List<AtlasSpecial> specials = List.of(
                new AtlasSpecial("bastion", AtlasSpecial.Kind.BASTION, AtlasSpecial.Placement.FIXED, 0f, 1f, 0f, 3, 25f, "", "", ""));
        AtlasRules rules = TestAtlasRules.over(regions).specials(specials).build();
        return new AtlasGenerator(SEED, rules, TestAtlasRules.NO_UNLOCKS, AtlasEffects.NONE, state);
    }

    private static AtlasMapCanvas canvas(AtlasGenerator generator, AtlasState state) {
        return new AtlasMapCanvas(generator, state, new AtlasScenery(generator.seed()), null);
    }

    @Test
    void eachAnomalyOrbitsItsSystemAsAnIconThatCanBeHovered() throws Exception {
        ChartTables.loadAnomalies();
        AtlasState state = new AtlasState(SEED);
        AtlasGenerator generator = generator(state);
        AtlasCell bastion = AtlasDevTools.nearestOpenSite(generator, state, "bastion");
        AtlasDevTools.reach(generator, state, bastion);
        AtlasAnomalies.insert(generator, state, bastion, SpatialBreach.ANOMALY_ID, AtlasAnomalyRecord.Source.WORLD, null);
        AtlasMapCanvas canvas = canvas(generator, state);
        TreeViewport view = unboundedView(640f, 360f, AtlasMapCanvas.MIN_ZOOM);

        float orbit = canvas.footprint(view, bastion) * AtlasMapCanvas.ANOMALY_ORBIT_SHARE;
        float iconX = canvas.screenX(view, bastion) + (float) Math.cos(AtlasMapCanvas.ANOMALY_FIRST_ANGLE) * orbit;
        float iconY = canvas.screenY(view, bastion) + (float) Math.sin(AtlasMapCanvas.ANOMALY_FIRST_ANGLE) * orbit;
        AtlasMapCanvas.AnomalyIcon icon = canvas.anomalyAt(view, iconX, iconY);
        assertEquals(bastion, icon.cell());
        assertEquals(SpatialBreach.ANOMALY_ID, icon.anomalyId());
        assertEquals(ChartAnomalies.definition(SpatialBreach.ANOMALY_ID).icon(), icon.iconPath());
        assertFalse(icon.iconPath().isEmpty());
        assertNull(icon.chain());
        assertNull(canvas.anomalyAt(view, canvas.screenX(view, bastion), canvas.screenY(view, bastion)));
    }

    private static TreeViewport unboundedView(float centerX, float centerY, float zoom) {
        return new TreeViewport(centerX, centerY, zoom, Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.POSITIVE_INFINITY,
                Float.POSITIVE_INFINITY);
    }
}
