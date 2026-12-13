package exiledsector.skills.npc.weapon;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.StringJoiner;

public record NpcRoleProfile(Map<NpcWeaponAxis, Float> scoreByAxis) {

    public static final NpcRoleProfile NONE = new NpcRoleProfile(Map.of());

    public NpcRoleProfile {
        Map<NpcWeaponAxis, Float> nonZeroScores = new EnumMap<>(NpcWeaponAxis.class);
        if (scoreByAxis != null) {
            scoreByAxis.forEach((axis, score) -> {
                if (axis != null && score != null && score != 0f && !score.isNaN()) {
                    nonZeroScores.put(axis, score);
                }
            });
        }
        scoreByAxis = Collections.unmodifiableMap(nonZeroScores);
    }

    public float score(NpcWeaponAxis axis) {
        return scoreByAxis.getOrDefault(axis, 0f);
    }

    public NpcRoleProfile plus(NpcRoleProfile other) {
        Map<NpcWeaponAxis, Float> summed = new EnumMap<>(NpcWeaponAxis.class);
        for (NpcWeaponAxis axis : NpcWeaponAxis.values()) {
            summed.put(axis, score(axis) + other.score(axis));
        }
        return new NpcRoleProfile(summed);
    }

    public NpcRoleProfile scaled(float factor) {
        Map<NpcWeaponAxis, Float> scaled = new EnumMap<>(NpcWeaponAxis.class);
        scoreByAxis.forEach((axis, score) -> scaled.put(axis, score * factor));
        return new NpcRoleProfile(scaled);
    }

    public NpcRoleProfile gapLeftBy(NpcRoleProfile provided) {
        Map<NpcWeaponAxis, Float> shortfall = new EnumMap<>(NpcWeaponAxis.class);
        scoreByAxis.forEach((axis, wanted) -> shortfall.put(axis, Math.max(0f, wanted - provided.score(axis))));
        return new NpcRoleProfile(shortfall);
    }

    public NpcRoleProfile overlap(NpcRoleProfile other) {
        Map<NpcWeaponAxis, Float> shared = new EnumMap<>(NpcWeaponAxis.class);
        scoreByAxis.forEach((axis, score) -> shared.put(axis, Math.max(0f, Math.min(score, other.score(axis)))));
        return new NpcRoleProfile(shared);
    }

    public float total() {
        float total = 0f;
        for (float score : scoreByAxis.values()) {
            total += score;
        }
        return total;
    }

    public boolean isEmpty() {
        return scoreByAxis.isEmpty();
    }

    @Override
    public String toString() {
        StringJoiner scores = new StringJoiner(", ");
        for (NpcWeaponAxis axis : NpcWeaponAxis.values()) {
            scores.add(axis.id() + " " + String.format(Locale.ROOT, "%.2f", score(axis)));
        }
        return scores.toString();
    }
}
