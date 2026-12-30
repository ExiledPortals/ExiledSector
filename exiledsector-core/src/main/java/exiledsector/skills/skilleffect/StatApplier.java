package exiledsector.skills.skilleffect;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;

@FunctionalInterface
public interface StatApplier {

    /*
     * @sps stat-applier.apply
     * @what Apply a skill's stat adjustment under the supplied modifier ID.
     * @params stats - Mutable ship stats receiving the adjustment.
     * @params modId - Key identifying the modifier on the affected stat.
     * @params magnitude - Effect value interpreted by the chosen applier.
     * @sideEffects Implementations update the supplied ship stats.
     */
    void apply(MutableShipStatsAPI stats, String modId, float magnitude);
}
