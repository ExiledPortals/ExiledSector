package exiledsector.skills.npc.identity;

import exiledsector.data.WeightedPick;
import exiledsector.skills.SkillType;
import exiledsector.skills.npc.role.NpcRole;
import exiledsector.skills.npc.scoring.NpcMomentum;
import exiledsector.skills.npc.scoring.NpcNodeTags;
import exiledsector.skills.npc.ship.NpcHullFrame;
import exiledsector.skills.npc.ship.NpcRoleFact;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.tags.ShipProfile;

import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.StringJoiner;
import java.util.function.ToDoubleFunction;

public final class NpcBuildIdentity {

    public enum Frame { GUNSHIP, BATTLECARRIER, PURE_CARRIER }

    public enum FamilyFit { FOCUS, SUPPLEMENT, GENERAL, OFF_FOCUS }

    public enum Fit { ON, NEUTRAL, OFF }

    static final float BAY_MOUNT_WEIGHT = NpcWeaponShare.LARGE_MOUNT_WEIGHT;
    static final float CARRIER_BAY_SHARE = 0.5f;
    static final float BATTLECARRIER_GUN_SHARE = 1f / 3f;
    static final float MAIN_FOCUS_SHARE = 0.5f;
    static final float BATTLECARRIER_FOCUS_SHARE = 0.3f;
    public static final float LAYER_SHARE = 0.2f;
    static final float PHASE_SHARE_OF_PHASE_LAYER = 0.5f;
    static final float SUPPORT_POINT_DEFENSE_SHARE = 0.25f;
    static final float MISSILE_FOCUS_WEIGHT = 0.5f;
    private static final float WEIGHT_TOLERANCE = 0.001f;
    static final String SUPPORT_ROLE = "support";
    private static final String POINT_DEFENSE_TAG = "point_defense";
    private static final List<NpcWeaponFamily> GUN_FAMILY_ORDER = List.of(NpcWeaponFamily.BALLISTIC, NpcWeaponFamily.NON_BEAM_ENERGY,
            NpcWeaponFamily.BEAM, NpcWeaponFamily.MISSILE);

    private final Frame frame;
    private final Set<NpcWeaponFamily> focusFamilies;
    private final Map<NpcDefenceLayer, Float> layerWeights;
    private final NpcRangeBand band;
    private final boolean safetyOverrides;
    private final boolean convertedHangar;
    private final NpcSupplements supplements;
    private final Map<String, Set<String>> keysByTypeId = new HashMap<>();

    private NpcBuildIdentity(Frame frame, Set<NpcWeaponFamily> focusFamilies, Map<NpcDefenceLayer, Float> layerWeights, NpcRangeBand band,
                             boolean safetyOverrides, boolean convertedHangar, NpcSupplements supplements) {
        this.frame = frame;
        this.focusFamilies = focusFamilies.isEmpty() ? Set.of() : Collections.unmodifiableSet(EnumSet.copyOf(focusFamilies));
        this.layerWeights = Collections.unmodifiableMap(layerWeights.isEmpty() ? Map.of() : new EnumMap<>(layerWeights));
        this.band = band;
        this.safetyOverrides = safetyOverrides;
        this.convertedHangar = convertedHangar;
        this.supplements = supplements;
    }

    public static NpcBuildIdentity focusOf(NpcWeaponShare weaponShare, NpcHullFrame hullFrame) {
        NpcWeaponFamily gunFamily = focusGunFamily(weaponShare, hullFrame);
        Frame frame = frameOf(weaponShare, hullFrame, gunFamily != null);
        Set<NpcWeaponFamily> focusFamilies = EnumSet.noneOf(NpcWeaponFamily.class);
        if (frame != Frame.GUNSHIP) {
            focusFamilies.add(NpcWeaponFamily.STRIKECRAFT);
        }
        if (frame != Frame.PURE_CARRIER && gunFamily != null) {
            focusFamilies.add(gunFamily);
        }
        return new NpcBuildIdentity(frame, focusFamilies, Map.of(), NpcRangeBand.NONE, false, hullFrame.convertedHangarBays() > 0, NpcSupplements.NONE);
    }

    public NpcBuildIdentity withRole(NpcRole role, ShipProfile profile, boolean safetyOverridesBuild, Random random,
                                     NpcSupplements.Source supplementSource) {
        return withRole(role, profile, safetyOverridesBuild, random, supplementSource, false);
    }

    public NpcBuildIdentity withRole(NpcRole role, ShipProfile profile, boolean safetyOverridesBuild, Random random,
                                     NpcSupplements.Source supplementSource, boolean balancedLayer) {
        NpcRangeBand rangeBand = frame == Frame.PURE_CARRIER ? NpcRangeBand.NONE : safetyOverridesBuild ? NpcRangeBand.CLOSE : NpcRangeBand.LONG;
        NpcBuildIdentity withoutSupplements = new NpcBuildIdentity(frame, focusFamilies, layersFor(profile, role, random, balancedLayer), rangeBand,
                safetyOverridesBuild, convertedHangar, NpcSupplements.NONE);
        NpcSupplements fittedSupplements = supplementSource.supplementsFor(withoutSupplements, role == null ? null : role.id());
        if (convertedHangar && frame == Frame.GUNSHIP) {
            fittedSupplements = fittedSupplements.with(NpcConvertedHangar.STRIKECRAFT_SUPPLEMENT);
        }
        return new NpcBuildIdentity(frame, focusFamilies, withoutSupplements.layerWeights, rangeBand, safetyOverridesBuild, convertedHangar,
                fittedSupplements);
    }

    public NpcBuildIdentity withMainLayer(NpcDefenceLayer mainLayer) {
        if (mainLayer == null || mainLayer == NpcDefenceLayer.PHASE) {
            return this;
        }
        return new NpcBuildIdentity(frame, focusFamilies, Map.of(mainLayer, 1f), band, safetyOverrides, convertedHangar, supplements);
    }

    private static NpcWeaponFamily focusGunFamily(NpcWeaponShare weaponShare, NpcHullFrame hullFrame) {
        NpcWeaponFamily heaviest = null;
        NpcWeaponShare.MountWeights heaviestMounts = NpcWeaponShare.MountWeights.NONE;
        for (NpcWeaponFamily family : GUN_FAMILY_ORDER) {
            NpcWeaponShare.MountWeights mounts = family.fittedMountsIn(weaponShare).scaled(focusWeightOf(family));
            if (mounts.total() > 0f && (heaviest == null || outweighs(family, mounts, heaviest, heaviestMounts, hullFrame))) {
                heaviest = family;
                heaviestMounts = mounts;
            }
        }
        if (heaviest != null) {
            return heaviest;
        }
        if (hullFrame.hullMountWeight() > 0f) {
            return heaviestBy(family -> family.slotWeightIn(hullFrame));
        }
        return weaponShare.knowsMountWeights() ? null : heaviestBy(family -> family.shareIn(weaponShare));
    }

    private static float focusWeightOf(NpcWeaponFamily family) {
        return family == NpcWeaponFamily.MISSILE ? MISSILE_FOCUS_WEIGHT : 1f;
    }

    private static boolean outweighs(NpcWeaponFamily family, NpcWeaponShare.MountWeights mounts, NpcWeaponFamily heaviest,
                                     NpcWeaponShare.MountWeights heaviestMounts, NpcHullFrame hullFrame) {
        float[] familyOrder = {mounts.total(), mounts.large(), mounts.medium(),
                family.slotWeightIn(hullFrame) * focusWeightOf(family)};
        float[] heaviestOrder = {heaviestMounts.total(), heaviestMounts.large(), heaviestMounts.medium(),
                heaviest.slotWeightIn(hullFrame) * focusWeightOf(heaviest)};
        for (int rank = 0; rank < familyOrder.length; rank++) {
            if (Math.abs(familyOrder[rank] - heaviestOrder[rank]) > WEIGHT_TOLERANCE) {
                return familyOrder[rank] > heaviestOrder[rank];
            }
        }
        return false;
    }

    private static NpcWeaponFamily heaviestBy(ToDoubleFunction<NpcWeaponFamily> weightOf) {
        NpcWeaponFamily heaviest = null;
        double heaviestWeight = 0d;
        for (NpcWeaponFamily family : GUN_FAMILY_ORDER) {
            double weight = weightOf.applyAsDouble(family) * focusWeightOf(family);
            if (weight > heaviestWeight + WEIGHT_TOLERANCE) {
                heaviest = family;
                heaviestWeight = weight;
            }
        }
        return heaviest;
    }

    private static Frame frameOf(NpcWeaponShare weaponShare, NpcHullFrame hullFrame, boolean hasGuns) {
        int fighterBays = hullFrame.carrierBays();
        if (fighterBays <= 0) {
            return Frame.GUNSHIP;
        }
        if (hullFrame.carrierHint()) {
            return hullFrame.combatHint() && hasGuns ? Frame.BATTLECARRIER : Frame.PURE_CARRIER;
        }
        float gunWeight = hullFrame.hullMountWeight() > 0f ? hullFrame.hullMountWeight() : weaponShare.fittedMountWeight();
        if (gunWeight <= 0f && hasGuns) {
            return Frame.GUNSHIP;
        }
        float bayWeight = fighterBays * BAY_MOUNT_WEIGHT;
        float totalWeight = bayWeight + gunWeight;
        if (bayWeight < CARRIER_BAY_SHARE * totalWeight) {
            return Frame.GUNSHIP;
        }
        return gunWeight >= BATTLECARRIER_GUN_SHARE * totalWeight ? Frame.BATTLECARRIER : Frame.PURE_CARRIER;
    }

    private static Map<NpcDefenceLayer, Float> layersFor(ShipProfile profile, NpcRole role, Random random, boolean balancedLayer) {
        if (NpcRoleFact.PHASE.valueFor(profile, NpcWeaponShare.NONE) > 0f) {
            return Map.of(NpcDefenceLayer.PHASE, PHASE_SHARE_OF_PHASE_LAYER, NpcDefenceLayer.ARMOUR, 1f - PHASE_SHARE_OF_PHASE_LAYER);
        }
        if (NpcRoleFact.SHIELD.valueFor(profile, NpcWeaponShare.NONE) <= 0f) {
            return Map.of(NpcDefenceLayer.ARMOUR, 1f);
        }
        if (balancedLayer) {
            return Map.of(NpcDefenceLayer.SHIELD, NpcLayerBalance.SPLIT_LAYER_SHARE, NpcDefenceLayer.ARMOUR, 1f - NpcLayerBalance.SPLIT_LAYER_SHARE);
        }
        if (!NpcRoleFact.heavilyArmoured(profile)) {
            return Map.of(NpcDefenceLayer.SHIELD, 1f);
        }
        Map<NpcDefenceLayer, Float> weightByLayer = new EnumMap<>(NpcDefenceLayer.class);
        weightByLayer.put(NpcDefenceLayer.SHIELD, roleLean(role, "shield"));
        weightByLayer.put(NpcDefenceLayer.ARMOUR, NpcRoleFact.heavyArmourRatio(profile) * roleLean(role, "armour"));
        NpcDefenceLayer picked = WeightedPick.pick(weightByLayer, random);
        return Map.of(picked == null ? NpcDefenceLayer.SHIELD : picked, 1f);
    }

    private static float roleLean(NpcRole role, String tag) {
        return role == null ? 1f : 1f + Math.max(0f, role.focus().getOrDefault(tag, 0f));
    }

    public Frame frame() {
        return frame;
    }

    public Set<NpcWeaponFamily> focusFamilies() {
        return focusFamilies;
    }

    public Set<NpcDefenceLayer> layers() {
        return layerWeights.keySet();
    }

    public NpcRangeBand band() {
        return band;
    }

    public boolean safetyOverrides() {
        return safetyOverrides;
    }

    public boolean convertedHangar() {
        return convertedHangar;
    }

    public NpcSupplements supplements() {
        return supplements;
    }

    public Map<NpcWeaponFamily, Float> focusShares() {
        Map<NpcWeaponFamily, Float> shareByFamily = new EnumMap<>(NpcWeaponFamily.class);
        float share = focusFamilies.size() > 1 ? BATTLECARRIER_FOCUS_SHARE : MAIN_FOCUS_SHARE;
        focusFamilies.forEach(family -> shareByFamily.put(family, share));
        return shareByFamily;
    }

    public Map<NpcDefenceLayer, Float> layerShares() {
        Map<NpcDefenceLayer, Float> shareByLayer = new EnumMap<>(NpcDefenceLayer.class);
        layerWeights.forEach((layer, weight) -> shareByLayer.put(layer, LAYER_SHARE * weight));
        return shareByLayer;
    }

    public Set<NpcWeaponFamily> focusFamiliesServedBy(SkillType type) {
        Set<NpcWeaponFamily> served = NpcWeaponFamily.servedBy(keysOf(type));
        served.retainAll(focusFamilies);
        return served;
    }

    public Set<NpcDefenceLayer> layersServedBy(SkillType type) {
        Set<NpcDefenceLayer> served = NpcDefenceLayer.servedBy(keysOf(type));
        served.retainAll(layerWeights.keySet());
        return served;
    }

    public FamilyFit familyFit(SkillType type) {
        Set<String> keys = keysOf(type);
        Set<NpcWeaponFamily> families = NpcWeaponFamily.servedBy(keys);
        if (families.isEmpty() || focusFamilies.isEmpty()) {
            return FamilyFit.GENERAL;
        }
        if (!Collections.disjoint(families, focusFamilies)) {
            return FamilyFit.FOCUS;
        }
        if (keys.contains(POINT_DEFENSE_TAG)) {
            return FamilyFit.GENERAL;
        }
        return supplements.serves(families, keys) ? FamilyFit.SUPPLEMENT : FamilyFit.OFF_FOCUS;
    }

    public boolean admitsRole(NpcRole role, NpcWeaponShare weaponShare) {
        if (role == null) {
            return true;
        }
        if (SUPPORT_ROLE.equals(role.id()) && frame != Frame.PURE_CARRIER && weaponShare.pointDefenseShare() < SUPPORT_POINT_DEFENSE_SHARE) {
            return false;
        }
        NpcWeaponFamily leadingFamily = leadingFamilyOf(role);
        return leadingFamily == null || focusFamilies.contains(leadingFamily);
    }

    private static NpcWeaponFamily leadingFamilyOf(NpcRole role) {
        String strongestTag = null;
        float strongestWeight = 0f;
        for (Map.Entry<String, Float> entry : role.focus().entrySet()) {
            if (entry.getValue() > strongestWeight) {
                strongestWeight = entry.getValue();
                strongestTag = entry.getKey();
            }
        }
        for (NpcWeaponFamily family : NpcWeaponFamily.values()) {
            if (family.tag().equals(strongestTag)) {
                return family;
            }
        }
        return null;
    }

    public boolean anchorsOn(SkillType payoffType) {
        FamilyFit familyFit = familyFit(payoffType);
        return (familyFit == FamilyFit.FOCUS || familyFit == FamilyFit.GENERAL) && layerFit(payoffType) != Fit.OFF;
    }

    public boolean serves(SkillType type, NpcDefenceLayer layer) {
        return NpcDefenceLayer.servedBy(keysOf(type)).contains(layer);
    }

    public boolean lacksLayerFor(SkillType type) {
        Set<NpcDefenceLayer> neededLayers = NpcDefenceLayer.servedBy(NpcNodeTags.layersOf(type));
        return !layerWeights.isEmpty() && !layerWeights.keySet().containsAll(neededLayers);
    }

    public Fit layerFit(SkillType type) {
        Set<NpcDefenceLayer> layers = NpcDefenceLayer.servedBy(keysOf(type));
        if (layers.isEmpty() || layerWeights.isEmpty()) {
            return Fit.NEUTRAL;
        }
        return Collections.disjoint(layers, layerWeights.keySet()) ? Fit.OFF : Fit.ON;
    }

    public Fit bandFit(SkillType type) {
        if (band == NpcRangeBand.NONE || type == null) {
            return Fit.NEUTRAL;
        }
        Map<String, Float> npcTags = NpcNodeTags.of(type);
        if (npcTags.getOrDefault(band.npcTag(), 0f) > 0f) {
            return Fit.ON;
        }
        return npcTags.getOrDefault(band.opposite().npcTag(), 0f) > 0f ? Fit.OFF : Fit.NEUTRAL;
    }

    private Set<String> keysOf(SkillType type) {
        if (type == null) {
            return Set.of();
        }
        return keysByTypeId.computeIfAbsent(type.getId(), typeId -> NpcMomentum.linkKeys(type));
    }

    public String describe() {
        StringJoiner focus = new StringJoiner("+");
        focusFamilies.forEach(family -> focus.add(family.tag()));
        StringJoiner layers = new StringJoiner("+");
        layerWeights.keySet().forEach(layer -> layers.add(layer.name().toLowerCase()));
        String bandText = band == NpcRangeBand.NONE ? "no band" : band.name().toLowerCase();
        return frame.name().toLowerCase() + " " + (focusFamilies.isEmpty() ? "no focus" : focus) + " / " + layers + " / " + bandText
                + (safetyOverrides ? " / safety overrides" : "") + (convertedHangar ? " / converted hangar" : "")
                + (supplements.isEmpty() ? "" : " / supplements " + supplements.describe());
    }
}
