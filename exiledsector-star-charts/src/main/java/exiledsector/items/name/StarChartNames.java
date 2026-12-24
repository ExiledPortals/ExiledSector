package exiledsector.items.name;

import exiledsector.ExiledSector;
import exiledsector.ModJson;
import exiledsector.items.ItemType;
import org.apache.log4j.Logger;
import org.json.JSONException;
import org.json.JSONObject;

public final class StarChartNames {

    static final String DATA_PATH = ExiledSector.configPath("star_chart_names.json");
    private static final Logger LOG = Logger.getLogger(StarChartNames.class);

    private StarChartNames() {
    }

    public static void load() {
        ModJson.load(DATA_PATH, true, LOG, StarChartNames::register);
    }

    public static void register(JSONObject wordsJson) throws JSONException {
        if (wordsJson == null) {
            ItemNames.useTypeWords(ItemType.STAR_CHART, null);
            return;
        }
        ItemNames.useTypeWords(ItemType.STAR_CHART, ItemNames.NameWords.parse(wordsJson, "in " + DATA_PATH));
    }
}
