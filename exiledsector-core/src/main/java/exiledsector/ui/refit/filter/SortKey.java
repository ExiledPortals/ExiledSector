package exiledsector.ui.refit.filter;

enum SortKey {

    NAME(false),
    OP(true),
    RANGE(true),
    DAMAGE(true),
    DPS(true),
    EFFICIENCY(true),
    REFIT_TIME(false),
    WING_SIZE(true);

    private final boolean descendingFirst;

    SortKey(boolean descendingFirst) {
        this.descendingFirst = descendingFirst;
    }

    boolean descendingFirst() {
        return descendingFirst;
    }

    String labelKey() {
        return "pickerFilters.sort." + name() + ".label";
    }

    String tooltipKey() {
        return "pickerFilters.sort." + name() + ".tooltip";
    }
}
