package exiledsector.harness;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.CombatFleetManagerAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.mission.FleetSide;
import org.lwjgl.util.vector.Vector2f;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class SpawnFleetStep implements HarnessStep {

    private static final Vector2f SIMULATOR_PLAYER_START = new Vector2f(0f, -1500f);

    private final FleetSide side;
    private final float distance;

    SpawnFleetStep(FleetSide side, float distance) {
        this.side = side;
        this.distance = distance;
    }

    @Override
    public String name() {
        return "spawnFleet for the " + side.name().toLowerCase(Locale.ROOT) + " side";
    }

    @Override
    public StepOutcome advance(StepContext context) {
        CombatEngineAPI engine = SimulatorAccess.combat();
        if (engine == null) {
            return StepOutcome.failed("spawnFleet only works in combat; run npcFleet, then a simulate step first");
        }
        CampaignFleetAPI npcFleet = HarnessNpcFleet.last();
        if (npcFleet == null) {
            return StepOutcome.failed("no npcFleet step ran before spawnFleet");
        }
        ShipAPI playerShip = engine.getPlayerShip();
        Vector2f centre = new Vector2f(playerShip == null ? SIMULATOR_PLAYER_START : playerShip.getLocation());
        boolean enemySide = side == FleetSide.ENEMY;
        List<FleetMemberAPI> members = npcFleet.getFleetData().getMembersListCopy();
        List<String> spawned = new ArrayList<>();
        for (int index = 0; index < members.size(); index++) {
            Vector2f location = SpawnStep.spawnLocation(centre, enemySide, distance, index, members.size());
            float facing = enemySide ? SpawnStep.FACING_DOWN : SpawnStep.FACING_UP;
            FleetMemberAPI member = members.get(index);
            String statusBefore = moduleStatus(member) + " owner " + member.getOwner();
            CombatFleetManagerAPI fleetManager = engine.getFleetManager(side);
            member.setOwner(fleetManager.getOwner());
            member.updateStats();
            member.getStatus().repairFully();
            fleetManager.addToReserves(member);
            ShipAPI ship = fleetManager.spawnFleetMember(member, location, facing, 0f);
            if (ship == null) {
                return StepOutcome.failed("the game spawned nothing for member " + index + (spawned.isEmpty() ? "" : " after " + String.join(", ", spawned)));
            }
            spawned.add(index + ": " + CombatShips.describe(ship) + " with " + ship.getChildModulesCopy().size() + " of "
                    + member.getVariant().getStationModules().size() + " modules, module status before repair " + statusBefore);
        }
        return StepOutcome.passed("spawned " + String.join(", ", spawned));
    }

    private static String moduleStatus(FleetMemberAPI member) {
        List<String> modules = new ArrayList<>();
        for (int moduleIndex = 1; moduleIndex <= member.getVariant().getStationModules().size(); moduleIndex++) {
            modules.add(String.format(Locale.ROOT, "%s%.2f", member.getStatus().isDetached(moduleIndex) ? "detached " : "", member.getStatus().getHullFraction(moduleIndex)));
        }
        return modules.toString();
    }
}
