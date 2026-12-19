package exiledsector.items;

import exiledsector.items.hull.SectionItem;
import exiledsector.items.modifier.ItemImplicits;
import exiledsector.items.modifier.ItemModifiers;
import exiledsector.items.modifier.ModifierScope;
import exiledsector.items.starchart.StarChartDataRules;
import exiledsector.items.starchart.StarChartDefinitions;
import exiledsector.items.starchart.StarChartItems;
import exiledsector.items.subroutine.SubroutineDefinitions;
import exiledsector.items.subroutine.SubroutineImplicits;
import org.json.JSONArray;
import org.json.JSONException;

import java.util.List;

public final class ItemDataChecks {

    private ItemDataChecks() {
    }

    public static List<ItemDataIntegrity.Violation> check(JSONArray modifierRows, JSONArray subroutineRows, JSONArray hullItemRows, JSONArray implicitRows)
            throws JSONException {
        return checkWithStarCharts(modifierRows, subroutineRows, hullItemRows, implicitRows, new JSONArray(), new JSONArray(), new JSONArray());
    }

    public static List<ItemDataIntegrity.Violation> checkWithStarCharts(JSONArray modifierRows, JSONArray subroutineRows, JSONArray hullItemRows,
                                                                 JSONArray implicitRows, JSONArray chartModifierRows, JSONArray chartRows,
                                                                 JSONArray chartImplicitRows) throws JSONException {
        return checkAll(modifierRows, subroutineRows, hullItemRows, implicitRows, chartModifierRows, chartRows, chartImplicitRows, new JSONArray(),
                new JSONArray());
    }

    static List<ItemDataIntegrity.Violation> checkAll(JSONArray modifierRows, JSONArray subroutineRows, JSONArray hullItemRows,
                                                      JSONArray implicitRows, JSONArray chartModifierRows, JSONArray chartRows,
                                                      JSONArray chartImplicitRows, JSONArray subroutineImplicitRows,
                                                      JSONArray hullItemCorruptionRows) throws JSONException {
        ItemDataIntegrity integrity = new ItemDataIntegrity();
        integrity.checkModifiers(modifierRows, ItemModifiers.dataPath());
        integrity.checkModifiers(chartModifierRows, StarChartItems.MODIFIERS_PATH);
        integrity.checkDefinitions(subroutineRows, SubroutineDefinitions.dataPath(), ModifierScope.SUBROUTINE);
        integrity.checkDefinitions(hullItemRows, SectionItem.definitionsPath(), ModifierScope.SECTION_ITEM);
        integrity.checkDefinitions(chartRows, StarChartDefinitions.DATA_PATH, ModifierScope.STAR_CHART);
        integrity.checkKindImplicits(implicitRows, ItemImplicits.dataPath());
        StarChartDataRules.checkImplicits(integrity, chartImplicitRows);
        integrity.checkCorruptionPool(subroutineImplicitRows, SubroutineImplicits.DATA_PATH, "the subroutine corruption pool", ModifierScope.SUBROUTINE);
        integrity.checkCorruptionPool(hullItemCorruptionRows, ItemImplicits.corruptionDataPath(), "the hull item corruption pool",
                ModifierScope.SECTION_ITEM);
        return integrity.finish();
    }
}
