package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import com.fs.starfarer.api.plugins.AutofitPlugin.AvailableWeapon;
import exiledsector.effects.NpcFleetLeveller;
import exiledsector.skills.npc.splash.NpcAutofitRules;
import exiledsector.skills.npc.splash.NpcAutofitTags;
import exiledsector.skills.npc.weapon.NpcArmamentRules;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.TreeSet;
import java.util.function.Function;

final class NpcShipVariety {

    static final String VARIETY_SEED = "variety";
    static final float CLOSE_SCORE_MARGIN = 0.1f;

    private final CampaignFleetAPI fleet;
    private final NpcOrdnance ordnance;
    private final Function<FleetMemberAPI, NpcArmamentRules> armamentRules;

    private record MountGroup(String key, WeaponSpecAPI desired, WeaponSpecAPI fitted, List<WeaponSlotAPI> slots) {
    }

    NpcShipVariety(CampaignFleetAPI fleet, NpcOrdnance ordnance, Function<FleetMemberAPI, NpcArmamentRules> armamentRules) {
        this.fleet = fleet;
        this.ordnance = ordnance;
        this.armamentRules = armamentRules;
    }

    void vary(Collection<NpcWeaponStep.ShipFit> shipFits, Map<FleetMemberAPI, List<AvailableWeapon>> palettesByMember) {
        List<FleetMemberAPI> members = fleet.getFleetData().getMembersListCopy();
        for (NpcWeaponStep.ShipFit shipFit : shipFits) {
            FleetMemberAPI member = shipFit.member();
            List<AvailableWeapon> palette = palettesByMember.get(member);
            ShipVariantAPI variant = member.getVariant();
            if (palette == null || shipFit.template() == null || variant == null || variant.getHullSpec() == null
                    || variant.getFittedWeaponSlots() == null) {
                continue;
            }
            List<FleetMemberAPI> sameHullBefore = sameHullBefore(members, member);
            FleetMemberAPI firstOfHull = sameHullBefore.isEmpty() ? member : sameHullBefore.get(0);
            varyShip(shipFit, distinctWeapons(palette), firstOfHull, sameHullBefore.size());
        }
    }

    private void varyShip(NpcWeaponStep.ShipFit shipFit, List<WeaponSpecAPI> palette, FleetMemberAPI firstOfHull, int hullIndex) {
        ShipVariantAPI variant = shipFit.member().getVariant();
        NpcArmamentRules rules = armamentRules.apply(shipFit.member());
        for (MountGroup group : groupsOf(variant, shipFit.template())) {
            List<WeaponSpecAPI> close = closeCandidates(variant, rules, group, palette, shipFit.paletteBiases());
            if (close.size() < 2) {
                continue;
            }
            Random random = NpcFleetLeveller.shipRandom(fleet, firstOfHull, VARIETY_SEED + "|" + group.key());
            WeaponSpecAPI pick = weightedPick(close, shipFit.burstLean(), random.nextFloat(), hullIndex);
            if (!pick.getWeaponId().equals(group.fitted().getWeaponId())) {
                NpcSlotSwap.swap(ordnance, variant, pick, group.slots());
            }
        }
    }

    static WeaponSpecAPI weightedPick(List<WeaponSpecAPI> close, NpcBurstLean burstLean, float roll, int hullIndex) {
        float[] weights = new float[close.size()];
        float totalWeight = 0f;
        for (int index = 0; index < close.size(); index++) {
            weights[index] = burstLean.weightFor(close.get(index));
            totalWeight += weights[index];
        }
        float wheelPosition = (roll + (float) hullIndex / close.size()) % 1f * totalWeight;
        for (int index = 0; index < close.size(); index++) {
            wheelPosition -= weights[index];
            if (wheelPosition < 0f) {
                return close.get(index);
            }
        }
        return close.get(close.size() - 1);
    }

    private List<WeaponSpecAPI> closeCandidates(ShipVariantAPI variant, NpcArmamentRules rules, MountGroup group, List<WeaponSpecAPI> palette,
                                                List<NpcPaletteBias> biases) {
        String category = NpcAutofitTags.usedCategory(group.desired(), group.fitted());
        NpcAutofitTags.CategoryTag fittedTag = NpcAutofitTags.tagIn(group.fitted(), category);
        NpcAutofitTags.CategoryTag desiredTag = NpcAutofitTags.tagIn(group.desired(), category);
        if (fittedTag == null || desiredTag == null) {
            return List.of();
        }
        int highestLevel = Math.max(fittedTag.level(), desiredTag.level());
        List<WeaponSpecAPI> before = NpcArmamentRules.fittedWeapons(variant);
        Map<WeaponSpecAPI, Integer> levels = new LinkedHashMap<>();
        levels.put(group.fitted(), fittedTag.level());
        for (WeaponSpecAPI candidate : palette) {
            NpcAutofitTags.CategoryTag candidateTag = NpcAutofitTags.tagIn(candidate, category);
            if (candidateTag != null && candidateTag.level() <= highestLevel && !candidate.getWeaponId().equals(group.fitted().getWeaponId())
                    && candidate.getSize() == group.fitted().getSize() && NpcAutofitRules.rangeAllows(group.desired(), candidate)
                    && fitsEverySlot(candidate, group.slots()) && NpcSlotSwap.affordable(ordnance, variant, candidate, group.slots())
                    && rules.keeps(before, after(variant, before, candidate, group.slots()))) {
                levels.put(candidate, candidateTag.level());
            }
        }
        int bestLevel = levels.values().stream().mapToInt(Integer::intValue).max().orElse(0);
        float closeEnough = (1f - CLOSE_SCORE_MARGIN) * bestLevel;
        List<WeaponSpecAPI> close = new ArrayList<>();
        levels.forEach((weapon, level) -> {
            if (level >= closeEnough) {
                close.add(weapon);
            }
        });
        int bestPreference = close.stream().mapToInt(weapon -> NpcWeaponPalette.preferenceFor(weapon, biases)).max().orElse(0);
        close.removeIf(weapon -> NpcWeaponPalette.preferenceFor(weapon, biases) < bestPreference);
        close.sort(Comparator.comparing(WeaponSpecAPI::getWeaponId));
        return close;
    }

    private static List<MountGroup> groupsOf(ShipVariantAPI variant, ShipVariantAPI template) {
        ShipHullSpecAPI hullSpec = variant.getHullSpec();
        Map<String, MountGroup> groupsByKey = new LinkedHashMap<>();
        for (String slotId : new TreeSet<>(variant.getFittedWeaponSlots())) {
            WeaponSlotAPI slot = hullSpec.getWeaponSlotAPI(slotId);
            WeaponSpecAPI desired = template.getWeaponSpec(slotId);
            WeaponSpecAPI fitted = variant.getWeaponSpec(slotId);
            if (slot == null || desired == null || fitted == null || !NpcSlotPairs.isFittable(slot)) {
                continue;
            }
            String key = desired.getWeaponId() + "|" + fitted.getWeaponId() + "|" + slot.getSlotSize() + "|" + slot.getWeaponType();
            groupsByKey.computeIfAbsent(key, groupKey -> new MountGroup(groupKey, desired, fitted, new ArrayList<>())).slots().add(slot);
        }
        return new ArrayList<>(groupsByKey.values());
    }

    private static List<WeaponSpecAPI> after(ShipVariantAPI variant, List<WeaponSpecAPI> before, WeaponSpecAPI candidate, List<WeaponSlotAPI> slots) {
        List<WeaponSpecAPI> after = new ArrayList<>(before);
        for (WeaponSlotAPI slot : slots) {
            after.remove(variant.getWeaponSpec(slot.getId()));
            after.add(candidate);
        }
        return after;
    }

    private static boolean fitsEverySlot(WeaponSpecAPI candidate, List<WeaponSlotAPI> slots) {
        for (WeaponSlotAPI slot : slots) {
            if (!slot.weaponFits(candidate) || !NpcAutofitRules.arcAllows(slot, candidate)) {
                return false;
            }
        }
        return true;
    }

    private static List<WeaponSpecAPI> distinctWeapons(List<AvailableWeapon> palette) {
        Map<String, WeaponSpecAPI> weaponsById = new LinkedHashMap<>();
        for (AvailableWeapon available : palette) {
            WeaponSpecAPI spec = available.getSpec();
            if (spec != null && available.getQuantity() > 0) {
                weaponsById.putIfAbsent(spec.getWeaponId(), spec);
            }
        }
        return new ArrayList<>(weaponsById.values());
    }

    private static List<FleetMemberAPI> sameHullBefore(List<FleetMemberAPI> members, FleetMemberAPI member) {
        List<FleetMemberAPI> sameHull = new ArrayList<>();
        for (FleetMemberAPI earlier : members) {
            if (earlier == member) {
                break;
            }
            if (Objects.equals(earlier.getHullId(), member.getHullId())) {
                sameHull.add(earlier);
            }
        }
        return sameHull;
    }
}
