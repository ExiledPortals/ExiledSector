package exiledsector.effects;

import com.fs.starfarer.api.EveryFrameScript;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import exiledsector.PlayerFleet;
import exiledsector.skills.skilleffect.TickTimer;
import org.lwjgl.util.vector.Vector2f;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

public class NpcFleetSweepScript implements EveryFrameScript {

    static final float CHECK_INTERVAL_SECONDS = 1f;
    static final float SWEEP_RANGE = 4000f;
    static final long GENERATION_BUDGET_NANOS = 2_000_000L;
    static final long BUDGET_REFILL_NANOS = 16_666_667L;
    static final long MIN_BALANCE_TO_START_NANOS = GENERATION_BUDGET_NANOS / 4;
    static final long MAX_DEBT_NANOS = BUDGET_REFILL_NANOS;

    private final TickTimer checkTimer = TickTimer.dueOnFirstAdvance(CHECK_INTERVAL_SECONDS);
    private final SweptFleetMemberships sweptMemberships = new SweptFleetMemberships();
    private final Map<CampaignFleetAPI, NpcFleetLeveller.FleetLevelling> queuedFleets = new LinkedHashMap<>();
    private final GenerationBudget generationBudget;

    public NpcFleetSweepScript() {
        this(System::nanoTime);
    }

    NpcFleetSweepScript(LongSupplier nanoClock) {
        this.generationBudget = new GenerationBudget(nanoClock);
    }

    @Override
    public boolean isDone() {
        return false;
    }

    @Override
    public boolean runWhilePaused() {
        return true;
    }

    @Override
    public void advance(float amount) {
        if (checkTimer.advance(amount)) {
            queueAround(PlayerFleet.orNull());
        }
        levelQueuedFleets();
    }

    void queueAround(CampaignFleetAPI playerFleet) {
        forEachFleetAround(playerFleet, SWEEP_RANGE, this::queueIfMembershipChanged);
    }

    private void queueIfMembershipChanged(CampaignFleetAPI nearbyFleet) {
        if (!NpcFleetLeveller.appliesTo(nearbyFleet)) {
            sweptMemberships.forget(nearbyFleet);
            queuedFleets.remove(nearbyFleet);
            return;
        }
        if (sweptMemberships.changedSinceRemembered(nearbyFleet)) {
            queuedFleets.computeIfAbsent(nearbyFleet, NpcFleetLeveller.FleetLevelling::new);
        }
    }

    private void levelQueuedFleets() {
        if (queuedFleets.isEmpty()) return;
        generationBudget.startSpending();
        try {
            levelQueuedFleetsWithinBudget();
        } finally {
            generationBudget.stopSpending();
        }
    }

    private void levelQueuedFleetsWithinBudget() {
        Iterator<Map.Entry<CampaignFleetAPI, NpcFleetLeveller.FleetLevelling>> queued = queuedFleets.entrySet().iterator();
        while (queued.hasNext()) {
            Map.Entry<CampaignFleetAPI, NpcFleetLeveller.FleetLevelling> queuedEntry = queued.next();
            CampaignFleetAPI queuedFleet = queuedEntry.getKey();
            if (!NpcFleetLeveller.appliesTo(queuedFleet)) {
                sweptMemberships.forget(queuedFleet);
                queued.remove();
            } else if (queuedEntry.getValue().levelMembers(generationBudget::allowsGeneration)) {
                sweptMemberships.remember(queuedFleet);
                queued.remove();
            } else {
                return;
            }
        }
    }

    private static void forEachFleetAround(CampaignFleetAPI playerFleet, float sweepRange, Consumer<CampaignFleetAPI> fleetAction) {
        if (playerFleet == null) return;
        LocationAPI location = playerFleet.getContainingLocation();
        if (location == null) return;

        Vector2f origin = playerFleet.getLocation();
        for (CampaignFleetAPI nearbyFleet : location.getFleets()) {
            if (nearbyFleet == playerFleet) {
                continue;
            }
            if (isWithin(origin, nearbyFleet.getLocation(), sweepRange)) {
                fleetAction.accept(nearbyFleet);
            }
        }
    }

    private static boolean isWithin(Vector2f origin, Vector2f fleetLocation, float range) {
        if (origin == null || fleetLocation == null) return false;
        float dx = fleetLocation.x - origin.x;
        float dy = fleetLocation.y - origin.y;
        return dx * dx + dy * dy <= range * range;
    }

    static final class GenerationBudget {

        private final LongSupplier nanoClock;
        private long balanceNanos = GENERATION_BUDGET_NANOS;
        private long refilledAtNanos;
        private boolean refilledOnce;
        private long spendingStartNanos;
        private boolean askedThisCall;
        private boolean generatedThisCall;

        GenerationBudget(LongSupplier nanoClock) {
            this.nanoClock = nanoClock;
        }

        void startSpending() {
            long nowNanos = nanoClock.getAsLong();
            if (refilledOnce) {
                long elapsedNanos = Math.min(Math.max(0L, nowNanos - refilledAtNanos), BUDGET_REFILL_NANOS);
                balanceNanos = Math.min(GENERATION_BUDGET_NANOS, balanceNanos + elapsedNanos * GENERATION_BUDGET_NANOS / BUDGET_REFILL_NANOS);
            }
            refilledOnce = true;
            refilledAtNanos = nowNanos;
            spendingStartNanos = nowNanos;
            askedThisCall = false;
            generatedThisCall = false;
        }

        boolean allowsGeneration() {
            if (!askedThisCall) {
                askedThisCall = true;
                generatedThisCall = balanceNanos >= MIN_BALANCE_TO_START_NANOS;
                return generatedThisCall;
            }
            return generatedThisCall && nanoClock.getAsLong() - spendingStartNanos < balanceNanos;
        }

        void stopSpending() {
            if (generatedThisCall) {
                long spentNanos = Math.max(0L, nanoClock.getAsLong() - spendingStartNanos);
                balanceNanos = Math.max(-MAX_DEBT_NANOS, balanceNanos - spentNanos);
            }
        }
    }
}
