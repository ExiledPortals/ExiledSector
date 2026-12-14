package exiledsector.charts.anomaly.habitat;

import exiledsector.charts.anomaly.AnomalyState;
import exiledsector.charts.anomaly.StateFields;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

final class SleeperPods {

    static final int POD_COUNT = 3;
    static final String PODS_FIELD = "pods";
    static final String WOKEN_FIELD = "woken";

    private SleeperPods() {
    }

    static void record(AnomalyState state, Random random) {
        List<String> seeds = new ArrayList<>();
        for (int pod = 0; pod < POD_COUNT; pod++) {
            seeds.add(StateFields.seed(random.nextLong()));
        }
        state.put(PODS_FIELD, StateFields.join(seeds));
    }

    static List<Long> seeds(AnomalyState state) {
        List<Long> seeds = new ArrayList<>();
        for (String encoded : state.list(PODS_FIELD)) {
            try {
                seeds.add(Long.parseLong(encoded, Character.MAX_RADIX));
            } catch (NumberFormatException ignored) {
                return List.of();
            }
        }
        return seeds;
    }

    static int woken(AnomalyState state) {
        return state.has(WOKEN_FIELD) ? state.integer(WOKEN_FIELD) : -1;
    }

    static boolean wake(AnomalyState state, int pod) {
        if (woken(state) >= 0 || pod < 0 || pod >= seeds(state).size()) {
            return false;
        }
        state.put(WOKEN_FIELD, pod);
        return true;
    }
}
