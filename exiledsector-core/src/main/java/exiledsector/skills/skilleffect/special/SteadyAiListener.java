package exiledsector.skills.skilleffect.special;

import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.combat.ShipAIConfig;
import com.fs.starfarer.api.combat.ShipAIPlugin;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import com.fs.starfarer.api.impl.campaign.ids.Personalities;
import exiledsector.skills.skilleffect.ShipCombatListener;
import exiledsector.skills.skilleffect.TickTimer;

final class SteadyAiListener extends ShipCombatListener implements AdvanceableListener {

    static final String FLAG_KEY = "exiledSector_steadyAi";
    static final float CHECK_INTERVAL_SECONDS = 1f;

    private final TickTimer checkTimer = TickTimer.dueOnFirstAdvance(CHECK_INTERVAL_SECONDS);

    SteadyAiListener(ShipAPI ownerShip) {
        super(ownerShip);
    }

    @Override
    public void advance(float amount) {
        if (checkTimer.advance(amount) && isAiCore(ownerShip.getCaptain())) {
            makeSteady(ownerShip.getShipAI());
        }
    }

    static boolean isAiCore(PersonAPI captain) {
        return captain != null && captain.isAICore();
    }

    static boolean makeSteady(ShipAIPlugin shipAi) {
        ShipAIConfig config = shipAi == null ? null : shipAi.getConfig();
        if (config == null || config.personalityOverride != null) {
            return false;
        }
        config.personalityOverride = Personalities.STEADY;
        shipAi.forceCircumstanceEvaluation();
        return true;
    }
}
