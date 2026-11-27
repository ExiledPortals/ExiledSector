package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.characters.MutableCharacterStatsAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import exiledsector.skills.HullSizeTable;
import exiledsector.skills.skilleffect.ShipCombatListener;

import java.util.ArrayList;
import java.util.List;

final class SuperconductingConduitsListener extends ShipCombatListener implements AdvanceableListener {

    static final String FIRE_RATE_PERCENT_KEY = "exiledSector_superconductingConduitsFireRatePercent";
    static final HullSizeTable FULL_BONUS_ORDNANCE_POINTS = new HullSizeTable(4f, 10f, 20f, 40f, 80f, 80f);
    static final float WEAKEST_BONUS_DIVISOR = 3f;

    private final List<WeaponAPI> boostedWeapons = new ArrayList<>();
    private float bonusShare = -1f;

    SuperconductingConduitsListener(ShipAPI ownerShip) {
        super(ownerShip);
    }

    static float bonusShare(float ordnancePoints, float fullBonusOrdnancePoints) {
        if (ordnancePoints <= fullBonusOrdnancePoints || fullBonusOrdnancePoints <= 0f) {
            return 1f;
        }
        return 1f / Math.min(WEAKEST_BONUS_DIVISOR, ordnancePoints / fullBonusOrdnancePoints);
    }

    @Override
    public void advance(float amount) {
        if (!ownerIsAliveNotHulk()) {
            return;
        }
        if (bonusShare < 0f) {
            collectWeapons();
        }
        float extraRate = bonusShare * magnitude(FIRE_RATE_PERCENT_KEY) / 100f;
        if (extraRate <= 0f) {
            return;
        }
        for (WeaponAPI weapon : boostedWeapons) {
            if (!SynergyWeapons.isSustainedBeam(weapon)) {
                SynergyWeapons.hastenCooldown(weapon, amount, extraRate);
            }
            SynergyWeapons.hastenReload(weapon, amount, extraRate);
        }
    }

    private void collectWeapons() {
        PersonAPI captain = ownerShip.getCaptain();
        MutableCharacterStatsAPI captainStats = captain == null ? null : captain.getStats();
        float ordnancePoints = 0f;
        for (WeaponAPI weapon : ownerShip.getAllWeapons()) {
            if (weapon.isDecorative() || !SynergyWeapons.isMissile(weapon) && !SynergyWeapons.isSynergy(weapon)) {
                continue;
            }
            boostedWeapons.add(weapon);
            if (weapon.getSpec() != null) {
                ordnancePoints += weapon.getSpec().getOrdnancePointCost(captainStats, ownerShip.getMutableStats());
            }
        }
        bonusShare = bonusShare(ordnancePoints, FULL_BONUS_ORDNANCE_POINTS.of(ownerShip.getHullSize()));
    }
}
