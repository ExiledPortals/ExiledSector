package exiledsector.skills.skilleffect.aura;

import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.skills.skilleffect.SkillEffectSupport;

final class DModAuraListener extends AuraSourceListener {

    static final String ARMOR_PERCENT_PER_DMOD_KEY = "exiledSector_dModArmorAuraPercent";
    static final String TOP_SPEED_PERCENT_PER_DMOD_KEY = "exiledSector_dModTopSpeedAuraPercent";

    private final int countedDMods;

    DModAuraListener(ShipAPI ownerShip) {
        super(ownerShip);
        countedDMods = SkillEffectSupport.countedDMods(ownerShip.getVariant());
        registerField();
    }

    @Override
    void registerField() {
        if (countedDMods > 0) {
            DModAuraField.register(this);
        }
    }

    @Override
    boolean auraActive() {
        return countedDMods > 0;
    }

    @Override
    float range() {
        return auraRange(DModAuraField.RANGE);
    }

    float armorDamageTakenReductionPercent() {
        return percentForEachDMod(ARMOR_PERCENT_PER_DMOD_KEY);
    }

    float topSpeedPercent() {
        return percentForEachDMod(TOP_SPEED_PERCENT_PER_DMOD_KEY);
    }

    private float percentForEachDMod(String percentPerDModKey) {
        return unlessRetreating(hullScaledStrength(percentPerDModKey) * countedDMods);
    }
}
