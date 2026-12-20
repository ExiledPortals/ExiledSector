package exiledsector.ui.cargo;

import exiledsector.items.crafting.material.MaterialTier;
import exiledsector.skills.skilleffect.render.SpriteCache;

public record CanisterLook(MaterialTier tier, CanisterNanites nanites) implements IconArt {

    @Override
    public void render(SpriteCache sprites, String iconPath, CargoIconLook look, float x, float y, float w, float h, float alphaMult,
                       int phaseSeed, float burstAge) {
        CanisterIconFx.render(this, sprites, iconPath, look, x, y, w, h, alphaMult, phaseSeed, burstAge);
    }
}
