package exiledsector.skills.skilleffect;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.i18n.StyledText;

public interface EffectBacking {

    default void apply(MutableShipStatsAPI stats, String modId, float magnitude) {
    }

    default void applyAfterShipCreation(ShipAPI ship, String modId, float magnitude) {
    }

    default void advanceInCombat(ShipAPI ship, String modId, float magnitude) {
    }

    default void applyToFighterSpawnedByShip(ShipAPI fighter, ShipAPI parentShip, String modId, float magnitude) {
    }

    default StatMode mode() {
        return null;
    }

    default boolean advancesInCombat() {
        return false;
    }

    default boolean appliesAfterOtherEffects() {
        return false;
    }

    boolean supportsTemporaryGating();

    default boolean lowerIsBetter() {
        return false;
    }

    default boolean isMultiplicative() {
        return false;
    }

    default boolean combinesAsReduction() {
        return false;
    }

    default boolean appliesToNpcShips() {
        return true;
    }

    default Class<?> listenerType() {
        return null;
    }

    default boolean invertsDescriptionColours() {
        return true;
    }

    default boolean describesWithContext() {
        return false;
    }

    StyledText description(SkillEffect effect, float magnitude);

    default StyledText description(SkillEffect effect, float magnitude, DescribeContext context) {
        return description(effect, magnitude);
    }
}
