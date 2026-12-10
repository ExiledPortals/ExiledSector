package exiledsector.skills.skilleffect;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShieldAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.i18n.StyledText;
import exiledsector.modifiers.ModifierEffect;
import exiledsector.skills.AffinityScaling;
import exiledsector.skills.ShipFacts;
import exiledsector.skills.SocketedItemScaling;
import exiledsector.skills.skilleffect.stationmodule.ModuleShare;
import exiledsector.skills.skilleffect.stationmodule.ModuleShares;

import java.util.Set;

public interface SkillEffect extends ModifierEffect {

    void apply(MutableShipStatsAPI stats, String modId, float magnitude);

    @Override
    StyledText description(float magnitude);

    default StyledText description(float magnitude, ShipAPI.HullSize hullSize) {
        return description(magnitude);
    }

    default StyledText description(float magnitude, DescribeContext context) {
        return description(magnitude, context.hullSize());
    }

    default Set<SkillEffect> refines() {
        return Set.of();
    }

    default boolean advancesInCombat() {
        return false;
    }

    default boolean supportsTemporaryGating() {
        return false;
    }

    default boolean lowerIsBetter() {
        return false;
    }

    @Override
    default boolean invertsDescriptionColours() {
        return lowerIsBetter();
    }

    default boolean appliesAfterOtherEffects() {
        return false;
    }

    default boolean reshapesDealtDamage() {
        return false;
    }

    default boolean readsFinalDealtDamage() {
        return false;
    }

    default void advanceInCombat(ShipAPI ship, String modId, float magnitude) {
    }

    default void advanceInCombat(ShipAPI ship, String modId, float magnitude, float amount) {
        advanceInCombat(ship, modId, magnitude);
    }

    default void applyAfterShipCreation(ShipAPI ship, String modId, float magnitude) {
    }

    default void applyToFighterSpawnedByShip(ShipAPI fighter, ShipAPI parentShip, String modId, float magnitude) {
    }

    default String blockAllocationReason(ShipFacts ship, ShieldAPI.ShieldType currentShieldType) {
        return null;
    }

    default String requirementTag() {
        return null;
    }

    default AffinityScaling affinityScaling() {
        return null;
    }

    default SocketedItemScaling socketedItemScaling() {
        return null;
    }

    default boolean targetsSocketedItem() {
        SocketedItemScaling scaling = socketedItemScaling();
        return scaling != null && scaling.scope() == SocketedItemScaling.Scope.TARGETED;
    }

    default boolean appliesToNpcShips() {
        return true;
    }

    default ModuleShare moduleShare() {
        return ModuleShares.of(this);
    }

    default StyledText deallocationWarning(float magnitude) {
        return null;
    }

    @Override
    String name();

    default StatMode statMode() {
        return null;
    }

    default boolean isMultiplicative() {
        return statMode() == StatMode.MULT;
    }

    default boolean combinesAsReduction() {
        return false;
    }

    default boolean isPooled() {
        return isMultiplicative() || combinesAsReduction();
    }

    static float addedMultiplier(float totalMagnitude) {
        return Math.max(totalMagnitude, -100f);
    }

    static float combinedReduction(float totalMagnitude) {
        return Math.min(totalMagnitude, 100f);
    }

    static SkillEffect byName(String name) {
        return SkillEffectRegistry.byName(name);
    }
}
