package exiledsector.ui.refit.filter;

enum SearchMode {

    SORT(true, false),
    FILTER(false, true),
    SORT_AND_FILTER(true, true);

    private final boolean sorts;
    private final boolean filters;

    SearchMode(boolean sorts, boolean filters) {
        this.sorts = sorts;
        this.filters = filters;
    }

    boolean sorts() {
        return sorts;
    }

    boolean filters() {
        return filters;
    }
}
