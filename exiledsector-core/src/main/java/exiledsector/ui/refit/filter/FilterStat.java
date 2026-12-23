package exiledsector.ui.refit.filter;

import java.util.Locale;

enum FilterStat {

    RANGE(0f, 1500f, 100f, 0),
    DPS(0f, 1000f, 100f, 0),
    DAMAGE(0f, 2000f, 100f, 0),
    EFFICIENCY(0f, 2f, 0.1f, 1),
    WING_RANGE(0f, 6000f, 500f, 0),
    REFIT_TIME(0f, 30f, 2f, 0),
    WING_SIZE(1f, 6f, 1f, 0);

    static final float SHORT_FORM_FROM = 10000f;

    private final float min;
    private final float max;
    private final float step;
    private final int decimals;

    FilterStat(float min, float max, float step, int decimals) {
        this.min = min;
        this.max = max;
        this.step = step;
        this.decimals = decimals;
    }

    float min() {
        return min;
    }

    float max() {
        return max;
    }

    float step() {
        return step;
    }

    int tickCount() {
        return Math.round((max - min) / step);
    }

    float tickValue(int tick) {
        return min + tick * step;
    }

    boolean excludes(float value, float lower, float upper) {
        return lower > min && value < lower || upper < max && value > upper;
    }

    String format(float value) {
        if (decimals > 0) {
            return String.format(Locale.ROOT, "%." + decimals + "f", value);
        }
        if (value >= SHORT_FORM_FROM) {
            return Math.round(value / 1000f) + "K";
        }
        return Integer.toString(Math.round(value));
    }

    String labelKey() {
        return "pickerFilters.stat." + name() + ".label";
    }

    String tooltipKey() {
        return "pickerFilters.stat." + name() + ".tooltip";
    }
}
