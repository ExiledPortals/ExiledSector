package exiledsector.harness;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.combat.CollisionClass;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.CombatFleetManagerAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.mission.FleetSide;
import org.lwjgl.util.vector.Vector2f;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class SpawnFleetStep implements HarnessStep {

    static final String SIDELINED_KEY = "exiledSector_harnessSidelined";
    static final String SIDELINE_SOURCE = "exiledSector_harnessSideline";
    static final float SIDELINE_EDGE_MARGIN = 600f;
    private static final Vector2f SIMULATOR_PLAYER_START = new Vector2f(0f, -1500f);
    private static final Vector2f BATTLE_CENTRE = new Vector2f(0f, 0f);

    private final FleetSide side;
    private final float distance;
    private final HarnessNpcFleet.Kind fleetKind;
    private final boolean sidelinePlayer;

    SpawnFleetStep(FleetSide side, float distance, HarnessNpcFleet.Kind fleetKind, boolean sidelinePlayer) {
        this.side = side;
        this.distance = distance;
        this.fleetKind = fleetKind;
        this.sidelinePlayer = sidelinePlayer;
    }

    @Override
    public String name() {
        return "spawnFleet " + fleetKind.scenarioName() + " for the " + side.name().toLowerCase(Locale.ROOT) + " side"
                + (sidelinePlayer ? " with the player ship sidelined" : "");
    }

    @Override
    public StepOutcome advance(StepContext context) {
        CombatEngineAPI engine = SimulatorAccess.combat();
        if (engine == null) {
            return StepOutcome.failed("spawnFleet only works in combat; run " + fleetKind.madeBy() + ", then a simulate step first");
        }
        CampaignFleetAPI npcFleet = HarnessNpcFleet.last(fleetKind);
        if (npcFleet == null) {
            return StepOutcome.failed("no " + fleetKind.madeBy() + " step ran before spawnFleet");
        }
        ShipAPI playerShip = engine.getPlayerShip();
        if (sidelinePlayer) {
            sideline(engine, playerShip);
        }
        boolean battleLines = isSidelined(playerShip);
        Vector2f centre = new Vector2f(playerShip == null ? SIMULATOR_PLAYER_START : playerShip.getLocation());
        boolean enemySide = side == FleetSide.ENEMY;
        List<FleetMemberAPI> members = npcFleet.getFleetData().getMembersListCopy();
        if (members.isEmpty()) {
            return StepOutcome.failed("the last " + fleetKind.madeBy() + " has no ships to spawn");
        }
        List<String> spawned = new ArrayList<>();
        for (int index = 0; index < members.size(); index++) {
            Vector2f location = battleLines ? battleLineLocation(enemySide, distance, index, members.size())
                    : SpawnStep.spawnLocation(centre, enemySide, distance, index, members.size());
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

    static Vector2f battleLineLocation(boolean enemySide, float distance, int index, int count) {
        float sideways = (index - (count - 1) / 2f) * SpawnStep.SPACING;
        float forward = (enemySide ? distance : -distance) / 2f;
        return new Vector2f(BATTLE_CENTRE.x + sideways, BATTLE_CENTRE.y + forward);
    }

    static boolean isSidelined(ShipAPI playerShip) {
        return playerShip != null && playerShip.getCustomData().containsKey(SIDELINED_KEY);
    }

    private static void sideline(CombatEngineAPI engine, ShipAPI playerShip) {
        if (playerShip == null || isSidelined(playerShip)) {
            return;
        }
        playerShip.setCustomData(SIDELINED_KEY, true);
        playerShip.getLocation().set(-engine.getMapWidth() / 2f + SIDELINE_EDGE_MARGIN, -engine.getMapHeight() / 2f + SIDELINE_EDGE_MARGIN);
        playerShip.getVelocity().set(0f, 0f);
        MutableShipStatsAPI stats = playerShip.getMutableStats();
        stats.getHullDamageTakenMult().modifyMult(SIDELINE_SOURCE, 0f);
        stats.getArmorDamageTakenMult().modifyMult(SIDELINE_SOURCE, 0f);
        stats.getShieldDamageTakenMult().modifyMult(SIDELINE_SOURCE, 0f);
        stats.getEmpDamageTakenMult().modifyMult(SIDELINE_SOURCE, 0f);
        playerShip.setCollisionClass(CollisionClass.NONE);
        playerShip.setPhased(true);
    }

    private static String moduleStatus(FleetMemberAPI member) {
        List<String> modules = new ArrayList<>();
        for (int moduleIndex = 1; moduleIndex <= member.getVariant().getStationModules().size(); moduleIndex++) {
            modules.add(String.format(Locale.ROOT, "%s%.2f", member.getStatus().isDetached(moduleIndex) ? "detached " : "", member.getStatus().getHullFraction(moduleIndex)));
        }
        return modules.toString();
    }
}
