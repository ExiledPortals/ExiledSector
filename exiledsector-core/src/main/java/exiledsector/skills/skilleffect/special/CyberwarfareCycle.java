package exiledsector.skills.skilleffect.special;

import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.i18n.Translation;
import exiledsector.skills.skilleffect.PlayerStatus;

final class CyberwarfareCycle {

    enum TargetState { NONE, INVALID, OUT_OF_RANGE }

    private static final String STATUS_ICON = "graphics/icons/hullsys/entropy_amplifier.png";
    private static final float BREACH_SECONDS = 3f;
    static final float MIN_COOLDOWN_SHARE = 0.1f;

    private final CyberwarfareAttack attack;
    private final PlayerStatus status;
    private float cooldownRemaining;
    private float secondsUntilTargetSearch;
    private int attacksDone;

    CyberwarfareCycle(CyberwarfareAttack attack, ShipAPI ship, float cooldownReducedPercent) {
        this.attack = attack;
        status = new PlayerStatus(attack.statusId(ship.getId()), STATUS_ICON, attack.titleKey());
        cooldownRemaining = cooldown(ship, cooldownReducedPercent) / 2f;
    }

    CyberwarfareAttack attack() {
        return attack;
    }

    float cooldown(ShipAPI ship, float cooldownReducedPercent) {
        float sotfMult = attack.usesSotfCyberwarfareStats() ? CyberwarfareTakeover.cooldownMult(ship) : 1f;
        float reducedShare = attack.intrusion() ? reducedCooldownShare(cooldownReducedPercent) : 1f;
        return attack.baseCooldownSeconds() * sotfMult * reducedShare;
    }

    static float reducedCooldownShare(float cooldownReducedPercent) {
        return Math.max(MIN_COOLDOWN_SHARE, 1f - cooldownReducedPercent / 100f);
    }

    float penetration(ShipAPI ship) {
        return attack.usesSotfCyberwarfareStats() ? CyberwarfareTakeover.penetrationMult(ship) : 1f;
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

    void restart(ShipAPI ship, float cooldownReducedPercent) {
        cooldownRemaining = cooldown(ship, cooldownReducedPercent);
        attacksDone++;
    }

    void tickTargetSearch(float seconds) {
        secondsUntilTargetSearch = Math.max(0f, secondsUntilTargetSearch - seconds);
    }

    boolean targetSearchDue() {
        return secondsUntilTargetSearch <= 0f;
    }

    void searchAgainIn(float seconds) {
        secondsUntilTargetSearch = seconds;
    }

    void makeReady() {
        cooldownRemaining = 0f;
    }

    float chargedShare(ShipAPI ship, float cooldownReducedPercent) {
        return 1f - cooldownRemaining / cooldown(ship, cooldownReducedPercent);
    }

    void showStatus(ShipAPI ship, TargetState targetState) {
        String statusName;
        int seconds = (int) cooldownRemaining;
        if (ready()) {
            statusName = switch (targetState) {
                case INVALID -> "invalidTarget";
                case OUT_OF_RANGE -> "targetOutOfRange";
                case NONE -> "selectTarget";
            };
        } else if (cooldownRemaining <= BREACH_SECONDS) {
            statusName = "breaching";
        } else {
            statusName = attacksDone == 0 ? "connecting" : "simulating";
        }
        String statusKey = attack.statusKey(statusName);
        status.showIfPlayer(ship, false, statusKey, seconds, () -> Translation.msg(statusKey).arg("seconds", seconds).text());
    }
}
