package exiledsector.skills.skilleffect;

import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;

import java.util.AbstractList;
import java.util.ArrayList;
import java.util.List;

public abstract class TimedGrantListener<G> implements AdvanceableListener {

    private static final class TimedGrant<G> {
        private final G grant;
        private float remainingSeconds;

        private TimedGrant(G grant, float remainingSeconds) {
            this.grant = grant;
            this.remainingSeconds = remainingSeconds;
        }
    }

    protected final ShipAPI grantedShip;
    private final List<TimedGrant<G>> timedGrants = new ArrayList<>(2);
    private final List<G> grantsView = new AbstractList<>() {
        @Override
        public G get(int index) {
            return timedGrants.get(index).grant;
        }

        @Override
        public int size() {
            return timedGrants.size();
        }
    };

    protected TimedGrantListener(ShipAPI grantedShip) {
        this.grantedShip = grantedShip;
    }

    protected final List<G> grants() {
        return grantsView;
    }

    protected final void grant(G grant, float seconds) {
        timedGrants.add(new TimedGrant<>(grant, seconds));
        grantsChanged();
    }

    protected final void renew(G grant, float seconds) {
        for (int index = 0; index < timedGrants.size(); index++) {
            TimedGrant<G> timed = timedGrants.get(index);
            if (timed.grant == grant) {
                timed.remainingSeconds = seconds;
                return;
            }
        }
    }

    protected final void revoke(G grant) {
        for (int index = 0; index < timedGrants.size(); index++) {
            if (timedGrants.get(index).grant == grant) {
                timedGrants.remove(index);
                grantsChanged();
                return;
            }
        }
    }

    protected final void dropOldestGrant() {
        if (!timedGrants.isEmpty()) {
            timedGrants.remove(0);
        }
    }

    protected void grantsChanged() {
    }

    protected void expired(G grant) {
    }

    @Override
    public void advance(float amount) {
        boolean anyExpired = false;
        for (int index = timedGrants.size() - 1; index >= 0; index--) {
            TimedGrant<G> timed = timedGrants.get(index);
            timed.remainingSeconds -= amount;
            if (timed.remainingSeconds <= 0f) {
                timedGrants.remove(index);
                expired(timed.grant);
                anyExpired = true;
            }
        }
        if (anyExpired) {
            grantsChanged();
        }
        if (timedGrants.isEmpty()) {
            grantedShip.removeListener(this);
        }
    }
}
