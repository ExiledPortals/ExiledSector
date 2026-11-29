package exiledsector.skills.skilleffect.shield;

import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipHullSpecAPI.ShieldSpecAPI;

import java.awt.Color;

public class SettableTestShieldSpec implements ShieldSpecAPI {

    private ShieldType type;
    private float arc;
    private float upkeep;
    private float efficiency;
    private Color ringColor;
    private Color innerColor;

    public SettableTestShieldSpec(ShieldType type, float arc, float upkeep, float efficiency, Color ringColor, Color innerColor) {
        this.type = type;
        this.arc = arc;
        this.upkeep = upkeep;
        this.efficiency = efficiency;
        this.ringColor = ringColor;
        this.innerColor = innerColor;
    }

    public SettableTestShieldSpec copy() {
        return new SettableTestShieldSpec(type, arc, upkeep, efficiency, ringColor, innerColor);
    }

    public void setType(ShieldType type) {
        this.type = type;
    }

    public void setArc(float arc) {
        this.arc = arc;
    }

    public void setUpkeepCost(float upkeep) {
        this.upkeep = upkeep;
    }

    public void setFluxPerDamageAbsorbed(float efficiency) {
        this.efficiency = efficiency;
    }

    @Override
    public float getPhaseCost() {
        return 0f;
    }

    @Override
    public float getPhaseUpkeep() {
        return 0f;
    }

    @Override
    public float getFluxPerDamageAbsorbed() {
        return efficiency;
    }

    @Override
    public ShieldType getType() {
        return type;
    }

    @Override
    public Color getRingColor() {
        return ringColor;
    }

    @Override
    public Color getInnerColor() {
        return innerColor;
    }

    @Override
    public float getUpkeepCost() {
        return upkeep;
    }

    @Override
    public float getArc() {
        return arc;
    }

    @Override
    public float getRadius() {
        return 0f;
    }

    @Override
    public float getCenterX() {
        return 0f;
    }

    @Override
    public float getCenterY() {
        return 0f;
    }

    @Override
    public void setRingColor(Color color) {
        ringColor = color;
    }

    @Override
    public void setInnerColor(Color color) {
        innerColor = color;
    }
}
