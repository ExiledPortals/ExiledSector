package exiledsector.ui.ships;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.graphics.SpriteAPI;
import exiledsector.ui.util.SpriteCache;

import java.util.Random;

public record RoamingShip(String spritePath, float width, float height, HullSize hullSize, FleetShipDrift drift, HullEngines engines) {

    public static RoamingShip of(ShipHullSpecAPI hull, ShipVariantAPI variant, SpriteCache spriteCache, float maxOffset, float startFacingDeg, Random random) {
        String spritePath = hull.getSpriteName();
        SpriteAPI texture = spritePath == null ? null : spriteCache.texture(spritePath);
        if (texture == null) {
            return null;
        }
        FleetShipDrift drift = new FleetShipDrift(FleetShipDrift.HullMotion.of(hull.getHullSize()), maxOffset, startFacingDeg, random);
        HullEngines engines = variant == null ? HullEngines.of(hull) : HullEngines.of(variant);
        return new RoamingShip(spritePath, texture.getWidth(), texture.getHeight(), hull.getHullSize(), drift, engines);
    }

    public float longestSide() {
        return Math.max(width, height) * drift.motion().scaleMult();
    }

    public void drawHull(SpriteCache spriteCache, float screenX, float screenY, float screenScale, float alpha) {
        engines.drawHull(spriteCache, spritePath, screenX, screenY, width * screenScale, height * screenScale, screenScale, drift.facingDeg(), alpha);
    }
}
