package exiledsector.skills.npc.report;

import com.fs.starfarer.api.impl.campaign.ids.Skills;
import exiledsector.skills.npc.identity.NpcWeaponFamily;

import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

record NpcShipPlan(Map<NpcWeaponFamily, Float> offenceByFamily) {

    static final float BARELY_USED_SHARE = 0.1f;
    static final NpcShipPlan NONE = new NpcShipPlan(Map.of());
    static final Map<NpcWeaponFamily, Set<NpcWeaponFamily>> COMPLEMENTS = Map.of(
            NpcWeaponFamily.BEAM, EnumSet.of(NpcWeaponFamily.MISSILE, NpcWeaponFamily.NON_BEAM_ENERGY),
            NpcWeaponFamily.NON_BEAM_ENERGY, EnumSet.of(NpcWeaponFamily.MISSILE, NpcWeaponFamily.BEAM),
            NpcWeaponFamily.BALLISTIC, EnumSet.of(NpcWeaponFamily.MISSILE),
            NpcWeaponFamily.MISSILE, EnumSet.noneOf(NpcWeaponFamily.class),
            NpcWeaponFamily.STRIKECRAFT, EnumSet.of(NpcWeaponFamily.MISSILE));
    static final Map<String, Set<NpcWeaponFamily>> OFFICER_SKILL_FAMILIES = Map.of(
            Skills.BALLISTIC_MASTERY, EnumSet.of(NpcWeaponFamily.BALLISTIC),
            Skills.ENERGY_WEAPON_MASTERY, EnumSet.of(NpcWeaponFamily.NON_BEAM_ENERGY, NpcWeaponFamily.BEAM),
            Skills.MISSILE_SPECIALIZATION, EnumSet.of(NpcWeaponFamily.MISSILE),
            Skills.GUNNERY_IMPLANTS, EnumSet.of(NpcWeaponFamily.BALLISTIC, NpcWeaponFamily.NON_BEAM_ENERGY, NpcWeaponFamily.BEAM),
            Skills.TARGET_ANALYSIS, EnumSet.of(NpcWeaponFamily.BALLISTIC, NpcWeaponFamily.NON_BEAM_ENERGY, NpcWeaponFamily.BEAM, NpcWeaponFamily.MISSILE));
    static final Set<String> DECK_SKILL_IDS = Set.of(Skills.HELMSMANSHIP, Skills.DAMAGE_CONTROL, Skills.COMBAT_ENDURANCE);
    private static final float NO_VALUE = 1e-6f;

    enum BonusChannel { BALLISTIC, ENERGY, BEAM, MISSILE, STRIKECRAFT }

    enum BonusPart {
        ALL_WEAPONS(NpcWeaponFamily.BALLISTIC, NpcWeaponFamily.NON_BEAM_ENERGY, NpcWeaponFamily.BEAM, NpcWeaponFamily.MISSILE),
        GUNS(NpcWeaponFamily.BALLISTIC, NpcWeaponFamily.NON_BEAM_ENERGY, NpcWeaponFamily.BEAM),
        BALLISTIC(NpcWeaponFamily.BALLISTIC),
        ENERGY(NpcWeaponFamily.NON_BEAM_ENERGY, NpcWeaponFamily.BEAM),
        BEAM(NpcWeaponFamily.BEAM),
        MISSILE(NpcWeaponFamily.MISSILE),
        STRIKECRAFT(NpcWeaponFamily.STRIKECRAFT);

        private final Set<NpcWeaponFamily> families;

        BonusPart(NpcWeaponFamily first, NpcWeaponFamily... others) {
            this.families = Collections.unmodifiableSet(EnumSet.of(first, others));
        }

        Set<NpcWeaponFamily> families() {
            return families;
        }
    }

    record Item(NpcWeaponFamily family, float weight, float gain) {
    }

    NpcShipPlan {
        offenceByFamily = offenceByFamily.isEmpty() ? Map.of() : Collections.unmodifiableMap(new EnumMap<>(offenceByFamily));
    }

    static NpcShipPlan of(List<Item> items) {
        Map<NpcWeaponFamily, Float> offence = new EnumMap<>(NpcWeaponFamily.class);
        for (Item item : items) {
            if (item.weight() > 0f) {
                offence.merge(item.family(), item.weight(), Float::sum);
            }
        }
        return new NpcShipPlan(offence);
    }

    float total() {
        float total = 0f;
        for (float weight : offenceByFamily.values()) {
            total += weight;
        }
        return total;
    }

    float share(NpcWeaponFamily family) {
        float total = total();
        return total <= 0f ? 0f : offenceByFamily.getOrDefault(family, 0f) / total;
    }

    NpcWeaponFamily dominant() {
        NpcWeaponFamily dominant = null;
        for (NpcWeaponFamily family : NpcWeaponFamily.values()) {
            float weight = offenceByFamily.getOrDefault(family, 0f);
            if (weight > 0f && (dominant == null || weight > offenceByFamily.get(dominant))) {
                dominant = family;
            }
        }
        return dominant;
    }

    float dedication() {
        NpcWeaponFamily dominant = dominant();
        return dominant == null ? Float.NaN : share(dominant);
    }

    float withComplement() {
        NpcWeaponFamily dominant = dominant();
        if (dominant == null) {
            return Float.NaN;
        }
        float share = share(dominant);
        for (NpcWeaponFamily complement : COMPLEMENTS.get(dominant)) {
            share += share(complement);
        }
        return share;
    }

    Set<NpcWeaponFamily> usedFamilies() {
        Set<NpcWeaponFamily> used = EnumSet.noneOf(NpcWeaponFamily.class);
        for (NpcWeaponFamily family : offenceByFamily.keySet()) {
            if (share(family) >= BARELY_USED_SHARE) {
                used.add(family);
            }
        }
        return used;
    }

    static float amplification(List<Item> items) {
        float weight = 0f;
        float weightedGain = 0f;
        for (Item item : items) {
            if (item.weight() > 0f) {
                weight += item.weight();
                weightedGain += item.weight() * item.gain();
            }
        }
        return weight <= 0f ? Float.NaN : weightedGain / weight;
    }

    static Map<BonusPart, Float> bonusParts(Map<BonusChannel, Float> gainByChannel) {
        float ballistic = gainByChannel.getOrDefault(BonusChannel.BALLISTIC, 0f);
        float energy = gainByChannel.getOrDefault(BonusChannel.ENERGY, 0f);
        float missile = gainByChannel.getOrDefault(BonusChannel.MISSILE, 0f);
        float allWeapons = Math.max(0f, Math.min(ballistic, Math.min(energy, missile)));
        float guns = Math.max(0f, Math.min(ballistic, energy) - allWeapons);
        Map<BonusPart, Float> parts = new EnumMap<>(BonusPart.class);
        parts.put(BonusPart.ALL_WEAPONS, allWeapons);
        parts.put(BonusPart.GUNS, guns);
        parts.put(BonusPart.BALLISTIC, Math.max(0f, ballistic - allWeapons - guns));
        parts.put(BonusPart.ENERGY, Math.max(0f, energy - allWeapons - guns));
        parts.put(BonusPart.BEAM, Math.max(0f, gainByChannel.getOrDefault(BonusChannel.BEAM, 0f)));
        parts.put(BonusPart.MISSILE, Math.max(0f, missile - allWeapons));
        parts.put(BonusPart.STRIKECRAFT, Math.max(0f, gainByChannel.getOrDefault(BonusChannel.STRIKECRAFT, 0f)));
        return parts;
    }

    float spill(Map<BonusChannel, Float> gainByChannel) {
        Set<NpcWeaponFamily> used = usedFamilies();
        float total = 0f;
        float spilled = 0f;
        for (Map.Entry<BonusPart, Float> part : bonusParts(gainByChannel).entrySet()) {
            total += part.getValue();
            if (Collections.disjoint(part.getKey().families(), used)) {
                spilled += part.getValue();
            }
        }
        return total <= NO_VALUE ? Float.NaN : spilled / total;
    }

    boolean serves(Set<NpcWeaponFamily> families) {
        return !Collections.disjoint(families, usedFamilies());
    }

    float officerFit(Collection<String> skillIds) {
        int serving = 0;
        int offPlan = 0;
        boolean deck = dominant() == NpcWeaponFamily.STRIKECRAFT;
        for (String skillId : skillIds) {
            Set<NpcWeaponFamily> families = OFFICER_SKILL_FAMILIES.get(skillId);
            if (families != null) {
                if (serves(families)) {
                    serving++;
                } else {
                    offPlan++;
                }
            } else if (deck && DECK_SKILL_IDS.contains(skillId)) {
                serving++;
            }
        }
        return serving + offPlan == 0 ? Float.NaN : serving / (float) (serving + offPlan);
    }
}
