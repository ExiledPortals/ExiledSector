package exiledsector.items.starchart;

import exiledsector.ExiledSector;
import exiledsector.ModCsv;
import exiledsector.items.modifier.ItemModifiers;
import exiledsector.items.modifier.ModifierScope;
import exiledsector.items.name.StarChartNames;
import org.apache.log4j.Logger;

public final class StarChartItems {

    public static final String MODIFIERS_PATH = ExiledSector.configPath("star_chart_modifiers.csv");
    private static final Logger LOG = Logger.getLogger(StarChartItems.class);

    private StarChartItems() {
    }

    public static void load() {
        ModCsv.load("id", MODIFIERS_PATH, LOG, rows -> ItemModifiers.registerPart(ModifierScope.STAR_CHART, rows, MODIFIERS_PATH));
        StarChartImplicits.load();
        StarChartDefinitions.load();
        StarChartNames.load();
    }
}
