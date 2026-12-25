package exiledsector.skills.skilleffect.onhit;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.skills.skilleffect.SkillEffectSupport;
import exiledsector.skills.skilleffect.TimedGrantListener;

import java.util.List;
import java.util.function.Function;

public final class TimedTargetDebuff extends TimedGrantListener<TimedTargetDebuff.Hit> {

    @FunctionalInterface
    public interface MultFor {
        float of(float percent);
    }

    public record Spec(String modId, float seconds, Function<MutableShipStatsAPI, MutableStat> stat, MultFor multFor) {
    }

    record Hit(Spec spec, float percent) {
    }

    TimedTargetDebuff(ShipAPI debuffedShip) {
        super(debuffedShip);
    }

    public static void refresh(ShipAPI target, Spec spec, float percent) {
        SkillEffectSupport.ensureListener(target, TimedTargetDebuff.class, TimedTargetDebuff::new).refresh(spec, percent);
    }

    private void refresh(Spec spec, float percent) {
        List<Hit> hits = grants();
        Hit samePercent = null;
        boolean strongerLive = false;
        for (int index = hits.size() - 1; index >= 0; index--) {
            Hit hit = hits.get(index);
            if (hit.spec() != spec) {
                continue;
            }
            if (hit.percent() > percent) {
                strongerLive = true;
            } else if (hit.percent() == percent && samePercent == null) {
                samePercent = hit;
            } else {
                revoke(hit);
            }
        }
        if (samePercent != null) {
            renew(samePercent, spec.seconds());
            return;
        }
        grant(new Hit(spec, percent), spec.seconds());
        if (!strongerLive) {
            spec.stat().apply(grantedShip.getMutableStats()).modifyMult(spec.modId(), spec.multFor().of(percent));
        }
    }

    @Override
    protected void expired(Hit expiredHit) {
        Spec spec = expiredHit.spec();
        Hit strongest = null;
        List<Hit> hits = grants();
        for (int index = 0; index < hits.size(); index++) {
            Hit hit = hits.get(index);
            if (hit.spec() == spec && (strongest == null || hit.percent() > strongest.percent())) {
                strongest = hit;
            }
        }
        MutableStat stat = spec.stat().apply(grantedShip.getMutableStats());
        if (strongest == null) {
            stat.unmodify(spec.modId());
        } else if (strongest.percent() < expiredHit.percent()) {
            stat.modifyMult(spec.modId(), spec.multFor().of(strongest.percent()));
        }
    }
}
