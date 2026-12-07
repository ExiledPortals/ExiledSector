package exiledsector.items.starchart;

import com.fs.starfarer.api.campaign.SpecialItemSpecAPI;
import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import exiledsector.charts.atlas.AtlasCatalysts;
import exiledsector.charts.atlas.AtlasNames;
import exiledsector.items.crafting.material.MaterialItems;

import java.awt.Color;

public final class AtlasCatalystItems {

    private static final Color TERMINUS_COLOR = new Color(190, 120, 255);
    private static final Color SURVEY_COLOR = new Color(110, 210, 230);
    private static final Color ORDERS_COLOR = new Color(240, 180, 90);

    private AtlasCatalystItems() {
    }

    public static Color color(AtlasCatalysts.Family family) {
        if (family == null) {
            return TERMINUS_COLOR;
        }
        return switch (family) {
            case TERMINUS -> TERMINUS_COLOR;
            case SURVEY -> SURVEY_COLOR;
            case ORDERS -> ORDERS_COLOR;
        };
    }

    public static StyledText addsLine(AtlasCatalysts.Catalyst catalyst) {
        return Translation.msg("catalyst.adds").arg("anomaly", AtlasNames.anomaly(catalyst.anomalyId())).styled();
    }

    public static void localise() {
        for (AtlasCatalysts.Catalyst catalyst : AtlasCatalysts.all()) {
            SpecialItemSpecAPI spec = MaterialItems.spec(catalyst.itemId());
            if (spec != null) {
                spec.setName(Translation.data("catalyst." + catalyst.itemId() + ".name", spec.getName()));
            }
        }
    }
}
