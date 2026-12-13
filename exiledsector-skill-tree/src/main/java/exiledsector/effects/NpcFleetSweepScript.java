package exiledsector.effects;

import com.fs.starfarer.api.EveryFrameScript;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken.VisibilityLevel;
import com.fs.starfarer.api.util.Misc;
import exiledsector.PlayerFleet;
import exiledsector.skills.npc.inflate.NpcInflaterAdoption;
import exiledsector.skills.skilleffect.TickTimer;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

public class NpcFleetSweepScript implements EveryFrameScript {

    static final float CHECK_INTERVAL_SECONDS = 1f;
    static final long GENERATION_BUDGET_NANOS = 1_000_000L;
    static final long BUDGET_REFILL_NANOS = 16_666_667L;
    static final long MIN_BALANCE_TO_START_NANOS = GENERATION_BUDGET_NANOS / 4;
    static final long MAX_DEBT_NANOS = BUDGET_REFILL_NANOS;
    static final float FITTING_RANGE = 1500f;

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
        forEachFleetSensedBy(playerFleet, this::queueIfMembershipChanged);
    }

    private void queueIfMembershipChanged(CampaignFleetAPI nearbyFleet) {
        if (!NpcFleetLeveller.appliesTo(nearbyFleet)) {
            sweptMemberships.forget(nearbyFleet);
            queuedFleets.remove(nearbyFleet);
            return;
        }
        NpcInflaterAdoption.adopt(nearbyFleet);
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
        CampaignFleetAPI playerFleet = PlayerFleet.orNull();
        Iterator<Map.Entry<CampaignFleetAPI, NpcFleetLeveller.FleetLevelling>> queued = queuedFleets.entrySet().iterator();
        while (queued.hasNext()) {
            Map.Entry<CampaignFleetAPI, NpcFleetLeveller.FleetLevelling> queuedEntry = queued.next();
            CampaignFleetAPI queuedFleet = queuedEntry.getKey();
            boolean waitsForFit = NpcFleetLeveller.appliesTo(queuedFleet) && NpcFleetLeveller.waitsForOurFit(queuedFleet);
            if (!NpcFleetLeveller.appliesTo(queuedFleet) || waitsForFit && !sharesLocation(queuedFleet, playerFleet)) {
                sweptMemberships.forget(queuedFleet);
                queued.remove();
            } else if (!waitsForFit || isDueForFitting(queuedFleet, playerFleet)) {
                if (!queuedEntry.getValue().levelMembers(generationBudget::allowsGeneration)) {
                    return;
                }
                sweptMemberships.remember(queuedFleet);
                queued.remove();
            }
        }
    }

    static boolean isDueForFitting(CampaignFleetAPI fleet, CampaignFleetAPI playerFleet) {
        return fleet.getBattle() != null || Misc.getDistance(fleet, playerFleet) <= FITTING_RANGE + fleet.getRadius() + playerFleet.getRadius();
    }

    private static boolean sharesLocation(CampaignFleetAPI fleet, CampaignFleetAPI playerFleet) {
        return playerFleet != null && fleet.getContainingLocation() == playerFleet.getContainingLocation();
    }

    private static void forEachFleetSensedBy(CampaignFleetAPI playerFleet, Consumer<CampaignFleetAPI> fleetAction) {
        if (playerFleet == null) return;
        LocationAPI location = playerFleet.getContainingLocation();
        if (location == null) return;

        for (CampaignFleetAPI nearbyFleet : location.getFleets()) {
            if (nearbyFleet != playerFleet && isSensedByPlayer(nearbyFleet)) {
                fleetAction.accept(nearbyFleet);
            }
        }
    }

    private static boolean isSensedByPlayer(CampaignFleetAPI fleet) {
        VisibilityLevel visibility = fleet.getVisibilityLevelToPlayerFleet();
        return visibility != null && visibility != VisibilityLevel.NONE;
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
