package exiledsector.skills.npc.report;

import exiledsector.testkit.paper.PaperDamageType;
import exiledsector.testkit.paper.PaperShip;
import exiledsector.testkit.paper.PaperSideTally;
import exiledsector.testkit.paper.PaperWeapon;
import exiledsector.testkit.paper.PaperWeaponType;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public final class NpcRefitSense {

    public static final float BAND_TOLERANCE = 0.2f;
    public static final float BEAM_VOLLEY_SECONDS = 1f;
    private static final float FAVOURED_WEIGHT = 1f;
    private static final List<String> WEAPON_FOCUS_TAGS = List.of("ballistic", "energy", "missile", "beam", "kinetic", "high_explosive",
            "fragmentation", "point_defense");

    public record ShipSense(float sustainedShare, float fluxPerDissipation, float focusShare, float bandShare, float pointDefenseShare,
                            Map<PaperDamageType, Float> dpsByType, float sustainedDps, float volleyDamage, float firingSeconds) implements Serializable {
    }

    public static final class Tally implements Serializable {

        private final Mean sustainedShare = new Mean();
        private final Mean fluxPerDissipation = new Mean();
        private final Mean focusShare = new Mean();
        private final Mean bandShare = new Mean();
        private final Mean volleyDamage = new Mean();
        private final List<Float> firingSeconds = new ArrayList<>();
        private int ships;
        private int pointDefenseShips;
        private final Map<PaperDamageType, Float> dpsByType = new EnumMap<>(PaperDamageType.class);
        private final Map<PaperSideTally.Layer, Float> battleDamageByLayer = new EnumMap<>(PaperSideTally.Layer.class);

        public void add(ShipSense sense) {
            sustainedShare.add(sense.sustainedShare());
            fluxPerDissipation.add(sense.fluxPerDissipation());
            focusShare.add(sense.focusShare());
            bandShare.add(sense.bandShare());
            volleyDamage.add(sense.volleyDamage());
            if (Float.isFinite(sense.firingSeconds())) {
                firingSeconds.add(sense.firingSeconds());
            }
            ships++;
            if (sense.pointDefenseShare() > 0f) {
                pointDefenseShips++;
            }
            sense.dpsByType().forEach((type, dps) -> dpsByType.merge(type, dps, Float::sum));
        }

        public void addBattle(PaperSideTally side) {
            for (PaperSideTally.Layer layer : PaperSideTally.Layer.values()) {
                battleDamageByLayer.merge(layer, side.damage(layer), Float::sum);
            }
        }

        public float sustainedShare() {
            return sustainedShare.value();
        }

        public float fluxPerDissipation() {
            return fluxPerDissipation.value();
        }

        public float focusShare() {
            return focusShare.value();
        }

        public int focusedShips() {
            return focusShare.count;
        }

        public float bandShare() {
            return bandShare.value();
        }

        public float volleyDamage() {
            return volleyDamage.value();
        }

        public int outrunShips() {
            return firingSeconds.size();
        }

        public float medianFiringSeconds() {
            if (firingSeconds.isEmpty()) {
                return Float.NaN;
            }
            List<Float> sorted = new ArrayList<>(firingSeconds);
            sorted.sort(null);
            int middle = sorted.size() / 2;
            return sorted.size() % 2 == 1 ? sorted.get(middle) : (sorted.get(middle - 1) + sorted.get(middle)) / 2f;
        }

        public float pointDefenseShipShare() {
            return ships == 0 ? 0f : pointDefenseShips / (float) ships;
        }

        public float dpsShare(PaperDamageType type) {
            float total = 0f;
            for (float dps : dpsByType.values()) {
                total += dps;
            }
            return total <= 0f ? 0f : dpsByType.getOrDefault(type, 0f) / total;
        }

        public float battleShare(PaperSideTally.Layer layer) {
            float total = 0f;
            for (float damage : battleDamageByLayer.values()) {
                total += damage;
            }
            return total <= 0f ? 0f : battleDamageByLayer.getOrDefault(layer, 0f) / total;
        }
    }

    private static final class Mean implements Serializable {

        private double sum;
        private int count;

        void add(float value) {
            if (!Float.isNaN(value)) {
                sum += value;
                count++;
            }
        }

        float value() {
            return count == 0 ? Float.NaN : (float) (sum / count);
        }
    }

    private NpcRefitSense() {
    }

    public static ShipSense of(PaperShip ship, Map<String, Float> weaponFocus) {
        List<PaperWeapon> guns = ship.weapons().stream().filter(weapon -> weapon.type() != PaperWeaponType.MISSILE).toList();
        List<PaperWeapon> aimedAtShips = ship.weapons().stream().filter(weapon -> weapon.aim().ships()).toList();
        float dissipation = ship.flux().dissipation();
        float gunFlux = 0f;
        float gunDps = 0f;
        float fluxFreeGunDps = 0f;
        for (PaperWeapon gun : guns) {
            gunFlux += gun.fluxPerSecond();
            gunDps += gun.nominalDps();
            if (gun.fluxPerSecond() <= 0f) {
                fluxFreeGunDps += gun.nominalDps();
            }
        }
        float keptFiring = gunFlux <= 0f ? 1f : Math.min(1f, dissipation / gunFlux);
        float sustainedShare = gunDps <= 0f ? Float.NaN : (fluxFreeGunDps + (gunDps - fluxFreeGunDps) * keptFiring) / gunDps;
        float fluxPerDissipation = dissipation <= 0f || gunDps <= 0f ? Float.NaN : gunFlux / dissipation;
        float fluxAboveDissipation = gunFlux - dissipation;
        float firingSeconds = gunDps <= 0f ? Float.NaN
                : fluxAboveDissipation <= 0f ? Float.POSITIVE_INFINITY : ship.flux().capacity() / fluxAboveDissipation;
        float volleyDamage = 0f;
        for (PaperWeapon weapon : aimedAtShips) {
            volleyDamage += volleyDamage(weapon);
        }
        float totalDps = 0f;
        float pointDefenseDps = 0f;
        for (PaperWeapon weapon : ship.weapons()) {
            totalDps += weapon.nominalDps();
            if (weapon.aim().pointDefense()) {
                pointDefenseDps += weapon.nominalDps();
            }
        }
        float sustainedDps = 0f;
        for (PaperWeapon weapon : aimedAtShips) {
            if (weapon.type() == PaperWeaponType.MISSILE) {
                sustainedDps += weapon.sustainedDps();
            } else {
                sustainedDps += weapon.fluxPerSecond() <= 0f ? weapon.sustainedDps() : weapon.sustainedDps() * keptFiring;
            }
        }
        Map<PaperDamageType, Float> dpsByType = new EnumMap<>(PaperDamageType.class);
        aimedAtShips.forEach(weapon -> dpsByType.merge(weapon.damageType(), weapon.nominalDps(), Float::sum));
        return new ShipSense(sustainedShare, fluxPerDissipation, focusShare(aimedAtShips, weaponFocus),
                bandShare(guns.stream().filter(gun -> gun.aim().ships()).toList()), totalDps <= 0f ? 0f : pointDefenseDps / totalDps, dpsByType,
                sustainedDps, volleyDamage, firingSeconds);
    }

    private static float volleyDamage(PaperWeapon weapon) {
        float damage;
        if (weapon.firing() instanceof PaperWeapon.Projectile projectile) {
            damage = projectile.damagePerBurst();
        } else if (weapon.firing() instanceof PaperWeapon.BurstBeam burstBeam) {
            damage = burstBeam.damagePerBurst();
        } else {
            damage = ((PaperWeapon.Beam) weapon.firing()).damagePerSecond() * BEAM_VOLLEY_SECONDS;
        }
        return damage * weapon.critical().expectedDamageMult();
    }

    private static float focusShare(List<PaperWeapon> aimedAtShips, Map<String, Float> weaponFocus) {
        List<String> favouredTags = WEAPON_FOCUS_TAGS.stream().filter(tag -> weaponFocus.getOrDefault(tag, FAVOURED_WEIGHT) > FAVOURED_WEIGHT).toList();
        float totalDps = 0f;
        float favouredDps = 0f;
        for (PaperWeapon weapon : aimedAtShips) {
            totalDps += weapon.nominalDps();
            if (favouredTags.stream().anyMatch(tag -> matches(weapon, tag))) {
                favouredDps += weapon.nominalDps();
            }
        }
        return favouredTags.isEmpty() || totalDps <= 0f ? Float.NaN : favouredDps / totalDps;
    }

    private static boolean matches(PaperWeapon weapon, String focusTag) {
        return switch (focusTag) {
            case "ballistic" -> weapon.type() == PaperWeaponType.BALLISTIC;
            case "energy" -> weapon.type() == PaperWeaponType.ENERGY;
            case "missile" -> weapon.type() == PaperWeaponType.MISSILE;
            case "beam" -> weapon.beam();
            case "kinetic" -> weapon.damageType() == PaperDamageType.KINETIC;
            case "high_explosive" -> weapon.damageType() == PaperDamageType.HIGH_EXPLOSIVE;
            case "fragmentation" -> weapon.damageType() == PaperDamageType.FRAGMENTATION;
            case "point_defense" -> weapon.aim().pointDefense();
            default -> false;
        };
    }

    private static float bandShare(List<PaperWeapon> guns) {
        float totalDps = 0f;
        for (PaperWeapon gun : guns) {
            totalDps += gun.nominalDps();
        }
        if (totalDps <= 0f) {
            return Float.NaN;
        }
        List<PaperWeapon> byRange = new ArrayList<>(guns);
        byRange.sort(Comparator.comparingDouble(PaperWeapon::range));
        float medianRange = byRange.get(byRange.size() - 1).range();
        float cumulativeDps = 0f;
        for (PaperWeapon gun : byRange) {
            cumulativeDps += gun.nominalDps();
            if (cumulativeDps >= totalDps / 2f) {
                medianRange = gun.range();
                break;
            }
        }
        float bandDps = 0f;
        for (PaperWeapon gun : guns) {
            if (Math.abs(gun.range() - medianRange) <= medianRange * BAND_TOLERANCE) {
                bandDps += gun.nominalDps();
            }
        }
        return bandDps / totalDps;
    }
}
