package exiledsector.skills.skilleffect.flux;

import com.fs.starfarer.api.combat.BeamAPI;
import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import com.fs.starfarer.api.combat.listeners.DamageTakenModifier;
import exiledsector.skills.skilleffect.ShipCombatListener;
import org.lwjgl.util.vector.Vector2f;

final class BeamGlareListener extends ShipCombatListener implements DamageTakenModifier, AdvanceableListener {

    static final String DISSIPATION_PERCENT_KEY = "exiledSector_beamGlareDissipationPercent";
    static final float LINGER_SECONDS = 0.25f;
    private static final String MOD_ID = "exiledSector_beamGlare";

    private float secondsSinceBeamHit = Float.POSITIVE_INFINITY;
    private float appliedPercent;

    BeamGlareListener(ShipAPI ownerShip) {
        super(ownerShip);
    }

    boolean beamHitRecently() {
        return secondsSinceBeamHit <= LINGER_SECONDS;
    }

    @Override
    public String modifyDamageTaken(Object param, CombatEntityAPI target, DamageAPI damage, Vector2f point, boolean shieldHit) {
        if (target == ownerShip && param instanceof BeamAPI beam && beam.getSource() != null && beam.getSource().getOwner() != ownerShip.getOwner()) {
            secondsSinceBeamHit = 0f;
        }
        return null;
    }

    @Override
    public void advance(float amount) {
        secondsSinceBeamHit += amount;
        float percent = beamHitRecently() && ownerIsAliveNotHulk() ? magnitude(DISSIPATION_PERCENT_KEY) : 0f;
        if (percent == appliedPercent) {
            return;
        }
        appliedPercent = percent;
        if (percent > 0f) {
            ownerShip.getMutableStats().getFluxDissipation().modifyPercent(MOD_ID, percent);
        } else {
            ownerShip.getMutableStats().getFluxDissipation().unmodify(MOD_ID);
        }
    }
}
