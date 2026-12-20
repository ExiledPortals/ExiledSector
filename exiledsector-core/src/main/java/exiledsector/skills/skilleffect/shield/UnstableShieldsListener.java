package exiledsector.skills.skilleffect.shield;

import com.fs.starfarer.api.combat.ShieldAPI;
import com.fs.starfarer.api.combat.ShipAIPlugin;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipCommand;
import com.fs.starfarer.api.combat.ShipwideAIFlags.AIFlags;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import exiledsector.LiveCombat;
import exiledsector.i18n.Translation;
import exiledsector.skills.skilleffect.PlayerStatus;
import exiledsector.skills.skilleffect.ShipCombatListener;
import exiledsector.skills.skilleffect.render.Fade;

import java.awt.Color;

final class UnstableShieldsListener extends ShipCombatListener implements AdvanceableListener {

    static final String DAMAGE_TAKEN_PERCENT_KEY = "exiledSector_unstableShieldDamageTakenPercent";
    static final String STEADY_FLAG_KEY = "exiledSector_unstableShieldSteady";
    static final float INSTABILITY_SWING_PERCENT = 60f;
    static final Timings UNSTEADY = new Timings(3f, 9f, 3f, 6f);
    static final Timings STEADY = new Timings(4f, 12f, 2f, 4f);
    private static final String MOD_ID_PREFIX = "exiledSector_unstableShields_";
    private static final String STATUS_ICON = "graphics/icons/hullsys/fortress_shield.png";
    private static final Color CHARGED_COLOR = new Color(153, 18, 213, 200);
    private static final Color UNSTABLE_COLOR = new Color(254, 30, 30, 200);

    record Timings(float holdSeconds, float destabiliseSeconds, float recoveryDelaySeconds, float recoverySeconds) {
    }

    private final PlayerStatus status;
    private float instability;
    private float lastLoweredAt;
    private float recoveryDelayLeft;
    private float appliedMult = Float.NaN;

    UnstableShieldsListener(ShipAPI ownerShip) {
        super(ownerShip, MOD_ID_PREFIX);
        status = new PlayerStatus(modId, STATUS_ICON, "combat.unstableShields");
    }

    @Override
    public void advance(float amount) {
        ShieldAPI shield = ownerShip.getShield();
        if (shield == null) {
            return;
        }
        if (!ownerIsAliveNotHulk()) {
            ownerShip.getMutableStats().getShieldAbsorptionMult().unmodify(modId);
            return;
        }
        Timings timings = magnitude(STEADY_FLAG_KEY) > 0f ? STEADY : UNSTEADY;
        float elapsedSeconds = LiveCombat.elapsedSeconds();
        updateInstability(shield, amount, elapsedSeconds, timings);
        float damageTakenMult = damageTakenMult(magnitude(DAMAGE_TAKEN_PERCENT_KEY), instability);
        if (damageTakenMult != appliedMult) {
            appliedMult = damageTakenMult;
            ownerShip.getMutableStats().getShieldAbsorptionMult().modifyMult(modId, damageTakenMult);
        }
        shield.setInnerColor(blend(CHARGED_COLOR, UNSTABLE_COLOR, instability));
        showStatus(damageTakenMult);
        cycleForAiPilot(shield, elapsedSeconds - lastLoweredAt > timings.holdSeconds());
    }

    static float damageTakenMult(float chargedPercent, float instability) {
        return Math.max(0f, 1f + (chargedPercent + INSTABILITY_SWING_PERCENT * instability) / 100f);
    }

    private void updateInstability(ShieldAPI shield, float amount, float elapsedSeconds, Timings timings) {
        if (shield.isOff()) {
            lastLoweredAt = elapsedSeconds;
            if (recoveryDelayLeft > 0f) {
                recoveryDelayLeft -= amount;
            } else {
                instability = Math.max(0f, instability - amount / timings.recoverySeconds());
            }
        }
        if (shield.isOn()) {
            if (elapsedSeconds - lastLoweredAt > timings.holdSeconds()) {
                instability = Math.min(1f, instability + amount / timings.destabiliseSeconds());
            }
            recoveryDelayLeft = timings.recoveryDelaySeconds();
        }
    }

    private void cycleForAiPilot(ShieldAPI shield, boolean holdExpired) {
        ShipAIPlugin pilot = ownerShip.getShipAI();
        if (pilot == null || pilot.getAIFlags().hasFlag(AIFlags.HAS_INCOMING_DAMAGE) || shield.isOn() && !holdExpired) {
            return;
        }
        if (shield.isOn()) {
            shield.toggleOff();
        }
        ownerShip.blockCommandForOneFrame(ShipCommand.TOGGLE_SHIELD_OR_PHASE_CLOAK);
    }

    private static Color blend(Color from, Color to, float share) {
        return new Color(mix(from.getRed(), to.getRed(), share), mix(from.getGreen(), to.getGreen(), share),
                mix(from.getBlue(), to.getBlue(), share), mix(from.getAlpha(), to.getAlpha(), share));
    }

    private static int mix(int from, int to, float share) {
        return Math.max(0, Math.min(255, Math.round(Fade.lerp(from, to, share))));
    }

    private void showStatus(float damageTakenMult) {
        float rounded = Math.round(damageTakenMult * 100f) / 100f;
        status.showIfPlayer(ownerShip, rounded > 1f, rounded, () -> Translation.msg("combat.unstableShields.status").arg("value", rounded).text());
    }
}
