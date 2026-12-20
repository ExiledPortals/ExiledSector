package exiledsector.ui.cargo;

import exiledsector.items.Item;
import exiledsector.items.anchor.WormholeAnchor;
import exiledsector.items.doctrine.DoctrineArchive;
import exiledsector.items.doctrine.DoctrineArchiveDefinition;
import exiledsector.ui.node.DoctrineColors;

import java.awt.Color;

public final class SkillTreeIconLooks implements ItemIconLooks {

    public static final SkillTreeIconLooks INSTANCE = new SkillTreeIconLooks();

    private SkillTreeIconLooks() {
    }

    @Override
    public CargoIconLook ownLook(Item item) {
        if (item instanceof WormholeAnchor anchor && !AnimatedItemIcons.isAnimated(anchor.iconPath())) {
            return CargoIconLook.withArt(anchor.color(), new AnchorLook(anchor.crestFactionId()));
        }
        return forDoctrine(item);
    }

    static CargoIconLook forDoctrine(Item item) {
        if (!(item instanceof DoctrineArchive doctrine) || !doctrine.iconPath().startsWith(DoctrineIconFx.STILL_PREFIX)) {
            return null;
        }
        DoctrineArchiveDefinition archive = doctrine.archive();
        if (archive == null || archive.factionId() == null) {
            return null;
        }
        Color factionColor = DoctrineColors.forFaction(archive.factionId());
        return CargoIconLook.withArt(factionColor == null ? item.frameColor() : factionColor,
                DoctrineLook.of(DoctrineScreen.forFaction(archive.factionId()), archive.factionId()));
    }
}
