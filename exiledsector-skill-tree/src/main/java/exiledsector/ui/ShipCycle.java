package exiledsector.ui;

import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.ModSettings;
import exiledsector.ui.refit.RefitFleetList;
import org.lwjgl.input.Keyboard;

import java.util.List;
import java.util.function.IntPredicate;
import java.util.function.Predicate;

final class ShipCycle {

    static final String PREVIOUS_KEYBIND_FIELD_ID = "exiledSector_previousShipKey";
    static final String NEXT_KEYBIND_FIELD_ID = "exiledSector_nextShipKey";
    static final String NEXT_UNUSED_KEYBIND_FIELD_ID = "exiledSector_nextShipWithUnusedPointsKey";
    static final int DEFAULT_PREVIOUS_KEY = Keyboard.KEY_Q;
    static final int DEFAULT_NEXT_KEY = Keyboard.KEY_E;
    static final int DEFAULT_NEXT_UNUSED_KEY = Keyboard.KEY_X;

    enum Action {
        PREVIOUS(-1, false), NEXT(1, false), NEXT_WITH_UNUSED_POINTS(1, true);

        final int step;
        final boolean needsUnusedPoints;

        Action(int step, boolean needsUnusedPoints) {
            this.step = step;
            this.needsUnusedPoints = needsUnusedPoints;
        }
    }

    private ShipCycle() {
    }

    static Action actionFor(int key) {
        if (key == Keyboard.KEY_NONE) {
            return null;
        }
        if (key == ModSettings.intOr(PREVIOUS_KEYBIND_FIELD_ID, DEFAULT_PREVIOUS_KEY)) {
            return Action.PREVIOUS;
        }
        if (key == ModSettings.intOr(NEXT_KEYBIND_FIELD_ID, DEFAULT_NEXT_KEY)) {
            return Action.NEXT;
        }
        if (key == ModSettings.intOr(NEXT_UNUSED_KEYBIND_FIELD_ID, DEFAULT_NEXT_UNUSED_KEY)) {
            return Action.NEXT_WITH_UNUSED_POINTS;
        }
        return null;
    }

    static FleetMemberAPI target(RefitFleetList.Roster roster, Action action, Predicate<FleetMemberAPI> treeOpen,
                                 Predicate<FleetMemberAPI> hasUnusedPoints) {
        List<FleetMemberAPI> members = roster.members();
        int index = targetIndex(members.size(), roster.selectedIndex(), action.step, candidate -> {
            FleetMemberAPI member = members.get(candidate);
            return treeOpen.test(member) && (!action.needsUnusedPoints || hasUnusedPoints.test(member));
        });
        return index < 0 ? null : members.get(index);
    }

    static int targetIndex(int shipCount, int fromIndex, int step, IntPredicate wanted) {
        if (shipCount <= 0) {
            return -1;
        }
        int start = fromIndex >= 0 ? fromIndex : step > 0 ? -1 : shipCount;
        for (int offset = 1; offset <= shipCount; offset++) {
            int index = Math.floorMod(start + step * offset, shipCount);
            if (index != fromIndex && wanted.test(index)) {
                return index;
            }
        }
        return -1;
    }
}
