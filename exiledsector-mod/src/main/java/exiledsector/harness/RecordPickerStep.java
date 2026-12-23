package exiledsector.harness;

import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import com.fs.starfarer.api.plugins.AutofitPlugin;
import com.fs.starfarer.api.ui.CustomPanelAPI;
import com.fs.starfarer.api.ui.UIPanelAPI;
import exiledsector.ui.refit.PickerList;
import exiledsector.ui.refit.UiReflection;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

final class RecordPickerStep implements HarnessStep {

    static final String WEAPON_PICKER = "WeaponPickerDialog";
    static final String FIGHTER_PICKER = "FighterPickerDialog";
    static final Set<String> PICKERS = Set.of(WEAPON_PICKER, FIGHTER_PICKER);
    static final String FILTER_PANEL_PLUGIN = "FilterPanel";
    static final int SUMMARY_ROWS = 5;

    record Expectations(List<String> contains, List<String> lacks, int minRows, int maxRows, Boolean filterPanel) {

        static Expectations parse(JSONObject step) throws JSONException {
            return new Expectations(HarnessScenario.strings(step.optJSONArray("contains")), HarnessScenario.strings(step.optJSONArray("lacks")),
                    step.optInt("minRows", 0), step.optInt("maxRows", Integer.MAX_VALUE),
                    step.has("filterPanel") ? step.getBoolean("filterPanel") : null);
        }
    }

    private record Row(String id, String name, JSONObject record) {
    }

    private final String dataName;
    private final Expectations expectations;

    RecordPickerStep(String dataName, Expectations expectations) {
        this.dataName = dataName;
        this.expectations = expectations;
    }

    @Override
    public String name() {
        return "recordPicker as " + dataName;
    }

    @Override
    public StepOutcome advance(StepContext context) throws Throwable {
        Object picker = ScreenTargets.findShown(component -> component instanceof UIPanelAPI
                && PICKERS.contains(component.getClass().getSimpleName()));
        if (!(picker instanceof UIPanelAPI pickerPanel)) {
            return StepOutcome.failed("no weapon or fighter picker is open");
        }
        boolean weaponPicker = WEAPON_PICKER.equals(picker.getClass().getSimpleName());
        Object list = PickerList.of(pickerPanel);
        List<Row> rows = new ArrayList<>();
        if (list != null) {
            for (Object row : PickerList.rows(list)) {
                Row described = describe(weaponPicker ? weaponOf(row) : UiReflection.call(row, "getCustomData"));
                if (described != null) {
                    rows.add(described);
                }
            }
        }
        boolean filterPanelShown = ScreenTargets.findShown(component -> component instanceof CustomPanelAPI panel
                && panel.getPlugin() != null && FILTER_PANEL_PLUGIN.equals(panel.getPlugin().getClass().getSimpleName())) != null;
        JSONArray records = new JSONArray();
        List<String> summary = new ArrayList<>();
        for (Row row : rows) {
            records.put(row.record());
            if (summary.size() < SUMMARY_ROWS) {
                summary.add(row.name());
            }
        }
        context.results().addData(dataName, new JSONObject()
                .put("picker", weaponPicker ? "weapons" : "fighters")
                .put("filterPanel", filterPanelShown)
                .put("rows", records));
        String detail = rows.size() + " rows" + (filterPanelShown ? " with" : " without") + " the filter panel, first " + summary;
        List<String> problems = problems(rows, filterPanelShown);
        return problems.isEmpty() ? StepOutcome.passed(detail) : StepOutcome.failed(String.join("; ", problems) + "; " + detail);
    }

    private List<String> problems(List<Row> rows, boolean filterPanelShown) {
        List<String> problems = new ArrayList<>();
        for (String wanted : expectations.contains()) {
            if (rows.stream().noneMatch(row -> wanted.equals(row.id()) || wanted.equals(row.name()))) {
                problems.add("missing " + wanted);
            }
        }
        for (String unwanted : expectations.lacks()) {
            if (rows.stream().anyMatch(row -> unwanted.equals(row.id()) || unwanted.equals(row.name()))) {
                problems.add("lists " + unwanted);
            }
        }
        if (rows.size() < expectations.minRows() || rows.size() > expectations.maxRows()) {
            problems.add("expected " + expectations.minRows() + " to " + expectations.maxRows() + " rows");
        }
        if (expectations.filterPanel() != null && expectations.filterPanel() != filterPanelShown) {
            problems.add(expectations.filterPanel() ? "the filter panel is missing" : "the filter panel is shown");
        }
        return problems;
    }

    private static Object weaponOf(Object row) throws Throwable {
        UIPanelAPI content = PickerList.rowContent(row);
        return content == null ? null : UiReflection.call(content, PickerList.ROW_CONTENT_MARKER);
    }

    private static Row describe(Object available) throws JSONException {
        if (available instanceof AutofitPlugin.AvailableWeapon weapon && weapon.getSpec() != null) {
            WeaponSpecAPI spec = weapon.getSpec();
            JSONObject record = new JSONObject()
                    .put("id", spec.getWeaponId())
                    .put("name", spec.getWeaponName())
                    .put("damageType", String.valueOf(spec.getDamageType()))
                    .put("damagePerShot", spec.getDerivedStats().getDamagePerShot())
                    .put("empPerShot", spec.getDerivedStats().getEmpPerShot())
                    .put("sustainedDps", spec.getDerivedStats().getSustainedDps())
                    .put("range", spec.getMaxRange())
                    .put("beam", spec.isBeam())
                    .put("pointDefense", spec.getAIHints().contains(WeaponAPI.AIHints.PD) || spec.getAIHints().contains(WeaponAPI.AIHints.PD_ALSO))
                    .put("ammo", spec.usesAmmo())
                    .put("op", spec.getOrdnancePointCost(null))
                    .put("price", weapon.getPrice());
            return new Row(spec.getWeaponId(), spec.getWeaponName(), record);
        }
        if (available instanceof AutofitPlugin.AvailableFighter fighter && fighter.getWingSpec() != null) {
            FighterWingSpecAPI spec = fighter.getWingSpec();
            JSONObject record = new JSONObject()
                    .put("id", spec.getId())
                    .put("name", spec.getWingName())
                    .put("range", spec.getRange())
                    .put("refitTime", spec.getRefitTime())
                    .put("fighters", spec.getNumFighters())
                    .put("op", spec.getOpCost(null))
                    .put("price", fighter.getPrice());
            return new Row(spec.getId(), spec.getWingName(), record);
        }
        return null;
    }
}
