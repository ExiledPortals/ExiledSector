package exiledsector.items.unlocked;

import exiledsector.ModCsv;
import exiledsector.data.CsvTable;
import exiledsector.items.ItemDataIntegrity;
import exiledsector.items.ItemDataRules;
import exiledsector.items.modifier.CorruptionImplicitPool;
import exiledsector.items.modifier.ModifierScope;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.Set;
import java.util.function.Predicate;

public final class UnlockedDataRules implements ItemDataRules {

    public record Shape(ModifierScope scope, UnlockedModifierPool<?> pool, UnlockedDefinitions definitions, String implicitsPath,
                        String corruptionPoolNoun, Predicate<String> isPrivateId, CsvTable<Set<String>> exclusions, String privateNoun) {
    }

    private final Shape shape;

    public UnlockedDataRules(Shape shape) {
        this.shape = shape;
    }

    @Override
    public ModifierScope scope() {
        return shape.scope();
    }

    @Override
    public boolean definitionsAreUnique() {
        return true;
    }

    @Override
    public String modifierFile() {
        return shape.pool().path();
    }

    @Override
    public void checkModifierFiles(ItemDataIntegrity integrity) throws IOException, JSONException {
        JSONArray rows = ModCsv.rows("id", shape.pool().path());
        integrity.checkModifiers(rows, shape.pool().path());
        shape.pool().checkRows(integrity, rows);
    }

    @Override
    public void checkItemFiles(ItemDataIntegrity integrity) throws IOException, JSONException {
        String uniquesPath = shape.definitions().uniquesPath();
        integrity.checkDefinitions(ModCsv.rows("id", uniquesPath), uniquesPath, shape.scope());
        integrity.checkCorruptionPool(ModCsv.rows(CorruptionImplicitPool.IMPLICIT_COLUMN, shape.implicitsPath()), shape.implicitsPath(),
                shape.corruptionPoolNoun(), shape.scope());
    }

    @Override
    public void checkDefinitionRow(ItemDataIntegrity integrity, String file, int line, String definitionId, JSONObject row) {
        String baseColumn = shape.definitions().baseColumn();
        String baseId = ModCsv.text(row, baseColumn);
        if (baseId.isEmpty()) {
            integrity.error(file, line, definitionId + " has no " + baseColumn);
        } else if (shape.isPrivateId().test(baseId)) {
            integrity.error(file, line, definitionId + " is built on " + baseId + ", which is itself a " + shape.privateNoun());
        } else if (shape.exclusions().get().contains(baseId)) {
            integrity.error(file, line, definitionId + " is built on " + baseId + ", which " + shape.exclusions().path() + " excludes");
        }
        integrity.checkUniqueSources(file, line, definitionId, ModCsv.text(row, UnlockedDefinitions.SOURCE_COLUMN));
    }
}
