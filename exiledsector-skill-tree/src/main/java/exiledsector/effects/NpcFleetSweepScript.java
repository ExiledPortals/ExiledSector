package exiledsector.effects;

import com.fs.starfarer.api.EveryFrameScript;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import exiledsector.PlayerFleet;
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

    private float timeSinceLastCheck = CHECK_INTERVAL_SECONDS;
    private final SweptFleetMemberships sweptMemberships = new SweptFleetMemberships();
    private final Map<CampaignFleetAPI, NpcFleetLeveller.FleetLevelling> queuedFleets = new LinkedHashMap<>();
    private final LongSupplier nanoClock;

    public NpcFleetSweepScript() {
        this(System::nanoTime);
    }

    NpcFleetSweepScript(LongSupplier nanoClock) {
        this.nanoClock = nanoClock;
    }

    @Override
    public boolean isDone() {
        return false;
    }

    @Override
    public boolean runWhilePaused() {
        return false;
    }

    @Override
    public void advance(float amount) {
        timeSinceLastCheck += amount;
        if (timeSinceLastCheck >= CHECK_INTERVAL_SECONDS) {
            timeSinceLastCheck = 0f;
            forEachFleetAround(PlayerFleet.orNull(), SWEEP_RANGE, this::queueIfMembershipChanged);
        }
        levelQueuedFleets();
    }

    static void sweepAround(CampaignFleetAPI playerFleet, float sweepRange) {
        forEachFleetAround(playerFleet, sweepRange, NpcFleetLeveller::ensure);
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
        FrameBudget frameBudget = new FrameBudget(nanoClock);
        Iterator<Map.Entry<CampaignFleetAPI, NpcFleetLeveller.FleetLevelling>> queued = queuedFleets.entrySet().iterator();
        while (queued.hasNext()) {
            Map.Entry<CampaignFleetAPI, NpcFleetLeveller.FleetLevelling> queuedEntry = queued.next();
            CampaignFleetAPI queuedFleet = queuedEntry.getKey();
            if (!NpcFleetLeveller.appliesTo(queuedFleet)) {
                sweptMemberships.forget(queuedFleet);
                queued.remove();
            } else if (queuedEntry.getValue().levelMembers(frameBudget::allowsGeneration)) {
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

    private static final class FrameBudget {

        private final LongSupplier nanoClock;
        private final long frameStartNanos;
        private boolean generatedThisFrame;

        FrameBudget(LongSupplier nanoClock) {
            this.nanoClock = nanoClock;
            this.frameStartNanos = nanoClock.getAsLong();
        }

        boolean allowsGeneration() {
            if (generatedThisFrame && nanoClock.getAsLong() - frameStartNanos >= GENERATION_BUDGET_NANOS) {
                return false;
            }
            generatedThisFrame = true;
            return true;
        }
    }
}
