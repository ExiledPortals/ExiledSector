package exiledsector.ui.ships;

import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import exiledsector.Seeds;
import exiledsector.ui.util.SpriteCache;
import exiledsector.ui.TreeViewport;
import exiledsector.ui.decoration.DepthLens;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import java.util.function.Consumer;
import java.util.function.Predicate;

public final class FleetTraffic {

    static final int MAX_ACTIVE_BATTLES = 3;

    private static final class Respawn {
        private final String homeRegion;
        private float secondsLeft;

        private Respawn(String homeRegion, float secondsLeft) {
            this.homeRegion = homeRegion;
            this.secondsLeft = secondsLeft;
        }
    }

    private final Random random;
    private final float minRespawnSeconds;
    private final float maxRespawnSeconds;
    private final Consumer<String> respawnIn;
    private final SpriteCache spriteCache = new SpriteCache(FleetTraffic.class);
    private final DrawnShips drawnShips = new DrawnShips(spriteCache);
    private final BattleEffects effects = new BattleEffects();
    private final List<FactionFleet> fleets = new ArrayList<>();
    private final List<FleetBattle> battles = new ArrayList<>();
    private final List<Respawn> respawns = new ArrayList<>();
    private final float[] placedFleet = new float[3];

    public FleetTraffic(Random random, float minRespawnSeconds, float maxRespawnSeconds, Consumer<String> respawnIn) {
        this.random = random;
        this.minRespawnSeconds = minRespawnSeconds;
        this.maxRespawnSeconds = maxRespawnSeconds;
        this.respawnIn = respawnIn;
    }

    public Random random() {
        return random;
    }

    int fleetAndRespawnCount() {
        return fleets.size() + respawns.size();
    }

    void removeFleetsIf(Predicate<FactionFleet> gone) {
        fleets.removeIf(gone);
    }

    public FactionFleet addFleet(FactionFleet fleet, List<ShipHullSpecAPI> factionHulls, float fleetRadius) {
        List<ShipHullSpecAPI> hulls = FleetHulls.pickHulls(factionHulls, random);
        List<RoamingShip> ships = FleetFormation.of(hulls, fleetRadius).shipsLargestFirst(hulls, spriteCache, fleet.flight().facingDeg(), random);
        if (ships.isEmpty()) {
            return null;
        }
        fleet.addShips(ships, fleetRadius);
        fleets.add(fleet);
        return fleet;
    }

    public boolean startBattle(FactionFleet fleet, Predicate<FactionFleet> eligibleEnemy) {
        if (battles.size() >= MAX_ACTIVE_BATTLES || !fleet.isFree()) {
            return false;
        }
        List<FactionFleet> enemies = new ArrayList<>();
        for (FactionFleet other : fleets) {
            if (other != fleet && other.isFree() && eligibleEnemy.test(other)) {
                enemies.add(other);
            }
        }
        if (enemies.isEmpty()) {
            return false;
        }
        battles.add(FleetBattle.start(fleet, enemies.get(random.nextInt(enemies.size())), random));
        return true;
    }

    public void advance(float amount) {
        for (FactionFleet fleet : fleets) {
            fleet.advance(amount);
        }
        for (Iterator<FleetBattle> iterator = battles.iterator(); iterator.hasNext(); ) {
            FleetBattle battle = iterator.next();
            battle.advance(amount, random, effects);
            if (battle.isOver()) {
                iterator.remove();
            }
        }
        for (Iterator<FactionFleet> iterator = fleets.iterator(); iterator.hasNext(); ) {
            FactionFleet fleet = iterator.next();
            if (fleet.isDestroyed()) {
                iterator.remove();
                respawns.add(new Respawn(fleet.homeRegion(), Seeds.between(random, minRespawnSeconds, maxRespawnSeconds)));
            }
        }
        effects.advance(amount);
        for (int index = respawns.size() - 1; index >= 0; index--) {
            Respawn respawn = respawns.get(index);
            respawn.secondsLeft -= amount;
            if (respawn.secondsLeft <= 0f) {
                respawns.remove(index);
                respawnIn.accept(respawn.homeRegion);
            }
        }
    }

    public void render(TreeViewport viewport, float alphaMult) {
        render(DepthLens.flat(viewport), alphaMult);
    }

    public void render(DepthLens lens, float alphaMult) {
        if ((fleets.isEmpty() && effects.isEmpty()) || alphaMult <= 0f) {
            return;
        }
        TreeViewport viewport = lens.view();
        float zoom = viewport.zoom();
        int shipCount = 0;
        for (FactionFleet fleet : fleets) {
            shipCount += fleet.ships().size();
        }
        drawnShips.begin(shipCount);
        for (FactionFleet fleet : fleets) {
            FleetFlight flight = fleet.flight();
            float fleetAlpha = alphaMult * fleet.spawnLevel();
            if (fleetAlpha <= 0f) {
                continue;
            }
            lens.place(flight.positionX(), flight.positionY(), placedFleet);
            float fleetScale = placedFleet[DepthLens.SCALE];
            if (!viewport.isVisible(placedFleet[DepthLens.X], placedFleet[DepthLens.Y], fleet.cullRadius() * zoom * fleetScale)) {
                continue;
            }
            float flatFleetX = viewport.screenX(flight.positionX());
            float flatFleetY = viewport.screenY(flight.positionY());
            for (RoamingShip ship : fleet.ships()) {
                float screenScale = ship.drift().motion().scaleMult() * zoom * fleetScale;
                float screenX = placedFleet[DepthLens.X] + (viewport.screenX(fleet.shipX(ship)) - flatFleetX) * fleetScale;
                float screenY = placedFleet[DepthLens.Y] + (viewport.screenY(fleet.shipY(ship)) - flatFleetY) * fleetScale;
                if (drawnShips.add(ship, screenX, screenY, screenScale, flight.engineLevel(), fleetAlpha)) {
                    ship.drawHull(spriteCache, screenX, screenY, screenScale, fleetAlpha);
                }
            }
        }
        drawnShips.renderFlames(zoom);
        if (!drawnShips.isEmpty() || !effects.isEmpty()) {
            drawnShips.renderGlows(quads -> effects.render(quads, lens, alphaMult));
        }
    }
}
