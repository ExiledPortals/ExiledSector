package exiledsector.ui.refit.filter;

import com.fs.starfarer.api.Global;
import exiledsector.ModSettings;

import java.util.List;

public final class PickerFilterSettings {

    public static final String ENABLED_FIELD_ID = "exiledSector_pickerFilters";
    public static final boolean DEFAULT_ENABLED = true;
    public static final String SEARCH_MODE_FIELD_ID = "exiledSector_pickerSearchMode";
    public static final String SORT_AND_FILTER = "Sort and Filter";
    public static final String FILTER = "Filter";
    public static final String SORT = "Sort";
    public static final List<String> SEARCH_MODES = List.of(SORT_AND_FILTER, FILTER, SORT);
    static final String REFIT_FILTERS_MOD_ID = "refitfilters";

    private PickerFilterSettings() {
    }

    static boolean enabled() {
        return ModSettings.booleanOr(ENABLED_FIELD_ID, DEFAULT_ENABLED) && !refitFiltersEnabled();
    }

    static boolean refitFiltersEnabled() {
        return Global.getSettings().getModManager().isModEnabled(REFIT_FILTERS_MOD_ID);
    }

    static SearchMode searchMode() {
        return switch (ModSettings.stringOr(SEARCH_MODE_FIELD_ID, SORT_AND_FILTER)) {
            case FILTER -> SearchMode.FILTER;
            case SORT -> SearchMode.SORT;
            default -> SearchMode.SORT_AND_FILTER;
        };
    }

    static SortKey defaultSort() {
        return SortKey.OP;
    }
}
