package exiledsector.items.doctrine;

import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import exiledsector.items.BasicItemTypeSupport;
import exiledsector.items.HullItemType;
import exiledsector.items.Item;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemTypeSupport;
import exiledsector.items.crafting.CorruptionOdds;
import exiledsector.items.crafting.CorruptionOutcome;
import exiledsector.items.crafting.material.CraftingMaterialFamily;
import exiledsector.items.crafting.material.Nanoswarm;
import exiledsector.items.drop.HullItemDropSetting;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.items.modifier.SlottedLine;
import exiledsector.items.subroutine.Subroutine;
import exiledsector.items.subroutine.SubroutineRadius;
import exiledsector.skills.radius.RadiusSize;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public final class DoctrineArchive extends DoctrineCarrier {

    public static final ItemTypeSupport SUPPORT = new BasicItemTypeSupport(List.of(HullItemType.DOCTRINE_ARCHIVE), DoctrineArchive.class,
            "exiledSector.DoctrineArchive", DoctrineArchive::new, DoctrineArchive::new) {
        @Override
        public boolean available(SectorAPI sector) {
            return HullItemDropSetting.hullItemDropsOpen(sector);
        }

        @Override
        public int uniqueMinPlayerLevel() {
            return HullItemDropSetting.unlockLevel();
        }

        @Override
        public boolean inGenericPools(ItemDefinition definition) {
            return false;
        }

        @Override
        public boolean uniqueRarity(ItemDefinition definition) {
            return true;
        }

        @Override
        public boolean acceptsCraftingItem(CraftingMaterialFamily craftingItem) {
            return craftingItem instanceof Nanoswarm nanoswarm && nanoswarm.worksWithoutRolledModifiers();
        }

        @Override
        public CorruptionOdds corruptionOdds(Item item) {
            return CorruptionOdds.shared(Subroutine.CORRUPTION_OUTCOMES);
        }
    };

    DoctrineArchive(String id, String definitionId, long seed, List<RolledModifier> explicitModifiers) {
        super(id, definitionId, seed, explicitModifiers);
        settleInfestation();
    }

    public DoctrineArchive(Item source) {
        super(source, nonEmptyCopy(frozenNodesOf(source)));
        settleInfestation();
    }

    public static boolean isDoctrineArchive(ItemDefinition definition) {
        return definition != null && definition.hullItemType() == HullItemType.DOCTRINE_ARCHIVE;
    }

    public static List<ItemDefinition> definitions() {
        return ItemDefinitions.ofHullItemType(HullItemType.DOCTRINE_ARCHIVE);
    }

    @Override
    protected Object readResolve() {
        Object resolved = super.readResolve();
        if (resolved == this) {
            settleInfestation();
        }
        return resolved;
    }

    private void settleInfestation() {
        if (DoctrineArchives.infested(definitionId()) && corruption() == CorruptionOutcome.INNATE) {
            corrupt(null);
        }
    }

    public DoctrineArchiveDefinition archive() {
        return DoctrineArchives.get(definitionId());
    }

    @Override
    public void copyTraitsFrom(Item source) {
        if (source instanceof DoctrineArchive archive && archive.definitionId().equals(definitionId())) {
            copyFrozenNodesFrom(archive);
        }
    }

    @Override
    public boolean hasTunableTrait() {
        return true;
    }

    @Override
    public boolean tuneTrait(Random random) {
        reviseFirmware(random);
        return true;
    }

    @Override
    public RadiusSize radiusSize() {
        DoctrineArchiveDefinition archive = archive();
        return archive == null ? null : archive.radiusSize();
    }

    @Override
    public String radiusFactionId() {
        DoctrineArchiveDefinition archive = archive();
        return archive == null ? null : archive.factionId();
    }

    @Override
    public List<StyledText> detailLines() {
        List<StyledText> lines = new ArrayList<>(super.detailLines());
        lines.addAll(kindLines());
        return lines;
    }

    @Override
    public List<StyledText> kindLines() {
        RadiusSize radiusSize = radiusSize();
        return List.of(radiusSize == null ? Translation.styled("socketable.doctrine.inert") : SubroutineRadius.radiusLine(radiusSize));
    }

    @Override
    protected List<SlottedLine> kindEffectLines(boolean withRollRanges, HullSize hullSize) {
        List<SlottedLine> lines = new ArrayList<>();
        DoctrineArchiveDefinition archive = archive();
        if (archive != null) {
            addKindEffect(lines, DoctrineText.revisionLine(definitionId(), firmwareRevision()), withRollRanges);
            DoctrineText.effectLines(archive).forEach(effectLine -> addKindEffect(lines, effectLine, withRollRanges));
        }
        return lines;
    }

    @Override
    public StyledText limitLine() {
        return DoctrineText.limitLine();
    }
}
