package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.fleets.DefaultFleetInflater;
import com.fs.starfarer.api.impl.campaign.fleets.DefaultFleetInflaterParams;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import com.fs.starfarer.api.plugins.AutofitPlugin.AvailableWeapon;
import exiledsector.FleetMembers;
import exiledsector.GameSpecs;
import exiledsector.skills.npc.grant.NpcGrants;
import exiledsector.skills.npc.flux.NpcFluxFit;
import exiledsector.skills.npc.splash.NpcSplashStops;
import exiledsector.skills.tags.ShipProfile;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

public class NpcFleetInflater extends DefaultFleetInflater {

    static final String FITTED_TAG = "exiledSector_npcFitted";

    private transient NpcWeaponStep weaponStep;
    private transient FleetMemberAPI memberToFitAlone;
    private transient FleetMemberAPI phaseMember;
    private transient boolean fittingMainHull;
    private transient List<AvailableWeapon> unorderedPalette;
    private transient FleetMemberAPI paletteMember;
    private transient List<AvailableWeapon> orderedPalette;
    private transient NpcKindredPalette kindredPalette;
    private transient NpcPlanWeapons planWeapons;

    public NpcFleetInflater(DefaultFleetInflaterParams params) {
        super(params);
    }

    public boolean fitNextMember(CampaignFleetAPI fleet) {
        if (fleet.isInflated()) {
            return true;
        }
        List<FleetMemberAPI> awaitingFit = membersAwaitingFit(fleet);
        if (awaitingFit.size() <= 1 || forcesAutofit(fleet)) {
            fleet.inflateIfNeeded();
            return true;
        }
        memberToFitAlone = awaitingFit.get(0);
        try {
            inflate(fleet);
        } finally {
            memberToFitAlone = null;
        }
        return false;
    }

    public boolean fitsThroughWeaponStep(CampaignFleetAPI fleet) {
        return NpcWeaponStep.appliesTo(fleet, p == null ? null : p.factionId);
    }

    public boolean canRefitAlone(CampaignFleetAPI fleet, FleetMemberAPI member) {
        ShipVariantAPI variant = member.getVariant();
        return !forcesAutofit(fleet) && variant != null && variant.getOriginalVariant() != null && member.getHullSpec() != null
                && autofits(member, isPlayerFaction(fleet));
    }

    public List<WeaponSpecAPI> knownWeapons(CampaignFleetAPI fleet) {
        FactionAPI faction = paletteFaction(fleet);
        Set<String> knownWeaponIds = faction == null ? null : faction.getKnownWeapons();
        if (knownWeaponIds == null) {
            return List.of();
        }
        Integer maxTier = NpcInflaterMaxTier.of(p);
        Long timestamp = p == null ? null : p.timestamp;
        List<WeaponSpecAPI> known = new ArrayList<>();
        for (String weaponId : new TreeSet<>(knownWeaponIds)) {
            WeaponSpecAPI weapon = faction.isWeaponKnownAt(weaponId, timestamp) ? GameSpecs.weaponOrNull(weaponId) : null;
            if (weapon != null && (maxTier == null || weapon.getTier() <= maxTier) && !NpcSplashStops.stops(weapon)) {
                known.add(weapon);
            }
        }
        if (fitsThroughWeaponStep(fleet)) {
            Set<String> listedIds = new TreeSet<>(knownWeaponIds);
            NpcWeaponStep weaponStep = NpcWeaponStep.start(fleet);
            NpcPlanWeapons fleetPlanWeapons = weaponStep.planWeapons(faction, getQuality(), p);
            known.removeIf(weapon -> fleetPlanWeapons.keepsOut(weapon.getWeaponId()));
            weaponStep.kindredPalette(faction, getQuality(), p).all().stream()
                    .filter(kindred -> listedIds.add(kindred.getWeaponId())).forEach(known::add);
            fleetPlanWeapons.added().stream().filter(planned -> listedIds.add(planned.getWeaponId())).forEach(known::add);
        }
        return known;
    }

    public static boolean fitsAsymmetric(CampaignFleetAPI fleet, FleetMemberAPI member) {
        return NpcWeaponStep.start(fleet).fitFor(member).asymmetric();
    }

    public static NpcOrdnance ordnanceOf(CampaignFleetAPI fleet) {
        return new NpcCommanderOrdnance(fleet.getCommander());
    }

    public static boolean everyShipAutomated(CampaignFleetAPI fleet) {
        List<FleetMemberAPI> members = FleetMembers.of(fleet);
        for (FleetMemberAPI member : members) {
            if (member.getVariant() == null || !ShipProfile.automated(member.getVariant())) {
                return false;
            }
        }
        return !members.isEmpty();
    }

    public static NpcFluxFit rebuiltFluxFit(CampaignFleetAPI fleet, FleetMemberAPI member) {
        if (!(fleet.getInflater() instanceof NpcFleetInflater inflater) || !inflater.fitsThroughWeaponStep(fleet) || !fittedHere(fleet, member)) {
            return null;
        }
        return NpcWeaponStep.start(fleet).rebuiltFluxFit(member, inflater.knownWeapons(fleet));
    }

    private static boolean fittedHere(CampaignFleetAPI fleet, FleetMemberAPI member) {
        ShipVariantAPI variant = member.getVariant();
        String hullVariantId = variant == null ? null : variant.getHullVariantId();
        return hullVariantId != null && fleet.getId() != null && hullVariantId.startsWith(fleet.getId() + "_") && member.getHullSpec() != null
                && autofits(member, false);
    }

    public void refit(CampaignFleetAPI fleet, FleetMemberAPI member) {
        memberToFitAlone = member;
        try {
            inflate(fleet);
        } finally {
            memberToFitAlone = null;
        }
        NpcGrants.installSkillTreeHullMod(fleet);
    }

    @Override
    public void inflate(CampaignFleetAPI fleet) {
        List<FleetMemberAPI> members = fleet.getFleetData().getMembersListCopy();
        List<FleetMemberAPI> fitting = memberToFitAlone != null ? List.of(memberToFitAlone) : membersAwaitingFit(fleet);
        Map<FleetMemberAPI, ShipVariantAPI> setAside = forcesAutofit(fleet) ? Map.of() : setAsideAllBut(members, fitting, isPlayerFaction(fleet));
        weaponStep = NpcWeaponStep.appliesTo(fleet, p == null ? null : p.factionId) ? NpcWeaponStep.startFitting(fleet) : null;
        try {
            try {
                fitMembers(fleet);
            } finally {
                setAside.forEach((member, variant) -> member.setVariant(variant, false, false));
            }
            finishFits(fleet, members, fitting);
        } finally {
            clearFitState();
        }
    }

    protected void fitMembers(CampaignFleetAPI fleet) {
        super.inflate(fleet);
    }

    @Override
    public List<String> getAvailableHullmods() {
        if (!fitsThroughWeaponStep()) {
            return super.getAvailableHullmods();
        }
        return new ArrayList<>(currentShipFit().offeredHullMods().all());
    }

    @Override
    public boolean isPlayerCampaignRefit() {
        return fitsThroughWeaponStep();
    }

    @Override
    public boolean canAddRemoveHullmodInPlayerCampaignRefit(String modId) {
        return !fitsThroughWeaponStep() || currentShipFit().offeredHullMods().offers(modId, isFittingMainHull());
    }

    @Override
    public void syncUIWithVariant(ShipVariantAPI variant) {
        super.syncUIWithVariant(variant);
        if (variant != null && variant == currVariant) {
            phaseMember = currMember;
            fittingMainHull = true;
            if (fitsThroughWeaponStep()) {
                weaponStep.fitSafetyOverrides(currMember, variant);
                weaponStep.fitConvertedHangar(currMember, variant, getAvailableFighters(), faction);
            }
        }
    }

    @Override
    public List<AvailableWeapon> getAvailableWeapons() {
        List<AvailableWeapon> palette = super.getAvailableWeapons();
        if (!fitsThroughWeaponStep() || palette == null) {
            return palette;
        }
        if (palette != unorderedPalette || currMember != paletteMember) {
            unorderedPalette = palette;
            paletteMember = currMember;
            orderedPalette = NpcWeaponPalette.ordered(planWeapons().applyTo(kindredPalette().addTo(palette, currMember)), currentShipFit().paletteBiases());
            weaponStep.offerPalette(currMember, orderedPalette);
        }
        return orderedPalette;
    }

    List<FleetMemberAPI> membersAwaitingFit(CampaignFleetAPI fleet) {
        boolean forceAutofit = forcesAutofit(fleet);
        boolean playerFaction = isPlayerFaction(fleet);
        List<FleetMemberAPI> awaitingFit = new ArrayList<>();
        for (FleetMemberAPI member : fleet.getFleetData().getMembersListCopy()) {
            ShipVariantAPI variant = member.getVariant();
            boolean fitted = variant != null && variant.hasTag(FITTED_TAG);
            if (!fitted && (forceAutofit || autofits(member, playerFaction))) {
                awaitingFit.add(member);
            }
        }
        return awaitingFit;
    }

    private static Map<FleetMemberAPI, ShipVariantAPI> setAsideAllBut(List<FleetMemberAPI> members, List<FleetMemberAPI> fitting,
                                                                      boolean playerFaction) {
        Map<FleetMemberAPI, ShipVariantAPI> setAside = new IdentityHashMap<>();
        for (FleetMemberAPI member : members) {
            ShipVariantAPI variant = member.getVariant();
            if (fitting.contains(member) || variant == null || !autofits(member, playerFaction)) {
                continue;
            }
            ShipVariantAPI skipped = variant.clone();
            skipped.addTag(Tags.TAG_NO_AUTOFIT);
            setAside.put(member, variant);
            member.setVariant(skipped, false, false);
        }
        return setAside;
    }

    private void finishFits(CampaignFleetAPI fleet, List<FleetMemberAPI> members, List<FleetMemberAPI> fitting) {
        boolean fleetComplete = memberToFitAlone == null || fleet.isInflated();
        for (int memberIndex = 0; memberIndex < members.size(); memberIndex++) {
            FleetMemberAPI member = members.get(memberIndex);
            ShipVariantAPI variant = member.getVariant();
            if (variant == null) {
                continue;
            }
            if (fitting.contains(member)) {
                variant.setHullVariantId(fleet.getId() + "_" + memberIndex);
            }
            if (fleetComplete) {
                variant.removeTag(FITTED_TAG);
            } else if (fitting.contains(member)) {
                variant.addTag(FITTED_TAG);
            }
        }
        if (weaponStep != null) {
            weaponStep.recordSlots(fitting);
            weaponStep.varyBetweenShips(fitting);
            weaponStep.splash(fitting, faction, getQuality(), p);
            weaponStep.finishFits(fitting, faction);
            fleet.getFleetData().setSyncNeeded();
            fleet.getFleetData().syncIfNeeded();
        }
    }

    private void clearFitState() {
        weaponStep = null;
        phaseMember = null;
        fittingMainHull = false;
        unorderedPalette = null;
        paletteMember = null;
        orderedPalette = null;
        kindredPalette = null;
        planWeapons = null;
    }

    private NpcKindredPalette kindredPalette() {
        if (kindredPalette == null) {
            kindredPalette = weaponStep.kindredPalette(faction, getQuality(), p);
        }
        return kindredPalette;
    }

    private NpcPlanWeapons planWeapons() {
        if (planWeapons == null) {
            planWeapons = weaponStep.planWeapons(faction, getQuality(), p);
        }
        return planWeapons;
    }

    private boolean isFittingMainHull() {
        if (phaseMember != currMember) {
            phaseMember = currMember;
            fittingMainHull = false;
        }
        return fittingMainHull;
    }

    private boolean fitsThroughWeaponStep() {
        return weaponStep != null && currMember != null;
    }

    private NpcWeaponStep.ShipFit currentShipFit() {
        return weaponStep.fitFor(currMember);
    }

    private boolean isPlayerFaction(CampaignFleetAPI fleet) {
        FactionAPI faction = paletteFaction(fleet);
        return faction != null && faction.isPlayerFaction();
    }

    private FactionAPI paletteFaction(CampaignFleetAPI fleet) {
        return p != null && p.factionId != null && Global.getSector() != null ? Global.getSector().getFaction(p.factionId) : fleet.getFaction();
    }

    private static boolean forcesAutofit(CampaignFleetAPI fleet) {
        return fleet.getMemoryWithoutUpdate() != null && fleet.getMemoryWithoutUpdate().getBoolean(MemFlags.MEMORY_KEY_FORCE_AUTOFIT_ON_NO_AUTOFIT_SHIPS);
    }

    private static boolean autofits(FleetMemberAPI member, boolean playerFaction) {
        Set<String> skipTags = playerFaction ? Set.of(Tags.TAG_NO_AUTOFIT) : Set.of(Tags.TAG_NO_AUTOFIT, Tags.TAG_NO_AUTOFIT_UNLESS_PLAYER);
        for (String skipTag : skipTags) {
            if (member.getHullSpec().hasTag(skipTag) || member.getVariant() != null && member.getVariant().hasTag(skipTag)) {
                return false;
            }
        }
        return true;
    }
}
