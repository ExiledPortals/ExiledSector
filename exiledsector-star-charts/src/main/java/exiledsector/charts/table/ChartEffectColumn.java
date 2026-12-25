package exiledsector.charts.table;

import exiledsector.charts.effect.ChartModifier;
import exiledsector.charts.generation.ChartGenContext;
import exiledsector.data.CsvRows;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public final class ChartEffectColumn {

    static final String COLUMN = "effects";

    private ChartEffectColumn() {
    }

    public static List<ChartGenContext.AppliedEffect> parse(CsvRows csv, JSONObject row, String id) {
        List<ChartGenContext.AppliedEffect> effects = new ArrayList<>();
        csv.weights(row, COLUMN, id, null, true).forEach((name, value) -> {
            ChartModifier effect = ChartModifier.byNameOrNull(name);
            if (effect == null) {
                csv.problem(id, COLUMN, name + " (not a chart effect)");
            } else {
                effects.add(new ChartGenContext.AppliedEffect(effect, value));
            }
        });
        return effects;
    }
}
