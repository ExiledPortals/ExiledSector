package exiledsector.skills.npc.officer;

import exiledsector.skills.npc.identity.NpcBuildIdentity;
import exiledsector.skills.npc.identity.NpcDefenceLayer;
import exiledsector.skills.npc.identity.NpcRangeBand;
import exiledsector.skills.npc.identity.NpcWeaponFamily;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;
import java.util.StringJoiner;
import java.util.function.Function;

public record NpcOfficerFit(String personalityId, String roleId, NpcRangeBand band, boolean safetyOverrides, boolean needsBoldness,
                            Set<NpcWeaponFamily> focusFamilies, Set<NpcDefenceLayer> layers, String officerId) {

    static final String FIELD_SEPARATOR = "|";
    static final String LIST_SEPARATOR = ",";
    static final String OFFICER_WITHOUT_ID = "?";
    private static final int FIELD_COUNT = 8;
    private static final int FIELD_COUNT_BEFORE_BOLDNESS = 7;

    public NpcOfficerFit {
        focusFamilies = focusFamilies.isEmpty() ? Set.of() : Collections.unmodifiableSet(EnumSet.copyOf(focusFamilies));
        layers = layers.isEmpty() ? Set.of() : Collections.unmodifiableSet(EnumSet.copyOf(layers));
    }

    public static NpcOfficerFit of(NpcBuildIdentity identity, String roleId, String personalityId, boolean needsBoldness) {
        return new NpcOfficerFit(personalityId, roleId, identity.band(), identity.safetyOverrides(), needsBoldness, identity.focusFamilies(),
                identity.layers(), null);
    }

    NpcOfficerFit forOfficer(String captainId) {
        return new NpcOfficerFit(personalityId, roleId, band, safetyOverrides, needsBoldness, focusFamilies, layers, keyOf(captainId));
    }

    boolean fittedFor(String captainId) {
        return officerId != null && officerId.equals(keyOf(captainId));
    }

    private static String keyOf(String captainId) {
        return captainId == null || captainId.isEmpty() ? OFFICER_WITHOUT_ID : captainId;
    }

    String encode() {
        return String.join(FIELD_SEPARATOR, text(personalityId), text(roleId), band.name(), Boolean.toString(safetyOverrides),
                joined(focusFamilies), joined(layers), text(officerId), Boolean.toString(needsBoldness));
    }

    static NpcOfficerFit decode(String encoded) {
        if (encoded == null) {
            return null;
        }
        String[] fields = encoded.split("\\" + FIELD_SEPARATOR, -1);
        if (fields.length != FIELD_COUNT && fields.length != FIELD_COUNT_BEFORE_BOLDNESS) {
            return null;
        }
        try {
            boolean safetyOverrides = Boolean.parseBoolean(fields[3]);
            boolean needsBoldness = fields.length == FIELD_COUNT ? Boolean.parseBoolean(fields[7]) : safetyOverrides;
            return new NpcOfficerFit(orNull(fields[0]), orNull(fields[1]), NpcRangeBand.valueOf(fields[2]), safetyOverrides, needsBoldness,
                    parsed(fields[4], NpcWeaponFamily.class, NpcWeaponFamily::valueOf), parsed(fields[5], NpcDefenceLayer.class, NpcDefenceLayer::valueOf),
                    orNull(fields[6]));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static String text(String value) {
        return value == null ? "" : value;
    }

    private static String orNull(String field) {
        return field.isEmpty() ? null : field;
    }

    private static String joined(Set<? extends Enum<?>> values) {
        StringJoiner joiner = new StringJoiner(LIST_SEPARATOR);
        values.forEach(value -> joiner.add(value.name()));
        return joiner.toString();
    }

    private static <E extends Enum<E>> Set<E> parsed(String field, Class<E> type, Function<String, E> valueOf) {
        Set<E> values = EnumSet.noneOf(type);
        if (!field.isEmpty()) {
            for (String name : field.split(LIST_SEPARATOR)) {
                values.add(valueOf.apply(name));
            }
        }
        return values;
    }
}
