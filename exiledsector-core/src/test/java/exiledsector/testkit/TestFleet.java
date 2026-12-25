package exiledsector.testkit;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.FactionDoctrineAPI;
import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.campaign.FleetInflater;
import com.fs.starfarer.api.campaign.listeners.FleetInflationListener;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.campaign.rules.Memory;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;

public final class TestFleet {

    private final List<FleetMemberAPI> members = new ArrayList<>();
    private String factionId = "independent";
    private String name = "Test Fleet";
    private boolean playerFleet;
    private PersonAPI commander;
    private Integer doctrineAggression;

    private TestFleet() {
    }

    public static TestFleet fleet() {
        return new TestFleet();
    }

    public static CampaignFleetAPI of(FleetMemberAPI... members) {
        return fleet().members(members).build();
    }

    public static void inflatesThrough(CampaignFleetAPI fleet, FleetInflater inflater, FleetInflationListener... listeners) {
        AtomicReference<Boolean> inflated = new AtomicReference<>();
        AtomicReference<FleetInflater> attached = new AtomicReference<>(inflater);
        when(fleet.getInflater()).thenAnswer(call -> attached.get());
        doAnswer(call -> {
            attached.set(call.getArgument(0));
            return null;
        }).when(fleet).setInflater(any());
        when(fleet.isInflated()).thenAnswer(call -> Boolean.TRUE.equals(inflated.get()));
        doAnswer(call -> {
            inflated.set(call.getArgument(0));
            return null;
        }).when(fleet).setInflated(any());
        doAnswer(call -> {
            FleetInflater current = attached.get();
            if (current != null && inflated.get() == null) {
                current.inflate(fleet);
                for (FleetInflationListener listener : listeners) {
                    listener.reportFleetInflated(fleet, current);
                }
                if (current.removeAfterInflating()) {
                    attached.set(null);
                }
                inflated.set(true);
            }
            return null;
        }).when(fleet).inflateIfNeeded();
    }

    public TestFleet members(FleetMemberAPI... fleetMembers) {
        members.addAll(List.of(fleetMembers));
        return this;
    }

    public TestFleet faction(String factionId) {
        this.factionId = factionId;
        return this;
    }

    public TestFleet aggression(int aggression) {
        this.doctrineAggression = aggression;
        return this;
    }

    public TestFleet name(String name) {
        this.name = name;
        return this;
    }

    public TestFleet player() {
        this.playerFleet = true;
        return this;
    }

    public TestFleet commander(PersonAPI commander) {
        this.commander = commander;
        return this;
    }

    public CampaignFleetAPI build() {
        CampaignFleetAPI fleet = TestMocks.mock(CampaignFleetAPI.class);
        FleetDataAPI fleetData = TestMocks.mock(FleetDataAPI.class);
        FactionAPI faction = TestMocks.mock(FactionAPI.class);
        MemoryAPI memory = new Memory();
        CargoAPI cargo = TestMocks.mock(CargoAPI.class);
        when(fleet.getFleetData()).thenReturn(fleetData);
        when(fleetData.getFleet()).thenReturn(fleet);
        when(fleetData.getMembersListCopy()).thenAnswer(call -> new ArrayList<>(members));
        when(fleetData.getMembersInPriorityOrder()).thenAnswer(call -> new ArrayList<>(members));
        when(fleetData.getCombatReadyMembersListCopy()).thenAnswer(call -> new ArrayList<>(members));
        when(fleetData.getMembersListWithFightersCopy()).thenAnswer(call -> new ArrayList<>(members));
        when(fleetData.getNumMembers()).thenAnswer(call -> members.size());
        doAnswer(call -> {
            FleetMemberAPI added = call.getArgument(0);
            members.add(added);
            when(added.getFleetData()).thenReturn(fleetData);
            return null;
        }).when(fleetData).addFleetMember(any(FleetMemberAPI.class));
        doAnswer(call -> members.remove(call.<FleetMemberAPI>getArgument(0))).when(fleetData).removeFleetMember(any(FleetMemberAPI.class));
        when(fleet.getMembersWithFightersCopy()).thenAnswer(call -> new ArrayList<>(members));
        when(faction.getId()).thenReturn(factionId);
        when(fleet.getFaction()).thenReturn(faction);
        if (doctrineAggression != null) {
            FactionDoctrineAPI doctrine = TestMocks.mock(FactionDoctrineAPI.class);
            when(doctrine.getAggression()).thenReturn(doctrineAggression);
            when(faction.getDoctrine()).thenReturn(doctrine);
        }
        when(fleet.getName()).thenReturn(name);
        when(fleet.isPlayerFleet()).thenReturn(playerFleet);
        when(fleet.getMemoryWithoutUpdate()).thenReturn(memory);
        when(fleet.getMemory()).thenReturn(memory);
        when(fleet.getCargo()).thenReturn(cargo);
        when(fleet.getCommander()).thenReturn(commander);
        Set<String> tags = new LinkedHashSet<>();
        when(fleet.hasTag(anyString())).thenAnswer(call -> tags.contains(call.<String>getArgument(0)));
        doAnswer(call -> tags.add(call.getArgument(0))).when(fleet).addTag(anyString());
        doAnswer(call -> tags.remove(call.<String>getArgument(0))).when(fleet).removeTag(anyString());
        when(fleet.getTags()).thenAnswer(call -> new ArrayList<>(tags));
        members.forEach(member -> when(member.getFleetData()).thenReturn(fleetData));
        return fleet;
    }
}
