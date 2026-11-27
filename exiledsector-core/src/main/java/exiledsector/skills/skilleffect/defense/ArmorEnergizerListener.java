package exiledsector.skills.skilleffect.defense;

import com.fs.starfarer.api.combat.BeamAPI;
import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShieldAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import com.fs.starfarer.api.combat.listeners.DamageTakenModifier;
import exiledsector.i18n.Translation;
import exiledsector.skills.HullSizeTable;
import exiledsector.skills.skilleffect.PlayerStatus;
import exiledsector.skills.skilleffect.ShipCombatListener;
import org.lwjgl.util.vector.Vector2f;

import java.awt.Color;

final class ArmorEnergizerListener extends ShipCombatListener implements AdvanceableListener, DamageTakenModifier {

    static final String ARMOR_FLAT_KEY = "exiledSector_armorEnergizerArmorFlat";
    static final String DAMAGE_TAKEN_PERCENT_KEY = "exiledSector_armorEnergizerDamageTakenPercent";
    static final HullSizeTable MAX_CHARGE = new HullSizeTable(100f, 1000f, 2500f, 5000f, 10000f, 10000f);
    static final float DECAY_PER_SECOND = 10f;
    static final float HIT_DRAIN_PERCENT = 70f;
    private static final String MOD_ID_PREFIX = "exiledSector_armorEnergizer_";
    private static final String STATUS_KEY = "exiledSector_armorEnergizer";
    private static final String STATUS_ICON = "graphics/icons/hullsys/high_energy_focus.png";
    private static final Color GLOW = new Color(195, 237, 246, 155);
    private static final float GLOW_INTENSITY = 0.3f;
    private static final int GLOW_COPIES = 10;
    private static final float GLOW_RANGE = 15f;

    private final PlayerStatus status = new PlayerStatus(STATUS_KEY, STATUS_ICON, "combat.armorEnergizer");
    private float charge;
    private float lastHardFlux = -1f;
    private int shownArmor = -1;
    private int shownDamageTakenPercent = -1;

    ArmorEnergizerListener(ShipAPI ownerShip) {
        super(ownerShip, MOD_ID_PREFIX);
    }

    float charge() {
        return charge;
    }

    @Override
    public void advance(float amount) {
        MutableShipStatsAPI stats = ownerShip.getMutableStats();
        if (!ownerIsAliveNotHulk()) {
            unapply(stats);
            return;
        }
        float maxCharge = MAX_CHARGE.of(ownerShip.getHullSize());
        gainCharge(maxCharge);
        if (amount > 0f && !ownerShip.isPhased() && !shieldIsOn()) {
            charge = Math.max(0f, charge - amount * DECAY_PER_SECOND);
        }
        float strength = maxCharge <= 0f ? 0f : (float) Math.sqrt(charge / maxCharge);
        if (strength <= 0f) {
            unapply(stats);
            return;
        }
        float armor = magnitude(ARMOR_FLAT_KEY) * strength;
        float damageTakenPercent = magnitude(DAMAGE_TAKEN_PERCENT_KEY) * strength;
        stats.getEffectiveArmorBonus().modifyFlat(modId, armor);
        stats.getHullDamageTakenMult().modifyPercent(modId, -damageTakenPercent);
        stats.getWeaponDamageTakenMult().modifyPercent(modId, -damageTakenPercent);
        stats.getEngineDamageTakenMult().modifyPercent(modId, -damageTakenPercent);
        ownerShip.setJitterUnder(ownerShip, GLOW, GLOW_INTENSITY * charge / maxCharge, GLOW_COPIES, GLOW_RANGE);
        showStatus(armor, damageTakenPercent);
    }

    private void gainCharge(float maxCharge) {
        float hardFlux = ownerShip.getFluxTracker().getHardFlux();
        if (lastHardFlux >= 0f && hardFlux > lastHardFlux) {
            charge = Math.min(maxCharge, charge + hardFlux - lastHardFlux);
        }
        lastHardFlux = hardFlux;
    }

    private boolean shieldIsOn() {
        ShieldAPI shield = ownerShip.getShield();
        return shield != null && shield.isOn();
    }

    private void unapply(MutableShipStatsAPI stats) {
        stats.getEffectiveArmorBonus().unmodify(modId);
        stats.getHullDamageTakenMult().unmodify(modId);
        stats.getWeaponDamageTakenMult().unmodify(modId);
        stats.getEngineDamageTakenMult().unmodify(modId);
    }

    private void showStatus(float armor, float damageTakenPercent) {
        int roundedArmor = Math.round(armor);
        int roundedDamageTakenPercent = Math.round(damageTakenPercent);
        if (roundedArmor != shownArmor || roundedDamageTakenPercent != shownDamageTakenPercent) {
            shownArmor = roundedArmor;
            shownDamageTakenPercent = roundedDamageTakenPercent;
            status.invalidate();
        }
        status.showIfPlayer(ownerShip, false, () -> Translation.msg("combat.armorEnergizer.active")
                .arg("armor", roundedArmor).arg("value", roundedDamageTakenPercent).text());
    }

    // java:S3516: the engine reads a null return as "leave the damage modifier unchanged"; hits drain the charge as a side effect instead
    @SuppressWarnings("java:S3516")
    @Override
    public String modifyDamageTaken(Object param, CombatEntityAPI target, DamageAPI damage, Vector2f point, boolean shieldHit) {
        if (shieldHit || target != ownerShip || charge <= 0f) {
            return null;
        }
        float hitDamage = damage.getDamage();
        if (param instanceof BeamAPI) {
            hitDamage *= damage.getDpsDuration();
        }
        if (hitDamage > 0f) {
            charge = Math.max(0f, charge - hitDamage * HIT_DRAIN_PERCENT / 100f);
        }
        return null;
    }
}
