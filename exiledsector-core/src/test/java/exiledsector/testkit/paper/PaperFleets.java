package exiledsector.testkit.paper;

import java.util.ArrayList;
import java.util.List;

public final class PaperFleets {

    private PaperFleets() {
    }

    public static float deploymentPoints(List<PaperShip> fleet) {
        float total = 0f;
        for (PaperShip ship : fleet) {
            total += ship.deploymentPoints();
        }
        return total;
    }

    public static List<PaperShip> scaledTo(List<PaperShip> fleet, float targetPoints) {
        List<PaperShip> scaled = new ArrayList<>();
        if (fleet.isEmpty()) {
            return scaled;
        }
        float points = 0f;
        for (int index = 0; ; index++) {
            PaperShip ship = fleet.get(index % fleet.size());
            float withShip = points + ship.deploymentPoints();
            if (!scaled.isEmpty() && Math.abs(withShip - targetPoints) >= Math.abs(points - targetPoints)) {
                return scaled;
            }
            scaled.add(ship.renamed(ship.name() + "#" + (index / fleet.size() + 1)));
            points = withShip;
        }
    }
}
