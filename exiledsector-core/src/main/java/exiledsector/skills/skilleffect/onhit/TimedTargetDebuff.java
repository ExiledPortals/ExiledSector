package exiledsector.skills.skilleffect.onhit;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.skills.skilleffect.SkillEffectSupport;
import exiledsector.skills.skilleffect.TimedGrantListener;

import java.util.List;
import java.util.function.Function;

public final class TimedTargetDebuff extends TimedGrantListener<TimedTargetDebuff.Active> {

    @FunctionalInterface
    public interface MultFor {
        float of(float percent);
    }

    public record Spec(String modId, float seconds, Function<MutableShipStatsAPI, MutableStat> stat, MultFor multFor) {
    }

    static final class Active {
        private final Spec spec;
        private float strongestPercent;

        private Active(Spec spec) {
            this.spec = spec;
        }
    }

    TimedTargetDebuff(ShipAPI debuffedShip) {
        super(debuffedShip);
    }

    public static void refresh(ShipAPI target, Spec spec, float percent) {
        SkillEffectSupport.ensureListener(target, TimedTargetDebuff.class, TimedTargetDebuff::new).refresh(spec, percent);
    }

    private void refresh(Spec spec, float percent) {
        Active debuff = activeFor(spec);
        if (debuff == null) {
            debuff = new Active(spec);
            grant(debuff, spec.seconds());
        } else {
            renew(debuff, spec.seconds());
        }
        if (percent > debuff.strongestPercent) {
            debuff.strongestPercent = percent;
            spec.stat().apply(grantedShip.getMutableStats()).modifyMult(spec.modId(), spec.multFor().of(percent));
        }
    }

    private Active activeFor(Spec spec) {
        List<Active> active = grants();
        for (int index = 0; index < active.size(); index++) {
            if (active.get(index).spec == spec) {
                return active.get(index);
            }
        }
        return null;
    }

    @Override
    protected void expired(Active debuff) {
        debuff.spec.stat().apply(grantedShip.getMutableStats()).unmodify(debuff.spec.modId());
    }
}
