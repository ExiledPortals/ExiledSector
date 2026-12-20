package exiledsector.ui.cargo;

import exiledsector.skills.skilleffect.render.SpriteCache;

public record DoctrineLook(DoctrineScreen screen, String factionId, String emblemPath) implements IconArt {

    public static DoctrineLook of(DoctrineScreen screen, String factionId) {
        return new DoctrineLook(screen, factionId, DoctrineIconFx.EMBLEM_PREFIX + factionId + ".png");
    }

    @Override
    public void render(SpriteCache sprites, String iconPath, CargoIconLook look, float x, float y, float w, float h, float alphaMult,
                       int phaseSeed, float burstAge) {
        DoctrineIconFx.render(this, sprites, iconPath, look, x, y, w, h, alphaMult, phaseSeed);
    }
}
