package exiledsector.charts.anomaly.excavation;

import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.ExiledSector;
import exiledsector.ui.refit.UiReflection;
import org.apache.log4j.Logger;

import java.util.ArrayList;
import java.util.List;

final class ShaftDeploymentScreen {

    static final String SHOWING_METHOD = "isShowingDeploymentDialog";
    static final String DIALOG_METHOD = "createSimFleetMember";
    static final String GRID_REMOVE_METHOD = "removeIconFor";
    static final String GRID_MEMBERS_METHOD = "getMembers";
    private static final Logger LOG = Logger.getLogger(ShaftDeploymentScreen.class);

    private boolean unreachable;

    int holdBackFromCurrentState(int maxShipSize) {
        if (unreachable) {
            return 0;
        }
        try {
            return holdBack(UiReflection.currentAppState(), maxShipSize);
        } catch (Throwable error) {
            unreachable = true;
            LOG.warn(ExiledSector.LOG_PREFIX + "Could not reach the deployment screen, so cruisers and capitals may be offered for this shaft fight", error);
            return 0;
        }
    }

    static int holdBack(Object combatState, int maxShipSize) throws Throwable {
        if (!Boolean.TRUE.equals(UiReflection.call(combatState, SHOWING_METHOD))) {
            return 0;
        }
        int removed = 0;
        for (Object dialog : UiReflection.fieldValuesWithMethod(combatState, DIALOG_METHOD, 1)) {
            for (Object grid : UiReflection.fieldValuesWithMethod(dialog, GRID_REMOVE_METHOD, 1)) {
                removed += removeLargeHulls(grid, maxShipSize);
            }
        }
        return removed;
    }

    private static int removeLargeHulls(Object grid, int maxShipSize) throws Throwable {
        if (!(UiReflection.call(grid, GRID_MEMBERS_METHOD) instanceof List<?> members)) {
            return 0;
        }
        int removed = 0;
        for (Object listed : new ArrayList<>(members)) {
            if (listed instanceof FleetMemberAPI member && ExcavationBattlePlugin.holdsAbove(member, maxShipSize)) {
                UiReflection.call(grid, GRID_REMOVE_METHOD, member);
                removed++;
            }
        }
        return removed;
    }
}
