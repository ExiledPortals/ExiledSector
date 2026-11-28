package exiledsector.skills.skilleffect.special;

import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.i18n.Translation;
import exiledsector.skills.skilleffect.PlayerStatus;

final class IntrusionCycle {

    enum TargetState { NONE, INVALID, OUT_OF_RANGE }

    private static final String STATUS_ICON = "graphics/icons/hullsys/entropy_amplifier.png";
    private static final float BREACH_SECONDS = 3f;

    private final IntrusionProfile profile;
    private final boolean cyberwarfare;
    private final PlayerStatus status;
    private float cooldownRemaining;
    private int hacksDone;
    private String shownStatusKey;
    private int shownSeconds;

    private IntrusionCycle(IntrusionProfile profile, boolean cyberwarfare, String statusKey, String titleKey, ShipAPI ship) {
        this.profile = profile;
        this.cyberwarfare = cyberwarfare;
        status = new PlayerStatus(statusKey, STATUS_ICON, titleKey);
        cooldownRemaining = cooldown(ship) / 2f;
    }

    static IntrusionCycle intrusionArrays(ShipAPI ship) {
        return new IntrusionCycle(IntrusionProfile.INTRUSION_ARRAYS, false, "exiledSector_intrusionArrays_" + ship.getId(),
                "combat.intrusion.arraysTitle", ship);
    }

    static IntrusionCycle cyberwarfareProtocols(ShipAPI ship) {
        return new IntrusionCycle(IntrusionProfile.CYBERWARFARE_PROTOCOLS, true, "exiledSector_cyberwarfare_" + ship.getId(),
                "combat.intrusion.cyberwarfareTitle", ship);
    }

    IntrusionProfile profile() {
        return profile;
    }

    boolean cyberwarfare() {
        return cyberwarfare;
    }

    float cooldown(ShipAPI ship) {
        return IntrusionHack.COOLDOWN_SECONDS * (cyberwarfare ? CyberwarfareTakeover.cooldownMult(ship) : 1f);
    }

    float penetration(ShipAPI ship) {
        return cyberwarfare ? CyberwarfareTakeover.cooldownMult(ship) : 1f;
    }

    float cooldownRemaining() {
        return cooldownRemaining;
    }

    boolean ready() {
        return cooldownRemaining <= 0f;
    }

    void countDown(float seconds) {
        cooldownRemaining = Math.max(0f, cooldownRemaining - seconds);
    }

    void restart(ShipAPI ship) {
        cooldownRemaining = cooldown(ship);
        hacksDone++;
    }

    void makeReady() {
        cooldownRemaining = 0f;
    }

    float chargedShare(ShipAPI ship) {
        return 1f - cooldownRemaining / cooldown(ship);
    }

    void showStatus(CombatEngineAPI engine, TargetState targetState) {
        String statusKey;
        int seconds = (int) cooldownRemaining;
        if (ready()) {
            statusKey = switch (targetState) {
                case INVALID -> "combat.intrusion.invalidTarget";
                case OUT_OF_RANGE -> "combat.intrusion.targetOutOfRange";
                case NONE -> "combat.intrusion.selectTarget";
            };
        } else if (cooldownRemaining <= BREACH_SECONDS) {
            statusKey = "combat.intrusion.breaching";
        } else {
            statusKey = hacksDone == 0 ? "combat.intrusion.connecting" : "combat.intrusion.simulating";
        }
        if (!statusKey.equals(shownStatusKey) || seconds != shownSeconds) {
            shownStatusKey = statusKey;
            shownSeconds = seconds;
            String key = statusKey;
            status.setText(() -> Translation.msg(key).arg("seconds", seconds).text());
        }
        status.show(engine, false);
    }
}
