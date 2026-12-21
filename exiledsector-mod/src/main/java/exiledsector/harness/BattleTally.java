package exiledsector.harness;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.CombatFleetManagerAPI;
import com.fs.starfarer.api.combat.CombatTaskManagerAPI;
import com.fs.starfarer.api.combat.DamagingProjectileAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.PlayerFleet;
import exiledsector.skills.skilleffect.CombatQueries;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

final class BattleTally {

    enum Outcome {
        FIGHTING("fighting"),
        DESTROYED("destroyed"),
        RETREATED("retreated");

        private final String described;

        Outcome(String described) {
            this.described = described;
        }
    }

    static final class ShipRecord {

        private final ShipAPI ship;
        private final int side;
        private final float deploymentPoints;
        private final float maxHitpoints;
        private float hitpoints;
        private Outcome outcome = Outcome.FIGHTING;

        ShipRecord(ShipAPI ship, int side) {
            this.ship = ship;
            this.side = side;
            FleetMemberAPI member = ship.getFleetMember();
            this.deploymentPoints = member == null ? 0f : member.getDeploymentPointsCost();
            this.maxHitpoints = ship.getMaxHitpoints();
            this.hitpoints = ship.getHitpoints();
        }

        void update(CombatEngineAPI engine) {
            if (outcome != Outcome.FIGHTING) {
                return;
            }
            if (ship.isHulk() || !ship.isAlive()) {
                outcome = Outcome.DESTROYED;
                hitpoints = 0f;
            } else if (!engine.isEntityInPlay(ship)) {
                outcome = Outcome.RETREATED;
            } else {
                hitpoints = ship.getHitpoints();
            }
        }

        float hullFraction() {
            return maxHitpoints <= 0f ? 0f : hitpoints / maxHitpoints;
        }
    }

    static final class SideState {

        private boolean deployed;
        private int reserveShips;
        private float reserveDeploymentPoints;
        private int maxDeploymentPoints;
        private boolean fullRetreat;
    }

    static final class WeaponShots {

        private int mounts;
        private int shots;
    }

    private final Map<ShipAPI, ShipRecord> shipRecords = new LinkedHashMap<>();
    private final Map<ShipAPI, Integer> armedShipSides = new IdentityHashMap<>();
    private final Map<String, WeaponShots> playerSideShots = new TreeMap<>();
    private final Map<String, WeaponShots> enemySideShots = new TreeMap<>();
    private final SideState playerSideState = new SideState();
    private final SideState enemySideState = new SideState();
    private Set<FleetMemberAPI> playerFleetMembers;
    private boolean realBattle;
    private Set<DamagingProjectileAPI> projectilesSeenLastFrame = Collections.newSetFromMap(new IdentityHashMap<>());
    private Set<DamagingProjectileAPI> projectilesSeenThisFrame = Collections.newSetFromMap(new IdentityHashMap<>());

    static boolean counted(ShipAPI ship) {
        int owner = ship.getOwner();
        return (owner == CombatShips.PLAYER_SIDE || owner == CombatShips.ENEMY_SIDE) && !ship.isFighter() && !ship.isShuttlePod() && !SpawnFleetStep.isSidelined(ship)
                && !CombatQueries.isAfterimage(ship) && CombatQueries.isAliveNotHulk(ship);
    }

    void watch(CombatEngineAPI engine) {
        realBattle = !engine.isSimulation();
        if (playerFleetMembers == null) {
            CampaignFleetAPI playerFleet = PlayerFleet.orNull();
            playerFleetMembers = playerFleet == null ? Set.of() : new HashSet<>(playerFleet.getFleetData().getMembersListCopy());
        }
        List<ShipAPI> ships = engine.getShips();
        for (int shipIndex = 0; shipIndex < ships.size(); shipIndex++) {
            ShipAPI ship = ships.get(shipIndex);
            if (!armedShipSides.containsKey(ship) && counted(ship)) {
                arm(ship);
            }
        }
        for (ShipRecord shipRecord : shipRecords.values()) {
            shipRecord.update(engine);
        }
        countShots(engine.getProjectiles());
        sampleSide(engine.getFleetManager(CombatShips.PLAYER_SIDE), CombatShips.PLAYER_SIDE);
        sampleSide(engine.getFleetManager(CombatShips.ENEMY_SIDE), CombatShips.ENEMY_SIDE);
    }

    private void sampleSide(CombatFleetManagerAPI fleetManager, int side) {
        if (fleetManager == null) {
            return;
        }
        SideState sideState = stateOf(side);
        sideState.reserveShips = 0;
        sideState.reserveDeploymentPoints = 0f;
        for (FleetMemberAPI member : fleetManager.getReservesCopy()) {
            if (!playerFleetMembers.contains(member)) {
                sideState.reserveShips++;
                sideState.reserveDeploymentPoints += member.getDeploymentPointsCost();
            }
        }
        sideState.maxDeploymentPoints = fleetManager.getMaxStrength();
        CombatTaskManagerAPI taskManager = fleetManager.getTaskManager(side == CombatShips.PLAYER_SIDE);
        sideState.fullRetreat = taskManager != null && taskManager.isInFullRetreat();
    }

    void arm(ShipAPI ship) {
        int side = ship.getOwner();
        armedShipSides.put(ship, side);
        stateOf(side).deployed = true;
        if (ship.getParentStation() == null) {
            shipRecords.put(ship, new ShipRecord(ship, side));
        }
        Map<String, WeaponShots> sideShots = shotsOf(side);
        for (WeaponAPI weapon : ship.getAllWeapons()) {
            if (!weapon.isBeam() && !weapon.isDecorative()) {
                sideShots.computeIfAbsent(weapon.getId(), weaponId -> new WeaponShots()).mounts++;
            }
        }
    }

    void countShots(List<DamagingProjectileAPI> projectiles) {
        for (int projectileIndex = 0; projectileIndex < projectiles.size(); projectileIndex++) {
            DamagingProjectileAPI projectile = projectiles.get(projectileIndex);
            projectilesSeenThisFrame.add(projectile);
            if (!projectilesSeenLastFrame.contains(projectile) && projectile.getWeapon() != null) {
                countShot(projectile.getSource(), projectile.getWeapon().getId());
            }
        }
        Set<DamagingProjectileAPI> emptiedSet = projectilesSeenLastFrame;
        emptiedSet.clear();
        projectilesSeenLastFrame = projectilesSeenThisFrame;
        projectilesSeenThisFrame = emptiedSet;
    }

    void countShot(ShipAPI source, String weaponId) {
        if (source == null || SpawnFleetStep.isSidelined(source)) {
            return;
        }
        Integer armedSide = armedShipSides.get(source);
        int side = armedSide == null ? source.getOwner() : armedSide;
        if (side != CombatShips.PLAYER_SIDE && side != CombatShips.ENEMY_SIDE) {
            return;
        }
        shotsOf(side).computeIfAbsent(weaponId, firedWeaponId -> new WeaponShots()).shots++;
    }

    int fightingShips(int side) {
        int fighting = 0;
        for (ShipRecord shipRecord : shipRecords.values()) {
            if (shipRecord.side == side && shipRecord.outcome == Outcome.FIGHTING) {
                fighting++;
            }
        }
        return fighting;
    }

    boolean deployed(int side) {
        return stateOf(side).deployed;
    }

    boolean sideOut(int side) {
        SideState sideState = stateOf(side);
        if (!sideState.deployed) {
            return false;
        }
        if (realBattle && sideState.fullRetreat) {
            return true;
        }
        return fightingShips(side) == 0 && (!realBattle || sideState.reserveShips == 0);
    }

    boolean realBattle() {
        return realBattle;
    }

    void settleRetreats() {
        for (ShipRecord shipRecord : shipRecords.values()) {
            if (shipRecord.outcome == Outcome.FIGHTING && shipRecord.ship.isRetreating()) {
                shipRecord.outcome = Outcome.RETREATED;
            }
        }
    }

    JSONObject sideJson(int side, float combatSeconds, DamageTally damageTally) throws JSONException {
        int destroyed = 0;
        int retreated = 0;
        int deployed = 0;
        float deploymentPointsDeployed = 0f;
        float deploymentPointsLost = 0f;
        float deploymentPointsRetreated = 0f;
        float hitpointsLeft = 0f;
        float maxHitpoints = 0f;
        JSONObject ships = new JSONObject();
        for (ShipRecord shipRecord : shipRecords.values()) {
            if (shipRecord.side != side) {
                continue;
            }
            deployed++;
            deploymentPointsDeployed += shipRecord.deploymentPoints;
            hitpointsLeft += shipRecord.hitpoints;
            maxHitpoints += shipRecord.maxHitpoints;
            if (shipRecord.outcome == Outcome.DESTROYED) {
                destroyed++;
                deploymentPointsLost += shipRecord.deploymentPoints;
            } else if (shipRecord.outcome == Outcome.RETREATED) {
                retreated++;
                deploymentPointsRetreated += shipRecord.deploymentPoints;
            }
            DamageTally.Damage took = damageTally == null ? null : damageTally.took(shipRecord.ship);
            JSONObject shipJson = new JSONObject().put("hull", shipRecord.ship.getHullSpec().getHullId()).put("outcome", shipRecord.outcome.described)
                    .put("deploymentPoints", shipRecord.deploymentPoints).put("hullFraction", shipRecord.hullFraction());
            if (took != null) {
                shipJson.put("took", took.toJson(combatSeconds));
            }
            ships.put(CombatShips.distinctKey(ships, shipRecord.ship), shipJson);
        }
        JSONObject sideJson = new JSONObject().put("shipsDeployed", deployed).put("shipsDestroyed", destroyed).put("shipsRetreated", retreated)
                .put("deploymentPointsDeployed", deploymentPointsDeployed).put("deploymentPointsLost", deploymentPointsLost)
                .put("deploymentPointsRetreated", deploymentPointsRetreated).put("hullFractionRemaining", maxHitpoints <= 0f ? 0f : hitpointsLeft / maxHitpoints)
                .put("shipsInReserve", stateOf(side).reserveShips).put("deploymentPointsInReserve", stateOf(side).reserveDeploymentPoints);
        if (realBattle) {
            sideJson.put("maxDeploymentPoints", stateOf(side).maxDeploymentPoints).put("fullRetreat", stateOf(side).fullRetreat);
        }
        if (damageTally != null) {
            sideJson.put("took", damageTally.sideJson(side, combatSeconds));
        }
        return sideJson.put("ships", ships).put("weapons", weaponsJson(shotsOf(side), combatSeconds));
    }

    private static JSONObject weaponsJson(Map<String, WeaponShots> sideShots, float combatSeconds) throws JSONException {
        JSONObject weapons = new JSONObject();
        for (Map.Entry<String, WeaponShots> entry : sideShots.entrySet()) {
            WeaponShots weaponShots = entry.getValue();
            JSONObject weaponJson = new JSONObject().put("mounts", weaponShots.mounts).put("shots", weaponShots.shots)
                    .put("shotsPerSecond", combatSeconds > 0f ? weaponShots.shots / combatSeconds : 0f);
            if (weaponShots.mounts > 0) {
                weaponJson.put("shotsPerMountPerSecond", combatSeconds > 0f ? weaponShots.shots / (weaponShots.mounts * combatSeconds) : 0f);
            }
            weapons.put(entry.getKey(), weaponJson);
        }
        return weapons;
    }

    private SideState stateOf(int side) {
        return side == CombatShips.ENEMY_SIDE ? enemySideState : playerSideState;
    }

    private Map<String, WeaponShots> shotsOf(int side) {
        return side == CombatShips.ENEMY_SIDE ? enemySideShots : playerSideShots;
    }
}
