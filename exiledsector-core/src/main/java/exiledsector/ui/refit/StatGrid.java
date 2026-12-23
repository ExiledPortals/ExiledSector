package exiledsector.ui.refit;

import com.fs.starfarer.api.ui.LabelAPI;
import com.fs.starfarer.api.ui.UIComponentAPI;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Set;
import java.util.TreeMap;

final class StatGrid {

    static final int MAX_ROWS = 80;
    static final int NEW_ROW_INDEX = 1000;
    static final String GET_ROW = "getRow";
    static final String UPDATE_ROW_TEXT = "updateRowText";
    static final String COMPUTE_HEIGHT = "computeHeight";
    static final String ADD_ROW = "add";
    static final String NAME_LABEL_FIELD = "nameLabel";
    static final String VALUE_LABEL_FIELD = "valueLabel";
    static final String AUTO_SIZE = "autoSize";

    record Row(UIComponentAPI component, LabelAPI nameLabel, LabelAPI valueLabel) {

        String name() {
            return nameLabel.getText();
        }
    }

    record StatRow(String name, String value) {
    }

    private final UIComponentAPI grid;
    private final List<UIComponentAPI> ancestors;
    private final NavigableMap<Integer, Row> rowsByIndex = new TreeMap<>();
    private final float rowPitch;
    private int nextNewIndex = NEW_ROW_INDEX;

    private StatGrid(UIComponentAPI grid, List<UIComponentAPI> ancestors) throws Throwable {
        this.grid = grid;
        this.ancestors = ancestors;
        this.rowPitch = (float) UiReflection.call(grid, COMPUTE_HEIGHT, 2) - (float) UiReflection.call(grid, COMPUTE_HEIGHT, 1);
        for (int index = 0; index < MAX_ROWS; index++) {
            Row row = rowOf(UiReflection.call(grid, GET_ROW, 0, index));
            if (row != null) {
                rowsByIndex.put(index, row);
            }
        }
    }

    static List<StatGrid> findIn(UIComponentAPI contents) throws Throwable {
        List<StatGrid> grids = new ArrayList<>();
        collect(contents, new ArrayList<>(), grids);
        return grids;
    }

    UIComponentAPI component() {
        return grid;
    }

    List<UIComponentAPI> ancestors() {
        return ancestors;
    }

    Integer indexOf(String rowName) {
        for (Map.Entry<Integer, Row> entry : rowsByIndex.entrySet()) {
            if (rowName.equals(entry.getValue().name())) {
                return entry.getKey();
            }
        }
        return null;
    }

    Row row(int index) {
        return rowsByIndex.get(index);
    }

    Map<String, String> shownValues() {
        Map<String, String> shownValues = new HashMap<>();
        rowsByIndex.values().forEach(row -> shownValues.putIfAbsent(row.name(), row.valueLabel().getText()));
        return shownValues;
    }

    int[] contiguousRange(Set<String> rowNames) {
        int firstIndex = -1;
        int lastIndex = -1;
        for (Map.Entry<Integer, Row> entry : rowsByIndex.entrySet()) {
            if (rowNames.contains(entry.getValue().name())) {
                if (firstIndex >= 0 && entry.getKey() != lastIndex + 1) return null;
                if (firstIndex < 0) firstIndex = entry.getKey();
                lastIndex = entry.getKey();
            }
        }
        return firstIndex < 0 ? null : new int[]{firstIndex, lastIndex};
    }

    float replace(int firstIndex, int lastIndex, List<StatRow> newRows) throws Throwable {
        List<Row> oldRows = new ArrayList<>();
        for (int index = firstIndex; index <= lastIndex; index++) {
            oldRows.add(rowsByIndex.remove(index));
        }
        int indexShift = newRows.size() - oldRows.size();
        shiftRowsAfter(lastIndex, indexShift);
        for (int position = 0; position < newRows.size(); position++) {
            StatRow newRow = newRows.get(position);
            Row row = position < oldRows.size() ? oldRows.get(position) : addRow();
            write(row.nameLabel(), newRow.name());
            write(row.valueLabel(), newRow.value());
            row.valueLabel().setHighlight();
            place(row, firstIndex + position);
        }
        for (int position = newRows.size(); position < oldRows.size(); position++) {
            UiReflection.call(grid, "removeComponent", oldRows.get(position).component());
        }
        return indexShift * rowPitch;
    }

    boolean isAttached() throws Throwable {
        UIComponentAPI parent = ancestors.get(ancestors.size() - 1);
        for (Object child : UiReflection.children(parent)) {
            if (child == grid) return true;
        }
        return false;
    }

    private void shiftRowsAfter(int lastIndex, int indexShift) {
        if (indexShift == 0) return;
        Map<Integer, Row> movedRows = new TreeMap<>(rowsByIndex.tailMap(lastIndex + 1));
        movedRows.keySet().forEach(rowsByIndex::remove);
        movedRows.forEach((index, row) -> {
            rowsByIndex.put(index + indexShift, row);
            place(row, index + indexShift);
        });
    }

    private Row addRow() throws Throwable {
        Row row = rowOf(UiReflection.callAccepting(grid, ADD_ROW, 0, nextNewIndex++, "", ""));
        if (row == null) {
            throw new IllegalStateException("the stat grid added a row without labels");
        }
        return row;
    }

    private void place(Row row, int index) {
        row.component().getPosition().inTL(0f, index * rowPitch);
    }

    private static void write(LabelAPI label, String text) throws Throwable {
        if (!text.equals(label.getText())) {
            label.setText(text);
            UiReflection.call(label, AUTO_SIZE);
        }
    }

    private static Row rowOf(Object rowObject) throws Throwable {
        if (!(rowObject instanceof UIComponentAPI rowComponent)) return null;
        LabelAPI nameLabel = UiReflection.fieldNamed(rowObject, NAME_LABEL_FIELD, LabelAPI.class);
        LabelAPI valueLabel = UiReflection.fieldNamed(rowObject, VALUE_LABEL_FIELD, LabelAPI.class);
        return nameLabel == null || valueLabel == null ? null : new Row(rowComponent, nameLabel, valueLabel);
    }

    private static void collect(Object component, List<UIComponentAPI> path, List<StatGrid> grids) throws Throwable {
        if (component instanceof UIComponentAPI uiComponent && !path.isEmpty() && UiReflection.hasMethod(component, GET_ROW, 2)
                && UiReflection.hasMethod(component, UPDATE_ROW_TEXT, 3)) {
            grids.add(new StatGrid(uiComponent, List.copyOf(path)));
            return;
        }
        if (!(component instanceof UIComponentAPI uiComponent)) return;
        path.add(uiComponent);
        for (Object child : UiReflection.children(component)) {
            collect(child, path, grids);
        }
        path.remove(path.size() - 1);
    }
}
