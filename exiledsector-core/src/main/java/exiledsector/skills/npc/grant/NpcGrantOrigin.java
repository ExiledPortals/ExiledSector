package exiledsector.skills.npc.grant;

import exiledsector.i18n.Translation;

import java.util.function.BooleanSupplier;

public record NpcGrantOrigin(String domainId, String id, String nameKey, boolean asTreeNodes, BooleanSupplier activeWhen) {

    public static final BooleanSupplier ALWAYS_ACTIVE = () -> true;

    public NpcGrantOrigin {
        activeWhen = activeWhen == null ? ALWAYS_ACTIVE : activeWhen;
    }

    public NpcGrantOrigin(String domainId, String id, String nameKey, boolean asTreeNodes) {
        this(domainId, id, nameKey, asTreeNodes, ALWAYS_ACTIVE);
    }

    public NpcGrantOrigin(String domainId, String id, String nameKey) {
        this(domainId, id, nameKey, false);
    }

    public boolean sameSource(NpcGrantOrigin other) {
        return other != null && domainId.equals(other.domainId) && id.equals(other.id);
    }

    public boolean isActive() {
        return activeWhen.getAsBoolean();
    }

    public String displayName() {
        return nameKey == null ? null : Translation.text(nameKey);
    }
}
