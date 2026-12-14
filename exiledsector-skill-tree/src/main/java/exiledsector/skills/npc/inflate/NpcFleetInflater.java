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
import com.fs.starfarer.api.plugins.AutofitPlugin.AvailableWeapon;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class NpcFleetInflater extends DefaultFleetInflater {

    static final String FITTED_TAG = "exiledSector_npcFitted";

    private transient NpcWeaponStep weaponStep;
    private transient FleetMemberAPI memberToFitAlone;
    private transient FleetMemberAPI phaseMember;
    private transient boolean fittingMainHull;
    private transient List<AvailableWeapon> unorderedPalette;
    private transient FleetMemberAPI paletteMember;
    private transient List<AvailableWeapon> orderedPalette;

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

    @Override
    public void inflate(CampaignFleetAPI fleet) {
        List<FleetMemberAPI> members = fleet.getFleetData().getMembersListCopy();
        List<FleetMemberAPI> fitting = memberToFitAlone != null ? List.of(memberToFitAlone) : membersAwaitingFit(fleet);
        Map<FleetMemberAPI, ShipVariantAPI> setAside = forcesAutofit(fleet) ? Map.of() : setAsideAllBut(members, fitting, isPlayerFaction(fleet));
        weaponStep = NpcWeaponStep.appliesTo(fleet, p == null ? null : p.factionId) ? NpcWeaponStep.start(fleet) : null;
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
            weaponStep.offerPalette(currMember, palette);
            orderedPalette = NpcWeaponPalette.ordered(palette, currentShipFit().paletteBiases());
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
        boolean fleetComplete = memberToFitAlone == null;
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
            weaponStep.splash(fitting, faction, getQuality(), p);
            weaponStep.finishFits(fitting);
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
        FactionAPI faction = p != null && p.factionId != null && Global.getSector() != null ? Global.getSector().getFaction(p.factionId) : fleet.getFaction();
        return faction != null && faction.isPlayerFaction();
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
