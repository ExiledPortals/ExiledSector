package exiledsector.skills;

import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;

import java.util.function.Predicate;

public final class ShipFactsFixture {

    private final HullSize hullSize;
    private final ShieldType shieldType;
    private boolean phaseHull;
    private float baseArmor;
    private boolean limitedSystemCharges;
    private Predicate<String> hullMods = hullModId -> false;
    private boolean onlyBuiltInWings;
    private boolean hasModules;

    private ShipFactsFixture(HullSize hullSize, ShieldType shieldType) {
        this.hullSize = hullSize;
        this.shieldType = shieldType;
    }

    public static ShipFactsFixture of(HullSize hullSize, ShieldType shieldType) {
        return new ShipFactsFixture(hullSize, shieldType);
    }

    public ShipFactsFixture phaseHull(boolean phaseHull) {
        this.phaseHull = phaseHull;
        return this;
    }

    public ShipFactsFixture baseArmor(float baseArmor) {
        this.baseArmor = baseArmor;
        return this;
    }

    public ShipFactsFixture limitedSystemCharges(boolean limitedSystemCharges) {
        this.limitedSystemCharges = limitedSystemCharges;
        return this;
    }

    public ShipFactsFixture hullMods(Predicate<String> hullMods) {
        this.hullMods = hullMods;
        return this;
    }

    public ShipFactsFixture onlyBuiltInWings(boolean onlyBuiltInWings) {
        this.onlyBuiltInWings = onlyBuiltInWings;
        return this;
    }

    public ShipFactsFixture hasModules(boolean hasModules) {
        this.hasModules = hasModules;
        return this;
    }

    public ShipFacts build() {
        return new ShipFacts(hullSize, shieldType, phaseHull, baseArmor, limitedSystemCharges, hullMods, onlyBuiltInWings, null, hullMods, hasModules,
                false);
    }
}
