package exiledsector.items.hull;

import exiledsector.ModCsv;
import exiledsector.items.ItemDataIntegrity;
import exiledsector.items.ItemDataRules;
import exiledsector.items.ItemVolumes;
import exiledsector.items.modifier.CorruptionImplicitPool;
import exiledsector.items.modifier.ItemImplicits;
import exiledsector.items.modifier.ModifierScope;
import exiledsector.items.modifier.PrototypeImplicits;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;

public final class HullItemDataRules implements ItemDataRules {

    public static final HullItemDataRules INSTANCE = new HullItemDataRules();

    private HullItemDataRules() {
    }

    @Override
    public ModifierScope scope() {
        return ModifierScope.SECTION_ITEM;
    }

    @Override
    public void checkDefinitionRow(ItemDataIntegrity integrity, String file, int line, String definitionId, JSONObject row) {
        String sourcesText = ModCsv.text(row, SectionItem.UNIQUE_SOURCE_COLUMN);
        integrity.checkUniqueSources(file, line, definitionId, sourcesText);
        if (!sourcesText.isEmpty() && !ModCsv.isTrue(row, "unique")) {
            integrity.warning(file, line, definitionId + " names a source, but sources only apply to unique hull items");
        }
        integrity.checkVolume(file, line, definitionId, ModCsv.text(row, ItemVolumes.VOLUME_COLUMN));
        String mechanic = ModCsv.text(row, SectionItem.MECHANIC_COLUMN);
        if (!mechanic.isEmpty() && !SectionItem.MECHANICS.contains(mechanic)) {
            integrity.error(file, line, definitionId + " has an unknown mechanic \"" + mechanic + "\"; the mechanics are " + String.join(", ", SectionItem.MECHANICS));
        } else if (!mechanic.isEmpty() && !ModCsv.isTrue(row, "unique")) {
            integrity.warning(file, line, definitionId + " names a mechanic, but mechanics are meant for unique hull items");
        }
        String crew = ModCsv.text(row, SectionItem.CREW_COLUMN);
        if (!crew.isEmpty() && !SectionItem.CREW_VALUES.contains(crew)) {
            integrity.error(file, line, definitionId + " has an unknown crew \"" + crew + "\"; it must be blank or one of " + String.join(", ", SectionItem.CREW_VALUES));
        }
    }

    @Override
    public void checkItemFiles(ItemDataIntegrity integrity) throws IOException, JSONException {
        integrity.checkDefinitions(ModCsv.rows("id", SectionItem.definitionsPath()), SectionItem.definitionsPath(),
                ModifierScope.SECTION_ITEM);
        integrity.checkKindImplicits(ModCsv.rows("section", ItemImplicits.dataPath()), ItemImplicits.dataPath());
        integrity.checkCorruptionPool(ModCsv.rows(CorruptionImplicitPool.IMPLICIT_COLUMN, ItemImplicits.corruptionDataPath()),
                ItemImplicits.corruptionDataPath(), "the hull item corruption pool", ModifierScope.SECTION_ITEM);
        integrity.checkPrototypeImplicits(ModCsv.rows(PrototypeImplicits.BASE_COLUMN, PrototypeImplicits.dataPath()), PrototypeImplicits.dataPath(),
                ModCsv.rows("id", SectionItem.definitionsPath()), ModCsv.rows("section", ItemImplicits.dataPath()));
    }
}
