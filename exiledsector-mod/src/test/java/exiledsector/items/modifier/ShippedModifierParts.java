package exiledsector.items.modifier;

import exiledsector.TestCsv;
import exiledsector.charts.loot.BiomeModifiers;
import exiledsector.items.HullItemRows;
import exiledsector.items.TestItemRows;
import exiledsector.items.crafting.material.Engrams;
import exiledsector.items.hull.SectionItem;
import exiledsector.items.subroutine.SubroutineDefinitions;
import exiledsector.skills.skilleffect.EffectAliases;

public final class ShippedModifierParts {

    private ShippedModifierParts() {
    }

    public static void load() throws Exception {
        TestCsv.load("alias", EffectAliases.dataPath(), HullItemRows.shippedRows(EffectAliases.dataPath()), EffectAliases::load);
        ItemModifiers.register(HullItemRows.shippedRows(ItemModifiers.dataPath()));
        TestItemRows.register(HullItemRows.shippedRows(SubroutineDefinitions.dataPath()), HullItemRows.shippedRows(SectionItem.definitionsPath()));
        TestImplicits.load(HullItemRows.shippedRows(ItemImplicits.dataPath()), HullItemRows.shippedRows(ItemImplicits.corruptionDataPath()),
                HullItemRows.shippedRows(PrototypeImplicits.dataPath()));
        Engrams.register(HullItemRows.shippedRows(Engrams.PATH));
        BiomeModifiers.register(HullItemRows.shippedRows(BiomeModifiers.PATH));
    }
}
