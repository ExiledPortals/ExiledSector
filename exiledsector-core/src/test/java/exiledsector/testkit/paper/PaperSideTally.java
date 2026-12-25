package exiledsector.testkit.paper;

import java.util.EnumMap;
import java.util.Map;

public final class PaperSideTally {

    public enum Layer {
        SHIELD,
        ARMOUR,
        HULL
    }

    private final Map<PaperDamageType, Float> damageByType = new EnumMap<>(PaperDamageType.class);
    private final Map<Layer, Float> damageByLayer = new EnumMap<>(Layer.class);
    private float deployedPoints;
    private float lostPoints;
    private int shipsLost;
    private int overloads;
    private int pointDefenseKills;
    private float highFluxSeconds;
    private float rangeEdgeSeconds;

    void deployed(float deploymentPoints) {
        deployedPoints += deploymentPoints;
    }

    void dealt(PaperDamageType type, Layer layer, float damage) {
        if (damage > 0f) {
            damageByType.merge(type, damage, Float::sum);
            damageByLayer.merge(layer, damage, Float::sum);
        }
    }

    void lost(float deploymentPoints, boolean destroyed) {
        lostPoints += deploymentPoints;
        shipsLost += destroyed ? 1 : 0;
    }

    void overloaded() {
        overloads++;
    }

    void pointDefenseKill() {
        pointDefenseKills++;
    }

    void highFlux(float seconds) {
        highFluxSeconds += seconds;
    }

    void rangeEdge(float seconds) {
        rangeEdgeSeconds += seconds;
    }

    public float deployedPoints() {
        return deployedPoints;
    }

    public float lostPoints() {
        return lostPoints;
    }

    public int shipsLost() {
        return shipsLost;
    }

    public int overloads() {
        return overloads;
    }

    public int pointDefenseKills() {
        return pointDefenseKills;
    }

    public float highFluxSeconds() {
        return highFluxSeconds;
    }

    public float rangeEdgeSeconds() {
        return rangeEdgeSeconds;
    }

    public float damage(PaperDamageType type) {
        return damageByType.getOrDefault(type, 0f);
    }

    public float damage(Layer layer) {
        return damageByLayer.getOrDefault(layer, 0f);
    }

    public float totalDamage() {
        float total = 0f;
        for (float damage : damageByLayer.values()) {
            total += damage;
        }
        return total;
    }
}
