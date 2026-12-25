package exiledsector.skills.skilleffect.aura;

import com.fs.starfarer.api.combat.ShipAPI;

import java.util.EnumMap;
import java.util.Map;

public final class AuraCoverage {

    private static final String CUSTOM_DATA_KEY = "exiledSector_auraCoverage";

    private final Map<Aura, Integer> appliedStatsByAura = new EnumMap<>(Aura.class);

    private AuraCoverage() {
    }

    public static int auraCount(ShipAPI ship) {
        AuraCoverage coverage = existing(ship);
        return coverage == null ? 0 : coverage.appliedStatsByAura.size();
    }

    static void cover(ShipAPI ship, Aura aura) {
        AuraCoverage coverage = existing(ship);
        if (coverage == null) {
            coverage = new AuraCoverage();
            ship.setCustomData(CUSTOM_DATA_KEY, coverage);
        }
        coverage.appliedStatsByAura.merge(aura, 1, Integer::sum);
    }

    static void uncover(ShipAPI ship, Aura aura) {
        AuraCoverage coverage = existing(ship);
        if (coverage != null) {
            coverage.appliedStatsByAura.computeIfPresent(aura, (coveringAura, appliedStats) -> appliedStats > 1 ? appliedStats - 1 : null);
        }
    }

    private static AuraCoverage existing(ShipAPI ship) {
        return ship != null && ship.getCustomData().get(CUSTOM_DATA_KEY) instanceof AuraCoverage coverage ? coverage : null;
    }
}
