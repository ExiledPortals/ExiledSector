package exiledsector.npc.grant;

import exiledsector.i18n.Translation;

public record NpcGrantOrigin(String domainId, String id, String nameKey, boolean asTreeNodes) {

    public NpcGrantOrigin(String domainId, String id, String nameKey) {
        this(domainId, id, nameKey, false);
    }

    public boolean sameSource(NpcGrantOrigin other) {
        return other != null && domainId.equals(other.domainId) && id.equals(other.id);
    }

    public String displayName() {
        return nameKey == null ? null : Translation.text(nameKey);
    }
}
