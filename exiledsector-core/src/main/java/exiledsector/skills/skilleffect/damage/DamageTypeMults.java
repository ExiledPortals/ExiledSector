package exiledsector.skills.skilleffect.damage;

import com.fs.starfarer.api.combat.DamageType;

public final class DamageTypeMults {

    public record Mults(float shield, float armor, float hull) {
    }

    private static Mults carrierBeforeBlend;

    private DamageTypeMults() {
    }

    public static Mults current(DamageType type) {
        return new Mults(type.getShieldMult(), type.getArmorMult(), type.getHullMult());
    }

    public static void set(DamageType type, Mults mults) {
        type.setShieldMult(mults.shield());
        type.setArmorMult(mults.armor());
        type.setHullMult(mults.hull());
    }

    public static Mults unblended(DamageType type) {
        return type == MixedHitBlender.CARRIER && carrierBeforeBlend != null ? carrierBeforeBlend : current(type);
    }

    static boolean carrierBlended() {
        return carrierBeforeBlend != null;
    }

    static void blendCarrier(Mults blend) {
        if (carrierBeforeBlend == null) {
            carrierBeforeBlend = current(MixedHitBlender.CARRIER);
        }
        set(MixedHitBlender.CARRIER, blend);
    }

    public static void releaseCarrier() {
        if (carrierBeforeBlend != null) {
            set(MixedHitBlender.CARRIER, carrierBeforeBlend);
            carrierBeforeBlend = null;
        }
    }
}
