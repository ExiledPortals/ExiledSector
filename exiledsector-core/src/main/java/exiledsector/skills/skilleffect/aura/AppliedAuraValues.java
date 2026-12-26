package exiledsector.skills.skilleffect.aura;

import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.skills.skilleffect.StatMode;
import exiledsector.skills.skilleffect.StatTarget;

import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.function.Consumer;

final class AppliedAuraValues {

    interface Change {
        Change EXACT = (applied, wanted) -> Float.compare(applied, wanted) != 0;

        static Change beyond(float epsilon) {
            return (applied, wanted) -> Math.abs(applied - wanted) > epsilon;
        }

        boolean needsReapply(float applied, float wanted);
    }

    interface Apply {
        void apply(ShipAPI target, float value);
    }

    private final Map<ShipAPI, Float> appliedByTarget = new IdentityHashMap<>();
    private final Aura aura;
    private final Change change;

    AppliedAuraValues(Aura aura, Change change) {
        this.aura = aura;
        this.change = change;
    }

    void update(Map<ShipAPI, Float> wantedByTarget, StatTarget stat, StatMode mode, String modId) {
        update(wantedByTarget, target -> stat.remove(target.getMutableStats(), modId),
                (target, value) -> stat.apply(target.getMutableStats(), modId, mode, value));
    }

    void coverOnly(Map<ShipAPI, Float> strengthByCoveredTarget) {
        update(strengthByCoveredTarget, target -> {
        }, (target, value) -> {
        });
    }

    void update(Map<ShipAPI, Float> wantedByTarget, Consumer<ShipAPI> remove, Apply apply) {
        Iterator<Map.Entry<ShipAPI, Float>> applied = appliedByTarget.entrySet().iterator();
        while (applied.hasNext()) {
            ShipAPI previous = applied.next().getKey();
            if (!wantedByTarget.containsKey(previous)) {
                remove.accept(previous);
                AuraCoverage.uncover(previous, aura);
                applied.remove();
            }
        }
        wantedByTarget.forEach((target, wanted) -> {
            Float appliedValue = appliedByTarget.get(target);
            if (appliedValue == null) {
                AuraCoverage.cover(target, aura);
            }
            if (appliedValue == null || change.needsReapply(appliedValue, wanted)) {
                apply.apply(target, wanted);
                appliedByTarget.put(target, wanted);
            }
        });
    }
}
