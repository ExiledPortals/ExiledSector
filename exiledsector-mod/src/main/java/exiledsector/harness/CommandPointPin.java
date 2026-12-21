package exiledsector.harness;

import com.fs.starfarer.api.combat.MutableStat;

final class CommandPointPin {

    static final String SOURCE = "exiledSector_harnessBattle";
    private static final float TRIAL_FLAT = 1f;

    private final MutableStat commandPoints;

    private CommandPointPin(MutableStat commandPoints) {
        this.commandPoints = commandPoints;
    }

    static CommandPointPin pin(MutableStat commandPoints, float pinnedValue) {
        commandPoints.unmodify(SOURCE);
        float unpinnedValue = commandPoints.getModifiedValue();
        commandPoints.modifyFlat(SOURCE, TRIAL_FLAT);
        float valuePerFlatPoint = (commandPoints.getModifiedValue() - unpinnedValue) / TRIAL_FLAT;
        if (valuePerFlatPoint == 0f) {
            commandPoints.unmodify(SOURCE);
        } else {
            commandPoints.modifyFlat(SOURCE, (pinnedValue - unpinnedValue) / valuePerFlatPoint);
        }
        return new CommandPointPin(commandPoints);
    }

    void release() {
        commandPoints.unmodify(SOURCE);
    }
}
