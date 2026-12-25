package exiledsector.skills.unlock;

import exiledsector.ExiledSector;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.SkillType;
import org.apache.log4j.Logger;

import java.util.List;
import java.util.function.Predicate;

public final class SkillTypeUnlockStatus {

    private SkillTypeUnlockStatus() {
    }

    public static boolean isLocked(SkillType skillType, ShipSkillData shipData) {
        return isLocked(skillType.getUnlockConditions(), shipData);
    }

    public static boolean isLocked(List<UnlockCondition> conditions, ShipSkillData shipData) {
        if (conditions == null || conditions.isEmpty()) return false;

        for (UnlockCondition condition : conditions) {
            if (isSatisfied(condition, shipData)) return false;
        }
        return true;
    }

    public static Predicate<SkillType> lockedFor(ShipSkillData shipData) {
        return skillType -> isLocked(skillType, shipData);
    }

    public static boolean isHidden(SkillType skillType, ShipSkillData shipData) {
        return isLocked(skillType, shipData) && !HiddenNodeDisplayConfig.showHiddenNodesByDefault();
    }

    private static boolean isSatisfied(UnlockCondition condition, ShipSkillData shipData) {
        UnlockConditionType type = condition.getType();
        if (UnlockConditionOverrides.isDisabled(type)) return true;

        try {
            return type.isSatisfied(condition, shipData);
        } catch (RuntimeException e) {
            Logger.getLogger(SkillTypeUnlockStatus.class).error(ExiledSector.LOG_PREFIX + "Failed to check unlock condition " + condition
                    + (type.failsOpen() ? "; leaving it open" : "; leaving it locked"), e);
            return type.failsOpen();
        }
    }
}
