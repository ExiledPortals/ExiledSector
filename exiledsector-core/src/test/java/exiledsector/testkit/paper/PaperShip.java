package exiledsector.testkit.paper;

import java.util.List;

public record PaperShip(String name, String hullId, PaperHullSize size, float deploymentPoints, Structure structure, Taken taken, Dealt dealt,
                        Flux flux, Shield shield, Phase phase, Mobility mobility, List<PaperWeapon> weapons, List<PaperWing> wings) {

    public record ArmourShape(float spriteWidth, float spriteHeight, float centerX, float centerY) {
    }

    public record Structure(float hitpoints, float armourRating, ArmourShape armourShape, PaperBonus effectiveArmour, float minArmourFraction,
                            float maxArmourReduction) {
    }

    public record SourceTaken(float beam, float missile, float projectile, float kinetic, float highExplosive, float fragmentation, float energy) {

        public static final SourceTaken NONE = new SourceTaken(1f, 1f, 1f, 1f, 1f, 1f, 1f);

        public float mult(PaperDamageType type, boolean beamHit, boolean missileHit) {
            float sourceMult = beamHit ? beam : missileHit ? missile : projectile;
            float typeMult = switch (type) {
                case KINETIC -> kinetic;
                case HIGH_EXPLOSIVE -> highExplosive;
                case FRAGMENTATION -> fragmentation;
                case ENERGY -> energy;
                case OTHER -> 1f;
            };
            return sourceMult * typeMult;
        }
    }

    public record Taken(float shieldDamage, float armourDamage, float kineticArmourDamage, float hullDamage, SourceTaken hullPath,
                        SourceTaken shieldPath) {

        public static final Taken NONE = new Taken(1f, 1f, 1f, 1f, SourceTaken.NONE, SourceTaken.NONE);
    }

    public record Dealt(float toFighters, float toFrigates, float toDestroyers, float toCruisers, float toCapitals, float toMissiles,
                        float toShields, float toHull, PaperBonus hitStrength, boolean beamsHardFlux) {

        public static final Dealt NONE = new Dealt(1f, 1f, 1f, 1f, 1f, 1f, 1f, 1f, PaperBonus.NONE, false);

        public float toSize(PaperHullSize size) {
            return switch (size) {
                case FIGHTER -> toFighters;
                case FRIGATE -> toFrigates;
                case DESTROYER -> toDestroyers;
                case CRUISER -> toCruisers;
                case CAPITAL_SHIP -> toCapitals;
            };
        }
    }

    public record Flux(float capacity, float dissipation, float hardDissipationWithShield, float ventRateMult, PaperBonus overloadTime) {
    }

    public record Shield(boolean omni, float arc, float fluxPerDamage, float upkeepPerSecond, float softFluxConversion) {
    }

    public record Mobility(float speed, float zeroFluxBoost, float zeroFluxLevel) {
    }

    public record Phase(float activationCost, float upkeepPerSecond, float cooldownSeconds, float timeMult) {
    }

    public boolean fighter() {
        return size == PaperHullSize.FIGHTER;
    }

    public float nominalDps() {
        float dps = 0f;
        for (PaperWeapon weapon : weapons) {
            dps += weapon.nominalDps();
        }
        return dps;
    }

    public PaperShip renamed(String newName) {
        return new PaperShip(newName, hullId, size, deploymentPoints, structure, taken, dealt, flux, shield, phase, mobility, weapons, wings);
    }
}
