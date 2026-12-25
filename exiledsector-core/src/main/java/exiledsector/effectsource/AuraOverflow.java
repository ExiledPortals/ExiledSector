package exiledsector.effectsource;

import exiledsector.skills.EffectContribution;
import exiledsector.skills.EffectTotals;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.skilleffect.aura.Aura;
import exiledsector.skills.skilleffect.aura.FluxReservation;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

public record AuraOverflow(float requestedPercent, float reservedPercent, List<SwitchedOffAura> switchedOffAuras) {

    public static final AuraOverflow NONE = new AuraOverflow(0f, 0f, List.of());

    public record SwitchedOffAura(Aura aura, ShipEffectSource source, EffectContribution addedBy) {

        public String sourceName(ShipSkillData shipData) {
            return source.originName(addedBy.origin(), shipData);
        }
    }

    record SourcedContribution(ShipEffectSource source, EffectContribution contribution) {
    }

    record Resolution(EffectTotals totals, AuraOverflow overflow) {
    }

    private record AddedAt(AuraSwitchOff switchOff, int index, SourcedContribution addedBy) {

        boolean before(AddedAt other) {
            int switchOffOrder = Integer.compare(switchOff.ordinal(), other.switchOff.ordinal());
            return switchOffOrder != 0 ? switchOffOrder < 0 : index < other.index;
        }
    }

    public boolean overLimit() {
        return !switchedOffAuras.isEmpty() || FluxReservation.exceedsLimit(reservedPercent);
    }

    public static EffectTotals withinLimit(ShipEffectSource source, List<EffectContribution> contributions,
                                           Function<List<EffectContribution>, EffectTotals> totalling) {
        List<SourcedContribution> sourced = new ArrayList<>(contributions.size());
        contributions.forEach(contribution -> sourced.add(new SourcedContribution(source, contribution)));
        return resolve(sourced, totalling).totals();
    }

    static Resolution resolve(List<SourcedContribution> contributions, Function<List<EffectContribution>, EffectTotals> totalling) {
        EffectTotals totals = totalling.apply(plain(contributions));
        float requestedPercent = FluxReservation.reservedPercent(ResolvedTree.permanentTotals(totals));
        float reservedPercent = requestedPercent;
        List<SwitchedOffAura> switchedOffAuras = new ArrayList<>();
        List<SourcedContribution> remaining = contributions;
        while (FluxReservation.exceedsLimit(reservedPercent)) {
            SwitchedOffAura next = mostRecentlyAdded(remaining);
            if (next == null) {
                break;
            }
            switchedOffAuras.add(next);
            remaining = withoutAura(remaining, next.aura());
            totals = totalling.apply(plain(remaining));
            reservedPercent = FluxReservation.reservedPercent(ResolvedTree.permanentTotals(totals));
        }
        if (requestedPercent <= 0f) {
            return new Resolution(totals, NONE);
        }
        return new Resolution(totals, new AuraOverflow(requestedPercent, reservedPercent, List.copyOf(switchedOffAuras)));
    }

    private static List<EffectContribution> plain(List<SourcedContribution> contributions) {
        List<EffectContribution> plain = new ArrayList<>(contributions.size());
        contributions.forEach(sourced -> plain.add(sourced.contribution()));
        return plain;
    }

    static SwitchedOffAura mostRecentlyAdded(List<SourcedContribution> contributions) {
        Map<Aura, AddedAt> addedAtByAura = new LinkedHashMap<>();
        for (int index = 0; index < contributions.size(); index++) {
            SourcedContribution sourced = contributions.get(index);
            if (!sourced.contribution().permanent()) {
                continue;
            }
            AddedAt addedAt = new AddedAt(sourced.source().auraSwitchOff(), index, sourced);
            for (Aura aura : reservingAurasIn(sourced.contribution().effects())) {
                addedAtByAura.merge(aura, addedAt, (earlier, later) -> later.before(earlier) ? later : earlier);
            }
        }
        AddedAt latest = null;
        Aura latestAura = null;
        for (Map.Entry<Aura, AddedAt> entry : addedAtByAura.entrySet()) {
            AddedAt addedAt = entry.getValue();
            if (addedAt.switchOff() != AuraSwitchOff.NEVER && (latest == null || latest.before(addedAt))) {
                latest = addedAt;
                latestAura = entry.getKey();
            }
        }
        return latest == null ? null : new SwitchedOffAura(latestAura, latest.addedBy().source(), latest.addedBy().contribution());
    }

    private static List<Aura> reservingAurasIn(List<SkillTypeEffect> effects) {
        List<Aura> auras = new ArrayList<>();
        for (SkillTypeEffect effect : effects) {
            Aura aura = Aura.withMainEffect(effect.effect());
            if (aura != null && aura.reserves() && effect.magnitude() != 0f && !auras.contains(aura)) {
                auras.add(aura);
            }
        }
        return auras;
    }

    private static List<SourcedContribution> withoutAura(List<SourcedContribution> contributions, Aura aura) {
        List<SourcedContribution> remaining = new ArrayList<>(contributions.size());
        for (SourcedContribution sourced : contributions) {
            EffectContribution contribution = sourced.contribution();
            if (sourced.source().auraSwitchOff() == AuraSwitchOff.NEVER || !contribution.permanent()) {
                remaining.add(sourced);
                continue;
            }
            List<SkillTypeEffect> kept = contribution.effects().stream().filter(effect -> !aura.mainEffects().contains(effect.effect())).toList();
            remaining.add(kept.size() == contribution.effects().size() ? sourced
                    : new SourcedContribution(sourced.source(), contribution.withEffects(kept)));
        }
        return remaining;
    }
}
