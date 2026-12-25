package exiledsector.items.doctrine;

import exiledsector.items.HullItem;
import exiledsector.items.Item;
import exiledsector.items.UnresolvedItem;
import exiledsector.items.modifier.CorruptionTier;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.items.subroutine.SubroutineImplicits;
import exiledsector.items.modifier.Modifier;
import exiledsector.items.modifier.ModifierLine;

import java.util.List;
import java.util.Random;

public abstract class DoctrineCarrier extends HullItem {

    private FrozenDoctrineNodes frozenDoctrineNodes;

    protected DoctrineCarrier(String id, String definitionId, long seed, List<RolledModifier> explicitModifiers) {
        super(id, definitionId, seed, explicitModifiers);
    }

    protected DoctrineCarrier(Item source, FrozenDoctrineNodes inheritedFrozenNodes) {
        super(source);
        frozenDoctrineNodes = inheritedFrozenNodes;
    }

    protected static FrozenDoctrineNodes frozenNodesOf(Item source) {
        if (source instanceof DoctrineCarrier carrier) {
            return carrier.frozenDoctrineNodes;
        }
        return source instanceof UnresolvedItem unresolved ? unresolved.frozenDoctrineNodes() : null;
    }

    protected static FrozenDoctrineNodes copyOf(FrozenDoctrineNodes frozenNodes) {
        return frozenNodes == null ? null : frozenNodes.copy();
    }

    protected static FrozenDoctrineNodes nonEmptyCopy(FrozenDoctrineNodes frozenNodes) {
        return frozenNodes == null || frozenNodes.isEmpty() ? null : frozenNodes.copy();
    }

    protected final void copyFrozenNodesFrom(DoctrineCarrier source) {
        if (source.frozenDoctrineNodes != null && source.seed() == seed()) {
            frozenDoctrineNodes = source.frozenDoctrineNodes.copy();
        }
    }

    @Override
    public void keepWhenUnresolved(UnresolvedItem unresolved) {
        unresolved.keepFrozenDoctrineNodes(frozenDoctrineNodes == null ? null : frozenDoctrineNodes.copy());
    }

    @Override
    public Modifier implicitModifier(String modifierId) {
        Modifier corruptionImplicit = SubroutineImplicits.byId(modifierId);
        return corruptionImplicit != null ? corruptionImplicit : super.implicitModifier(modifierId);
    }

    @Override
    public ModifierLine implicitLine(String effectName) {
        return SubroutineImplicits.line(effectName);
    }

    @Override
    public List<Modifier> implicitCorruptionPool() {
        return SubroutineImplicits.corruptionPool();
    }

    @Override
    public CorruptionTier implicitCorruptionTier(String modifierId) {
        return SubroutineImplicits.tierOf(modifierId);
    }

    public FrozenDoctrineNodes frozenDoctrineNodes() {
        return frozenDoctrineNodes == null ? new FrozenDoctrineNodes() : frozenDoctrineNodes;
    }

    public FrozenDoctrineNodes writableFrozenDoctrineNodes() {
        if (frozenDoctrineNodes == null) {
            frozenDoctrineNodes = new FrozenDoctrineNodes();
        }
        return frozenDoctrineNodes;
    }

    public int firmwareRevision() {
        return DoctrineRewriter.revision(seed());
    }

    protected final void reviseFirmware(Random random) {
        reseed(DoctrineRewriter.seedWithNewRevision(seed(), random));
        frozenDoctrineNodes = null;
    }
}
