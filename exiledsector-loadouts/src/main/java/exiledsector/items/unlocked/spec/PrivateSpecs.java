package exiledsector.items.unlocked.spec;

import exiledsector.ExiledSector;
import exiledsector.items.Item;
import exiledsector.items.ItemType;
import exiledsector.ui.refit.InjectionGuard;
import exiledsector.items.unlocked.UnlockedItem;
import exiledsector.items.unlocked.UnlockedItemIndex;
import org.apache.log4j.Logger;

import java.io.IOException;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Function;

public final class PrivateSpecs<S, R extends UnlockedItem> {

    private static final Logger LOG = Logger.getLogger(PrivateSpecs.class);

    @FunctionalInterface
    public interface SpecCopier<S> {
        S copy(S baseSpec, String copyId) throws Throwable;
    }

    public record Shape<S, R>(String indexTag, String idPrefix, List<String> hidingTags, ItemType itemType, Class<R> itemClass,
                              Function<S, String> idOf, BiConsumer<S, String> addTag, BiConsumer<R, S> applyModifiers, String noun) {
    }

    private final Shape<S, R> shape;
    private final InjectionGuard guard;
    private volatile SpecRegistry<S> registry;
    private volatile SpecCopier<S> copier;

    public PrivateSpecs(Shape<S, R> shape, SpecRegistry<S> registry, SpecCopier<S> copier) {
        this.shape = shape;
        this.registry = registry;
        this.copier = copier;
        this.guard = new InjectionGuard(PrivateSpecs.class,
                ExiledSector.LOG_PREFIX + "DRM-unlocked " + shape.noun() + " are disabled: their specs could not be copied");
    }

    public static String newUid() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    public void useRegistry(SpecRegistry<S> replacement) {
        registry = replacement;
    }

    public void useCopier(SpecCopier<S> replacement) {
        copier = replacement;
    }

    public String indexTag() {
        return shape.indexTag();
    }

    public ItemType itemType() {
        return shape.itemType();
    }

    public List<String> hidingTags() {
        return shape.hidingTags();
    }

    public boolean available() {
        return !guard.failed();
    }

    public String specId(String uid) {
        return shape.idPrefix() + uid;
    }

    public boolean isPrivateId(String specId) {
        return specId != null && specId.startsWith(shape.idPrefix());
    }

    public String uidOf(String specId) {
        return isPrivateId(specId) ? specId.substring(shape.idPrefix().length()) : null;
    }

    public S baseSpec(String baseId) {
        return baseId == null || isPrivateId(baseId) ? null : find(baseId);
    }

    public S spec(String uid) {
        return uid == null ? null : find(specId(uid));
    }

    // java:S1181: the registry reaches into the game's own spec table; any failure there disables these specs instead of the game
    @SuppressWarnings("java:S1181")
    private S find(String specId) {
        if (guard.failed()) {
            return null;
        }
        try {
            return registry.find(specId);
        } catch (Throwable e) {
            guard.disable(e);
            return null;
        }
    }

    public int registerIndexed() {
        int registeredCount = 0;
        for (UnlockedItemIndex.Entry entry : UnlockedItemIndex.shared().entries(shape.indexTag())) {
            if (register(entry.uid(), entry.baseId()) != null) {
                registeredCount++;
            }
        }
        LOG.info(ExiledSector.LOG_PREFIX + "Registered " + registeredCount + " DRM-unlocked " + shape.noun() + " specs from the index");
        return registeredCount;
    }

    // java:S1181: copying a spec reflects into the game's spec classes; any failure disables these specs instead of the game
    @SuppressWarnings("java:S1181")
    public S register(String uid, String baseId) {
        S baseSpec = baseSpec(baseId);
        if (baseSpec == null || uid == null || guard.failed()) {
            return null;
        }
        try {
            S copiedSpec = copier.copy(baseSpec, specId(uid));
            shape.hidingTags().forEach(tag -> shape.addTag().accept(copiedSpec, tag));
            registry.put(shape.idOf().apply(copiedSpec), copiedSpec);
            return copiedSpec;
        } catch (Throwable e) {
            guard.disable(e);
            return null;
        }
    }

    public boolean registerIfMissing(String uid, String baseId) {
        if (uid == null || baseId == null) {
            return false;
        }
        return spec(uid) != null || register(uid, baseId) != null;
    }

    public boolean track(R item) {
        UnlockedItemIndex index = UnlockedItemIndex.shared();
        if (item.uid() == null || item.baseId() == null) {
            return false;
        }
        if (!index.contains(shape.indexTag(), item.uid())) {
            try {
                index.append(shape.indexTag(), item.uid(), item.baseId());
            } catch (IOException | RuntimeException e) {
                LOG.error(ExiledSector.LOG_PREFIX + "Could not add DRM-unlocked " + shape.noun() + " " + item.uid() + " to the index", e);
                return false;
            }
        }
        return rebuild(item);
    }

    public boolean rebuild(R item) {
        S rebuiltSpec = register(item.uid(), item.baseId());
        if (rebuiltSpec == null) {
            return false;
        }
        if (ExiledSector.domainEnabledFor(shape.itemType())) {
            shape.applyModifiers().accept(item, rebuiltSpec);
        }
        return true;
    }

    public void rebuildAll(Collection<Item> items) {
        for (Item item : items) {
            if (shape.itemClass().isInstance(item)) {
                track(shape.itemClass().cast(item));
            }
        }
    }
}
