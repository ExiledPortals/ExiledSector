package exiledsector.npc.grant;

import exiledsector.i18n.Translation;

public record NpcGrantOrigin(String domainId, String id, String nameKey) {

    public boolean sameSource(NpcGrantOrigin other) {
        return other != null && domainId.equals(other.domainId) && id.equals(other.id);
    }

    public String displayName() {
        return nameKey == null ? null : Translation.text(nameKey);
    }
}
