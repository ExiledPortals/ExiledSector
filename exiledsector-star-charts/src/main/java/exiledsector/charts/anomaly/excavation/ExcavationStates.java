package exiledsector.charts.anomaly.excavation;

import exiledsector.charts.anomaly.AnomalyRun;
import exiledsector.charts.anomaly.AnomalyState;
import exiledsector.charts.run.ChartRun;

import java.util.ArrayList;
import java.util.List;

public final class ExcavationStates {

    static final String SCOUTED_FIELD = "scouted";

    private ExcavationStates() {
    }

    static AnomalyState of(ChartRun run) {
        return AnomalyState.of(run, ExcavationSites.ANOMALY_ID);
    }

    public static AnomalyState of(AnomalyRun host) {
        return host == null ? AnomalyState.of(null, ExcavationSites.ANOMALY_ID) : host.state(ExcavationSites.ANOMALY_ID);
    }

    public static void record(AnomalyState state, ExcavationSite site) {
        state.put(Integer.toString(site.index()), site.encode());
    }

    public static List<ExcavationSite> all(ChartRun run) {
        return all(of(run));
    }

    public static List<ExcavationSite> all(AnomalyState state) {
        List<ExcavationSite> sites = new ArrayList<>();
        for (int index = 0; ; index++) {
            String stored = state.text(Integer.toString(index));
            if (stored == null) {
                return sites;
            }
            ExcavationSite site = ExcavationSite.decode(index, stored);
            if (site != null) {
                sites.add(site);
            }
        }
    }

    public static List<ExcavationSite> standing(ChartRun run) {
        return standing(of(run));
    }

    public static List<ExcavationSite> standing(AnomalyState state) {
        return all(state).stream().filter(site -> !site.cleared()).toList();
    }

    public static ExcavationSite at(ChartRun run, String planetId) {
        return at(of(run), planetId);
    }

    public static ExcavationSite at(AnomalyState state, String planetId) {
        if (planetId == null) {
            return null;
        }
        for (ExcavationSite site : all(state)) {
            if (planetId.equals(site.planetId())) {
                return site;
            }
        }
        return null;
    }

    public static ExcavationSite standingAt(ChartRun run, String planetId) {
        return standingAt(of(run), planetId);
    }

    public static ExcavationSite standingAt(AnomalyState state, String planetId) {
        ExcavationSite site = at(state, planetId);
        return site == null || site.cleared() ? null : site;
    }

    static boolean scouted(ChartRun run, ExcavationSite site) {
        return scouted(of(run), site);
    }

    static boolean scouted(AnomalyState state, ExcavationSite site) {
        return state.listHas(SCOUTED_FIELD, site.planetId());
    }

    static boolean scout(ChartRun run, ExcavationSite site) {
        return scout(of(run), site);
    }

    static boolean scout(AnomalyState state, ExcavationSite site) {
        return state.addToList(SCOUTED_FIELD, site.planetId());
    }

    static boolean clear(ChartRun run, ExcavationSite site) {
        return run != null && clear(of(run), site);
    }

    static boolean clear(AnomalyState state, ExcavationSite site) {
        ExcavationSite current = site == null ? null : at(state, site.planetId());
        if (current == null || current.cleared()) {
            return false;
        }
        record(state, current.asCleared());
        return true;
    }

    static boolean clearShaft(ChartRun run, ExcavationSite site, ExcavationSite.Access shaft) {
        return run != null && clearShaft(of(run), site, shaft);
    }

    static boolean clearShaft(AnomalyState state, ExcavationSite site, ExcavationSite.Access shaft) {
        ExcavationSite current = site == null ? null : at(state, site.planetId());
        if (current == null || current.cleared()) {
            return false;
        }
        ExcavationSite remaining = current.withoutShaft(shaft);
        if (remaining.equals(current)) {
            return false;
        }
        record(state, remaining);
        return true;
    }
}
