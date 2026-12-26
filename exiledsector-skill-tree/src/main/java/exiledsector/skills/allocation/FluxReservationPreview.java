package exiledsector.skills.allocation;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.effectsource.ResolvedTree;
import exiledsector.effectsource.ShipEffectContext;
import exiledsector.effectsource.ShipEffectSource;
import exiledsector.effectsource.ShipEffectSources;
import exiledsector.i18n.Translation;
import exiledsector.skills.DiminishingReturns;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.StatBaseline;
import exiledsector.skills.skilleffect.aura.FluxReservation;
import exiledsector.skills.skilleffect.special.SpecialSkillEffect;

import java.util.List;
import java.util.function.Consumer;

public final class FluxReservationPreview {

    public enum Action {
        ALLOCATE_NODE("allocateNode"),
        CHOOSE_OPTION("chooseOption"),
        SOCKET_ITEM("socketItem"),
        SWAP_ITEMS("swapItems");

        private final String key;

        Action(String key) {
            this.key = key;
        }
    }

    public record Change(float reservedPercentBefore, float reservedPercentAfter, boolean reservesFragments) {

        public static final Change NONE = new Change(0f, 0f, false);

        public boolean pushesOverLimit() {
            return FluxReservation.pushesOverLimit(reservedPercentBefore, reservedPercentAfter);
        }

        public String refusal(Action action) {
            return pushesOverLimit() ? refusalText(action, reservesFragments) : null;
        }
    }

    public static final class Guard {

        private final FleetMemberAPI member;
        private final ShipVariantAPI variant;
        private final ShipSkillData shipData;
        private Reading before;

        private Guard(FleetMemberAPI member, ShipVariantAPI variant, ShipSkillData shipData) {
            this.member = member;
            this.variant = variant;
            this.shipData = shipData;
        }

        public Change preview(Consumer<ShipSkillData> change) {
            if (variant == null || shipData == null) {
                return Change.NONE;
            }
            ShipSkillData changed = shipData.previewCopy();
            change.accept(changed);
            Reading after = read(member, variant, changed);
            return new Change(before().requestedPercent(), after.requestedPercent(), after.reservesFragments());
        }

        public boolean reactsToAffinity() {
            return variant != null && shipData != null && before().reservesWithAffinityScaling();
        }

        private Reading before() {
            if (before == null) {
                before = read(member, variant, shipData.previewCopy());
            }
            return before;
        }
    }

    private record Reading(float requestedPercent, boolean reservesWithAffinityScaling, boolean reservesFragments) {
    }

    private FluxReservationPreview() {
    }

    public static String refusalText(Action action, boolean reservesFragments) {
        String pool = Translation.text("flux.overReserved.pool." + (reservesFragments ? "fragments" : "flux"));
        return Translation.msg("flux.overReserved.refused." + action.key).arg("pool", pool).text();
    }

    public static Guard guard(FleetMemberAPI member, ShipVariantAPI variant, ShipSkillData shipData) {
        return new Guard(member, variant, shipData);
    }

    public static Change of(FleetMemberAPI member, ShipVariantAPI variant, ShipSkillData shipData, Consumer<ShipSkillData> change) {
        return guard(member, variant, shipData).preview(change);
    }

    private static Reading read(FleetMemberAPI member, ShipVariantAPI variant, ShipSkillData shipData) {
        List<ShipEffectSource> sources = ShipEffectSources.all();
        ShipEffectContext context = new ShipEffectContext(shipData, member, variant, variant.getHullSize());
        sources.forEach(source -> source.beforeStatsApplied(context));
        ResolvedTree resolvedTree = ResolvedTree.of(context, StatBaseline.of(variant), DiminishingReturns.current(), sources);
        if (resolvedTree == null) {
            return new Reading(0f, false, false);
        }
        float requestedPercent = resolvedTree.auraOverflow().requestedPercent();
        boolean affinityScaling = resolvedTree.contributions().stream().flatMap(contribution -> contribution.effects().stream())
                .anyMatch(effect -> effect.effect() == SpecialSkillEffect.FLUX_RESERVATION_EFFICIENCY_PERCENT_PER_MIDLINE_AFFINITY && effect.magnitude() != 0f);
        return new Reading(requestedPercent, requestedPercent > 0f && affinityScaling,
                FluxReservation.reservesFragments(resolvedTree.permanentTotals(), variant));
    }
}
