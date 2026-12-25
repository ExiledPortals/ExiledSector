package exiledsector.skills.skilleffect.onhit;

import exiledsector.skills.skilleffect.damage.DamageMixPreview;
import exiledsector.skills.skilleffect.damage.WeaponMixContext;
import exiledsector.skills.skilleffect.damage.WeaponMixSource;

public enum BeamHardFluxPreview implements WeaponMixSource {

    INSTANCE;

    @Override
    public void contribute(WeaponMixContext context, DamageMixPreview mix) {
        if (context.spec().isBeam()) {
            mix.addBeamHardFlux(context.magnitude(BeamHardFluxListener.HARD_FLUX_PERCENT_KEY));
        }
    }
}
