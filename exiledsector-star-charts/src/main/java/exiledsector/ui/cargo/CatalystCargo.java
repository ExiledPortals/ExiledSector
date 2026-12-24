package exiledsector.ui.cargo;

import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.charts.atlas.AtlasCatalysts;
import exiledsector.i18n.Translation;
import exiledsector.items.ItemTooltip;
import exiledsector.items.crafting.material.MaterialItems;
import exiledsector.items.starchart.AtlasCatalystItems;
import exiledsector.ui.VanillaText;

public final class CatalystCargo {

    private static final float CATEGORY_PAD = 2f;

    private CatalystCargo() {
    }

    public static CargoIconLook look(AtlasCatalysts.Family family) {
        return CargoIconLook.withArt(AtlasCatalystItems.color(family), new CatalystLook(family));
    }

    public static void writeTooltip(TooltipMakerAPI tooltip, String itemId, float pad) {
        AtlasCatalysts.Catalyst catalyst = AtlasCatalysts.byItemId(itemId);
        ItemTooltip.addTitle(tooltip, MaterialItems.displayName(itemId), AtlasCatalystItems.color(catalyst == null ? null : catalyst.family()));
        VanillaText.plainPara(tooltip, Translation.text("catalyst.category"), CATEGORY_PAD, Misc.getGrayColor());
        if (catalyst != null) {
            VanillaText.addPara(tooltip, AtlasCatalystItems.addsLine(catalyst), pad, Misc.getTextColor());
            VanillaText.plainPara(tooltip, Translation.text("catalyst.consumes"), pad, Misc.getTextColor());
        }
    }
}
