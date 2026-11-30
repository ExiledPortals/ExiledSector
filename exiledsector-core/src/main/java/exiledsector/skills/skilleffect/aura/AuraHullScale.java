package exiledsector.skills.skilleffect.aura;

import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.i18n.NumberText;
import exiledsector.skills.HullSizeTable;

import java.util.List;
import java.util.StringJoiner;

final class AuraHullScale {

    static final HullSizeTable MULTS = new HullSizeTable(1f, 1f, 2f, 3f, 4f, 1f);
    private static final List<Float> SHOWN_MULTS = List.of(MULTS.frigate(), MULTS.destroyer(), MULTS.cruiser(), MULTS.capital());
    private static final float SHOWN_STEPS_PER_UNIT = 100f;

    private AuraHullScale() {
    }

    static float mult(ShipAPI ship) {
        return ship == null ? 1f : MULTS.of(ship.getHullSize());
    }

    static String values(float frigateValue) {
        StringJoiner joined = new StringJoiner("/");
        for (float mult : SHOWN_MULTS) {
            joined.add(NumberText.format(Math.round(frigateValue * mult * SHOWN_STEPS_PER_UNIT) / SHOWN_STEPS_PER_UNIT));
        }
        return joined.toString();
    }
}
