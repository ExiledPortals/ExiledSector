package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.combat.BeamAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.loading.BeamWeaponSpecAPI;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import org.lwjgl.util.vector.Vector2f;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;

public final class HelixBeams {

    public static final String KEY = "exiledSector_helixBeams";

    public record Strand(int index, float perBeamEffectShare) {

        public static final Strand PLAIN = new Strand(0, 1f);
    }

    private HelixBeams() {
    }

    public static Strand strandOf(BeamAPI beam) {
        HelixBeamWeapon helix = beam == null ? null : helixOf(beam.getWeapon());
        return helix == null ? Strand.PLAIN : helix.strandOf(beam);
    }

    public static boolean firesHelix(WeaponAPI weapon) {
        return helixOf(weapon) != null;
    }

    private static HelixBeamWeapon helixOf(WeaponAPI weapon) {
        return weapon == null ? null : helixOn(weapon.getShip(), weapon);
    }

    private static HelixBeamWeapon helixOn(ShipAPI ship, WeaponAPI weapon) {
        if (ship == null || !ship.hasListenerOfClass(HelixBeamSweep.class)) {
            return null;
        }
        for (HelixBeamSweep sweep : ship.getListeners(HelixBeamSweep.class)) {
            for (HelixBeamWeapon helix : sweep.weapons()) {
                if (helix.weapon() == weapon) {
                    return helix;
                }
            }
        }
        return null;
    }

    public static boolean active(MutableShipStatsAPI stats) {
        return stats != null && stats.getDynamic().getValue(KEY, 0f) > 0f;
    }

    public static void apply(ShipAPI ship) {
        apply(ship, weapon -> true);
    }

    public static void apply(ShipAPI ship, Predicate<WeaponAPI> splits) {
        List<HelixBeamWeapon> helixWeapons = new ArrayList<>();
        for (WeaponAPI weapon : ship.getAllWeapons()) {
            if (!splits.test(weapon) || helixOn(ship, weapon) != null) {
                continue;
            }
            HelixBeamWeapon helix = split(weapon, (float) (Math.random() * 2.0 * Math.PI));
            if (helix != null) {
                helixWeapons.add(helix);
            }
        }
        if (!helixWeapons.isEmpty()) {
            ship.addListener(new HelixBeamSweep(helixWeapons));
        }
    }

    static HelixBeamWeapon split(WeaponAPI weapon, float phaseOffset) {
        if (!weapon.isBeam() || weapon.getSlot() == null || weapon.getSlot().isDecorative()) {
            return null;
        }
        weapon.ensureClonedSpec();
        if (!(weapon.getSpec() instanceof BeamWeaponSpecAPI spec)) {
            return null;
        }
        WeaponSlotAPI slot = weapon.getSlot();
        int pairs = slot.isTurret() ? spec.getTurretFireOffsets().size() : spec.getHardpointFireOffsets().size();
        if (pairs == 0 || (!slot.isTurret() && !slot.isHardpoint() && !slot.isHidden())) {
            return null;
        }
        duplicate(spec.getHardpointFireOffsets(), Vector2f::new);
        duplicate(spec.getTurretFireOffsets(), Vector2f::new);
        duplicate(spec.getHiddenFireOffsets(), Vector2f::new);
        duplicate(spec.getHardpointAngleOffsets(), UnaryOperator.identity());
        duplicate(spec.getTurretAngleOffsets(), UnaryOperator.identity());
        duplicate(spec.getHiddenAngleOffsets(), UnaryOperator.identity());
        spec.setDamagePerSecond(spec.getDamagePerSecond() * 2f);
        return new HelixBeamWeapon(weapon, spec, pairs, sweptAngles(slot, spec), phaseOffset);
    }

    private static List<Float> sweptAngles(WeaponSlotAPI slot, BeamWeaponSpecAPI spec) {
        if (slot.isHardpoint()) {
            return spec.getHardpointAngleOffsets();
        }
        return slot.isTurret() ? spec.getTurretAngleOffsets() : spec.getHiddenAngleOffsets();
    }

    private static <T> void duplicate(List<T> entries, UnaryOperator<T> copy) {
        if (entries == null) {
            return;
        }
        int originalCount = entries.size();
        for (int index = 0; index < originalCount; index++) {
            entries.add(copy.apply(entries.get(index)));
        }
    }
}
