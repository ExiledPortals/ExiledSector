package exiledsector.compat;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

public final class IndustrialEvolutionHeldShips {

    static final String COURIER_SHIPMENT_CLASS = "indevo.industries.courierport.listeners.Shipment";
    static final String RELIC_LATTICE_MANAGER_CLASS = "indevo.industries.orbitalworks.scripts.OrbitalWorksSlotManager";
    static final String RELIC_LATTICE_JOB_CLASS = "indevo.industries.orbitalworks.data.OrbitalWorksSlotJob";
    static final String ENGINEERING_ANNEX_CLASS = "indevo.industries.ratsettlement.facility.EngineeringAnnex";
    static final List<String> TESTED_VERSIONS = List.of("4.1.b", "5.0.b");
    public static final CompatTarget TARGET = new CompatTarget("Industrial Evolution ship holders", List.of(IndustrialEvolutionCompat.MOD_ID),
            TESTED_VERSIONS, IndustrialEvolutionHeldShips::missingFeatures);

    private static final String UNREADABLE_WARNING = "Industrial Evolution changed where it keeps ships it holds for the player, "
            + "so their socketed items may be returned while the ships are away: ";
    private static final PrivateField<Object> SHIPMENT_CARGO = PrivateField.named(COURIER_SHIPMENT_CLASS, "cargo", CargoAPI.class,
            UNREADABLE_WARNING + "Courier Port shipments");
    private static final PrivateField<Object> RELIC_LATTICE_JOBS = PrivateField.named(RELIC_LATTICE_MANAGER_CLASS, "jobs", List.class,
            UNREADABLE_WARNING + "Relic Lattice works");
    private static final PrivateField<Object> RELIC_LATTICE_JOB_SHIP = PrivateField.named(RELIC_LATTICE_JOB_CLASS, "member", FleetMemberAPI.class,
            UNREADABLE_WARNING + "Relic Lattice works");
    private static final PrivateField<Object> ANNEX_DROP_OFF = PrivateField.named(ENGINEERING_ANNEX_CLASS, "dropOff", CargoAPI.class,
            UNREADABLE_WARNING + "the Engineering Annex queue");

    private IndustrialEvolutionHeldShips() {
    }

    public static List<FleetMemberAPI> heldShips() {
        if (!TARGET.isEnabled() || Global.getSector() == null) {
            return List.of();
        }
        return heldShips(Global.getSector().getListenerManager().getListeners(Object.class));
    }

    static List<FleetMemberAPI> heldShips(Collection<?> listeners) {
        List<FleetMemberAPI> heldShips = new ArrayList<>();
        for (Object listener : listeners) {
            switch (listener.getClass().getName()) {
                case COURIER_SHIPMENT_CLASS -> addStoredShips(SHIPMENT_CARGO.read(listener), heldShips);
                case ENGINEERING_ANNEX_CLASS -> addStoredShips(ANNEX_DROP_OFF.read(listener), heldShips);
                case RELIC_LATTICE_MANAGER_CLASS -> addRelicLatticeShips(RELIC_LATTICE_JOBS.read(listener), heldShips);
                default -> {
                }
            }
        }
        return heldShips;
    }

    private static void addStoredShips(Object cargo, List<FleetMemberAPI> heldShips) {
        if (cargo instanceof CargoAPI storedCargo && storedCargo.getMothballedShips() != null) {
            heldShips.addAll(storedCargo.getMothballedShips().getMembersListCopy());
        }
    }

    private static void addRelicLatticeShips(Object jobs, List<FleetMemberAPI> heldShips) {
        if (!(jobs instanceof List<?> jobList)) {
            return;
        }
        for (Object job : List.copyOf(jobList)) {
            if (RELIC_LATTICE_JOB_SHIP.read(job) instanceof FleetMemberAPI member) {
                heldShips.add(member);
            }
        }
    }

    static List<String> missingFeatures() {
        List<String> missing = new ArrayList<>();
        if (!SHIPMENT_CARGO.reachable()) {
            missing.add("Shipment.cargo, used to keep the socketed items of ships on Courier Port shipments");
        }
        if (classExists(RELIC_LATTICE_MANAGER_CLASS) && !(RELIC_LATTICE_JOBS.reachable() && RELIC_LATTICE_JOB_SHIP.reachable())) {
            missing.add("OrbitalWorksSlotManager.jobs and OrbitalWorksSlotJob.member, used to keep the socketed items of ships in Relic Lattice works");
        }
        if (classExists(ENGINEERING_ANNEX_CLASS) && !ANNEX_DROP_OFF.reachable()) {
            missing.add("EngineeringAnnex.dropOff, used to keep the socketed items of ships queued at an Engineering Annex");
        }
        return missing;
    }

    private static boolean classExists(String className) {
        try {
            Class.forName(className, false, IndustrialEvolutionHeldShips.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException | LinkageError e) {
            return false;
        }
    }
}
