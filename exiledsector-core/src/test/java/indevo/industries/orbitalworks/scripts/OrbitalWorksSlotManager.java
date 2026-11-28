package indevo.industries.orbitalworks.scripts;

import indevo.industries.orbitalworks.data.OrbitalWorksSlotJob;

import java.util.ArrayList;
import java.util.List;

public class OrbitalWorksSlotManager {

    private final List<OrbitalWorksSlotJob> jobs = new ArrayList<>();

    public void start(OrbitalWorksSlotJob job) {
        jobs.add(job);
    }
}
