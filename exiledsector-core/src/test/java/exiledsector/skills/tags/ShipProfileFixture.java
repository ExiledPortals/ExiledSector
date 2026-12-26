package exiledsector.skills.tags;

import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;

import java.util.Set;

public final class ShipProfileFixture {

    private final HullSize hullSize;
    private final ShieldType shieldType;
    private int fighterBays;
    private Set<WeaponKind> weaponKinds = Set.of();
    private boolean flagship;
    private float baseArmor;
    private boolean phaseHull;
    private boolean station;
    private boolean automated;
    private boolean scriptedHull;
    private boolean concordShift;
    private boolean onlyBuiltInWings;
    private boolean largeBallisticSlot;

    private ShipProfileFixture(HullSize hullSize, ShieldType shieldType) {
        this.hullSize = hullSize;
        this.shieldType = shieldType;
    }

    public static ShipProfileFixture of(HullSize hullSize, ShieldType shieldType) {
        return new ShipProfileFixture(hullSize, shieldType);
    }

    public ShipProfileFixture fighterBays(int fighterBays) {
        this.fighterBays = fighterBays;
        return this;
    }

    public ShipProfileFixture weaponKinds(Set<WeaponKind> weaponKinds) {
        this.weaponKinds = weaponKinds;
        return this;
    }

    public ShipProfileFixture flagship(boolean flagship) {
        this.flagship = flagship;
        return this;
    }

    public ShipProfileFixture baseArmor(float baseArmor) {
        this.baseArmor = baseArmor;
        return this;
    }

    public ShipProfileFixture phaseHull(boolean phaseHull) {
        this.phaseHull = phaseHull;
        return this;
    }

    public ShipProfileFixture station(boolean station) {
        this.station = station;
        return this;
    }

    public ShipProfileFixture automated(boolean automated) {
        this.automated = automated;
        return this;
    }

    public ShipProfileFixture scriptedHull(boolean scriptedHull) {
        this.scriptedHull = scriptedHull;
        return this;
    }

    public ShipProfileFixture concordShift(boolean concordShift) {
        this.concordShift = concordShift;
        return this;
    }

    public ShipProfileFixture onlyBuiltInWings(boolean onlyBuiltInWings) {
        this.onlyBuiltInWings = onlyBuiltInWings;
        return this;
    }

    public ShipProfileFixture largeBallisticSlot(boolean largeBallisticSlot) {
        this.largeBallisticSlot = largeBallisticSlot;
        return this;
    }

    public ShipProfile build() {
        return new ShipProfile(hullSize, shieldType, fighterBays, weaponKinds, flagship, baseArmor, phaseHull, false, onlyBuiltInWings, station, automated,
                scriptedHull, concordShift, largeBallisticSlot);
    }
}
