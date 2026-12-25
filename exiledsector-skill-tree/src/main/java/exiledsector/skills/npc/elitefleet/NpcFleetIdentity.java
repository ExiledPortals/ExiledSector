package exiledsector.skills.npc.elitefleet;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.FleetInflater;
import com.fs.starfarer.api.campaign.listeners.FleetEventListener;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.impl.campaign.econ.impl.LionsGuardHQ;
import com.fs.starfarer.api.impl.campaign.fleets.DefaultFleetInflaterParams;
import com.fs.starfarer.api.impl.campaign.fleets.PersonalFleetScript;
import com.fs.starfarer.api.impl.campaign.ids.Factions;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import com.fs.starfarer.api.impl.campaign.intel.events.SindrianDiktatHostileActivityFactor;
import com.fs.starfarer.api.impl.campaign.intel.events.TriTachyonHostileActivityFactor;
import com.fs.starfarer.api.impl.campaign.intel.group.KnightsOfLuddTakeoverExpedition;
import com.fs.starfarer.api.impl.campaign.intel.group.PerseanLeagueBlockade;
import com.fs.starfarer.api.impl.campaign.intel.group.PerseanLeaguePunitiveExpedition;
import com.fs.starfarer.api.impl.campaign.intel.group.SindrianDiktatPunitiveExpedition;
import com.fs.starfarer.api.impl.campaign.intel.group.TTMercenaryAttack;
import com.fs.starfarer.api.impl.campaign.missions.hub.MissionFleetAutoDespawn;
import exiledsector.fleet.FleetDifficulties;
import exiledsector.fleet.FleetFactions;
import exiledsector.skills.npc.level.NpcBounties;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;

public final class NpcFleetIdentity {

    static final Set<String> FACTIONS_NAMED_IN_FULL = Set.of(Factions.LIONS_GUARD);
    private static final String LEAGUE_ENFORCER_FLAG = "$leagueEnforcer";
    private static final String HEGEMONY_INVESTIGATOR_FLAG = "$hegemonyInvestigator";
    private static final String SACRED_PROTECTOR_FLAG = "$sacredProtectors";
    static final List<String> SET_PIECE_FLAGS = List.of(MemFlags.ENTITY_MISSION_IMPORTANT, MemFlags.MEMORY_KEY_WAR_FLEET, MemFlags.MEMORY_KEY_RAIDER,
            PerseanLeagueBlockade.ARMADA, PerseanLeagueBlockade.SUPPLY, PerseanLeagueBlockade.GENERIC, PerseanLeaguePunitiveExpedition.PLPE_FLEET,
            SindrianDiktatPunitiveExpedition.SDPE_FLEET, TTMercenaryAttack.TTMA_FLEET, TTMercenaryAttack.TTMA_COMMAND,
            KnightsOfLuddTakeoverExpedition.KOLT_FLEET, KnightsOfLuddTakeoverExpedition.ARMADA, LEAGUE_ENFORCER_FLAG, HEGEMONY_INVESTIGATOR_FLAG,
            SACRED_PROTECTOR_FLAG);
    static final Set<String> FLAGS_OF_FLEETS_WITH_ORDINARY_COMMANDERS = Set.of(MemFlags.MEMORY_KEY_WAR_FLEET, MemFlags.MEMORY_KEY_RAIDER);

    private NpcFleetIdentity() {
    }

    private static List<String> crisisFlags() {
        return List.of(SindrianDiktatHostileActivityFactor.RAIDER_FLEET, TriTachyonHostileActivityFactor.COMMERCE_RAIDER_FLEET);
    }

    public static String planFactionIdOf(CampaignFleetAPI fleet) {
        if (isLionsGuard(fleet)) {
            return Factions.LIONS_GUARD;
        }
        FleetInflater inflater = fleet.getInflater();
        if (inflater != null && inflater.getParams() instanceof DefaultFleetInflaterParams params && params.factionId != null) {
            return params.factionId;
        }
        return FleetFactions.realFactionIdOf(fleet);
    }

    static boolean isLionsGuard(CampaignFleetAPI fleet) {
        if (Factions.LIONS_GUARD.equals(fleet.getFaction().getId())) {
            return true;
        }
        List<FleetEventListener> listeners = fleet.getEventListeners();
        return listeners != null && listeners.stream().anyMatch(LionsGuardHQ.class::isInstance);
    }

    static boolean hasOwnIdentity(CampaignFleetAPI fleet, MemoryAPI memory) {
        boolean flagged = Stream.concat(SET_PIECE_FLAGS.stream(), crisisFlags().stream()).filter(Objects::nonNull).anyMatch(memory::getBoolean);
        boolean chartFleet = FleetDifficulties.levelSeed(memory) != null || FleetDifficulties.levelRange(memory) != null
                || FleetDifficulties.commanderIntent(memory) != null;
        return flagged || chartFleet || fleet.hasScriptOfClass(MissionFleetAutoDespawn.class) || isPersonalFleet(fleet) || NpcBounties.find(fleet) != null;
    }

    public static boolean keepsItsCommander(CampaignFleetAPI fleet, MemoryAPI memory) {
        boolean setPiece = SET_PIECE_FLAGS.stream().filter(flag -> flag != null && !FLAGS_OF_FLEETS_WITH_ORDINARY_COMMANDERS.contains(flag))
                .anyMatch(memory::getBoolean);
        return setPiece || fleet.hasScriptOfClass(MissionFleetAutoDespawn.class) || isPersonalFleet(fleet) || NpcBounties.find(fleet) != null;
    }

    private static boolean isPersonalFleet(CampaignFleetAPI fleet) {
        List<FleetEventListener> listeners = fleet.getEventListeners();
        return listeners != null && listeners.stream().anyMatch(PersonalFleetScript.class::isInstance);
    }

    static boolean hasVanillaName(CampaignFleetAPI fleet, MemoryAPI memory) {
        String fleetType = memory.getString(MemFlags.MEMORY_KEY_FLEET_TYPE);
        FactionAPI namingFaction = isLionsGuard(fleet) ? Global.getSector().getFaction(Factions.LIONS_GUARD) : fleet.getFaction();
        String vanillaName = fleetType == null || fleetType.isEmpty() || namingFaction == null ? null : namingFaction.getFleetTypeName(fleetType);
        return vanillaName != null && vanillaName.equals(fleet.getName());
    }
}
