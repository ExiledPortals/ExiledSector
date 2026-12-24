package exiledsector.items.lpc;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import exiledsector.skills.skilleffect.fighter.WeaponRangeEngagementListener;

public final class WingSpecEdit {

    static final float MIN_ORDNANCE_POINT_COST = 1f;

    private final FighterWingSpecAPI spec;
    private final float baseRange;
    private float flatRange;
    private float rangePercent;
    private float carrierWeaponRangeSharePercent;

    WingSpecEdit(FighterWingSpecAPI spec) {
        this.spec = spec;
        this.baseRange = spec.getRange();
    }

    FighterWingSpecAPI spec() {
        return spec;
    }

    void addRange(float range) {
        flatRange += range;
    }

    void raiseRange(float percent) {
        rangePercent += percent;
    }

    void shareCarrierWeaponRange(float sharePercent) {
        carrierWeaponRangeSharePercent += sharePercent;
    }

    void shortenRefitTime(float percent) {
        spec.setRefitTime(spec.getRefitTime() * Math.max(0f, 1f - percent / 100f));
    }

    void lowerOrdnancePointCost(float points) {
        float baseCost = spec.getOpCost(null);
        spec.setOpCost(Math.min(baseCost, Math.max(MIN_ORDNANCE_POINT_COST, baseCost - points)));
    }

    void addFighters(float fighters) {
        spec.setNumFighters(spec.getNumFighters() + Math.round(fighters));
    }

    void raiseOrdnancePointCost(float points) {
        spec.setOpCost(spec.getOpCost(null) + points);
    }

    void giveShipSystem(String shipSystemId) {
        ShipVariantAPI fighter = spec.getVariant();
        if (PrivateFighters.isPrivate(fighter)) {
            fighter.getHullSpec().setShipSystemId(shipSystemId);
        }
    }

    WingRange range() {
        return new WingRange(baseRange + flatRange, rangePercent, carrierWeaponRangeSharePercent);
    }

    public record WingRange(float baseRange, float wingPercent, float carrierWeaponRangeSharePercent) {

        public static final WingRange NONE = new WingRange(0f, 0f, 0f);

        public boolean rescales() {
            return wingPercent != 0f || carrierWeaponRangeSharePercent != 0f;
        }

        public float rangeFor(MutableShipStatsAPI carrierStats) {
            if (carrierStats == null || !rescales()) {
                return baseRange;
            }
            float carrierPercent = carrierStats.getFighterWingRange().getPercentMod();
            float addedPercent = wingPercent + WeaponRangeEngagementListener.engagementRangePercent(carrierStats, carrierWeaponRangeSharePercent);
            float carrierScale = 100f + carrierPercent;
            if (carrierScale <= 0f) {
                return baseRange;
            }
            return Math.max(0f, baseRange * (carrierScale + addedPercent) / carrierScale);
        }
    }
}
