package exiledsector.items.weapon;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import exiledsector.LiveCombat;
import exiledsector.skills.skilleffect.ExpiringStacks;
import exiledsector.skills.skilleffect.SkillEffectSupport;

import java.util.List;
import java.util.function.Function;

final class SnareStacks implements AdvanceableListener {

    static final float STACK_PERCENT = 1f;
    static final float STACK_SECONDS = 2f;
    static final int MAX_STACKS = 10;
    private static final String MOD_ID = "exiledSector_unlockedSnareStacks";
    private static final List<Function<MutableShipStatsAPI, MutableStat>> SNARED_STATS = List.of(MutableShipStatsAPI::getMaxSpeed,
            MutableShipStatsAPI::getAcceleration, MutableShipStatsAPI::getDeceleration, MutableShipStatsAPI::getMaxTurnRate,
            MutableShipStatsAPI::getTurnAcceleration);

    private final ShipAPI snaredShip;
    private final ExpiringStacks stacks = new ExpiringStacks(MAX_STACKS, STACK_SECONDS);
    private int appliedStacks;

    SnareStacks(ShipAPI snaredShip) {
        this.snaredShip = snaredShip;
    }

    static void addTo(ShipAPI target) {
        SkillEffectSupport.ensureListener(target, SnareStacks.class, SnareStacks::new).add(LiveCombat.elapsedSeconds());
    }

    void add(float nowSeconds) {
        stacks.add(nowSeconds);
        applyStacks();
    }

    int stackCount() {
        return stacks.size();
    }

    static float speedMult(int stackCount) {
        return SkillEffectSupport.reductionMult(stackCount * STACK_PERCENT);
    }

    @Override
    public void advance(float amount) {
        stacks.dropExpired(LiveCombat.elapsedSeconds());
        applyStacks();
        if (stacks.size() == 0) {
            snaredShip.removeListener(this);
        }
    }

    private void applyStacks() {
        int stackCount = stacks.size();
        if (stackCount == appliedStacks) {
            return;
        }
        appliedStacks = stackCount;
        MutableShipStatsAPI stats = snaredShip.getMutableStats();
        for (Function<MutableShipStatsAPI, MutableStat> snaredStat : SNARED_STATS) {
            if (stackCount == 0) {
                snaredStat.apply(stats).unmodify(MOD_ID);
            } else {
                snaredStat.apply(stats).modifyMult(MOD_ID, speedMult(stackCount));
            }
        }
    }
}
