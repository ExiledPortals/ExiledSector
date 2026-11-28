package exiledsector.charts.officer.turn;

import exiledsector.data.EnumKeys;

public enum IntentKind {
    EXPAND,
    PUSH,
    CHALLENGE,
    DEFEND,
    HOLD;

    public String id() {
        return EnumKeys.key(this);
    }

    public boolean isConflict() {
        return this == PUSH || this == CHALLENGE;
    }

    public static IntentKind fromId(String id) {
        return EnumKeys.byId(values(), IntentKind::id, id);
    }
}
