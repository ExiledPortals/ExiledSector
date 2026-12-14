package exiledsector.skills.npc.audit;

import exiledsector.skills.npc.weapon.NpcWeaponAxis;

import java.util.Comparator;
import java.util.List;
import java.util.Random;

final class NpcDamageCoverageCheck implements NpcAuditCheck {

    static final String ID = "damage_coverage";
    static final float MIN_SHIELD_PRESSURE = 0.35f;
    static final float MIN_ARMOUR_CRACKING = 0.35f;

    record Coverage(float shieldPressure, float armourCracking) {

        static final Coverage NONE = new Coverage(MIN_SHIELD_PRESSURE, MIN_ARMOUR_CRACKING);

        float shieldShortfall() {
            return Math.max(0f, MIN_SHIELD_PRESSURE - shieldPressure);
        }

        float armourShortfall() {
            return Math.max(0f, MIN_ARMOUR_CRACKING - armourCracking);
        }

        NpcWeaponAxis weakestAxis() {
            return shieldShortfall() >= armourShortfall() ? NpcWeaponAxis.SHIELD_PRESSURE : NpcWeaponAxis.ARMOUR_CRACKING;
        }
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public float shortfall(NpcAuditedFleet fleet) {
        Coverage coverage = coverageOf(fleet);
        return coverage.shieldShortfall() + coverage.armourShortfall();
    }

    @Override
    public List<NpcAuditRepair> repairsFor(NpcAuditedFleet fleet, Random random) {
        NpcWeaponAxis missingAxis = coverageOf(fleet).weakestAxis();
        return fleet.armedShips().stream()
                .filter(NpcAuditShip::repairable)
                .sorted(Comparator.comparingDouble((NpcAuditShip ship) -> -room(ship, missingAxis)).thenComparing(NpcAuditShip::memberId))
                .map(ship -> NpcAuditRepair.weapons(ship.memberId(), ID))
                .toList();
    }

    static Coverage coverageOf(NpcAuditedFleet fleet) {
        float mountWeight = 0f;
        float shieldPressure = 0f;
        float armourCracking = 0f;
        for (NpcAuditShip ship : fleet.armedShips()) {
            mountWeight += ship.armament().damageMountWeight();
            shieldPressure += ship.armament().weightedScore(NpcWeaponAxis.SHIELD_PRESSURE);
            armourCracking += ship.armament().weightedScore(NpcWeaponAxis.ARMOUR_CRACKING);
        }
        return mountWeight <= 0f ? Coverage.NONE : new Coverage(shieldPressure / mountWeight, armourCracking / mountWeight);
    }

    private static float room(NpcAuditShip ship, NpcWeaponAxis axis) {
        return ship.armament().damageMountWeight() * (1f - ship.armament().share(axis));
    }
}
