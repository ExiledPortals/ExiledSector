package exiledsector.combat;

import com.fs.starfarer.api.combat.ShipAPI;

import java.util.IdentityHashMap;
import java.util.Map;

public final class HitMarks {

    public static final float RESET_AFTER_SECONDS = 2f;
    private static final int PRUNE_ABOVE_MARKS = 16;

    private final Map<ShipAPI, Mark> marksByTarget = new IdentityHashMap<>();

    public float hit(ShipAPI target, float addedPercent, float maxPercent, float nowSeconds) {
        Mark mark = marksByTarget.computeIfAbsent(target, ignored -> new Mark());
        if (nowSeconds - mark.lastHitSeconds > RESET_AFTER_SECONDS) {
            mark.percent = 0f;
        }
        float appliedPercent = mark.percent;
        mark.percent = Math.min(maxPercent, mark.percent + addedPercent);
        mark.lastHitSeconds = nowSeconds;
        if (marksByTarget.size() > PRUNE_ABOVE_MARKS) {
            marksByTarget.values().removeIf(other -> nowSeconds - other.lastHitSeconds > RESET_AFTER_SECONDS);
        }
        return appliedPercent;
    }

    private static final class Mark {
        private float percent;
        private float lastHitSeconds = Float.NEGATIVE_INFINITY;
    }
}
