package exiledsector.skills.npc.identity;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.StringJoiner;

public record NpcSupplements(List<Supplement> supplements, float shareCap) {

    public static final float SHARE_CAP = 0.15f;
    public static final NpcSupplements NONE = new NpcSupplements(List.of(), SHARE_CAP);

    public record Supplement(NpcWeaponFamily family, Set<String> weaponIds, Set<String> roles, Set<String> tags) {

        public Supplement {
            weaponIds = orderedCopy(weaponIds);
            roles = orderedCopy(roles);
            tags = orderedCopy(tags);
        }

        private static Set<String> orderedCopy(Collection<String> values) {
            return values == null ? Set.of() : Collections.unmodifiableSet(new LinkedHashSet<>(values));
        }
    }

    public NpcSupplements {
        supplements = supplements == null ? List.of() : List.copyOf(supplements);
    }

    public NpcSupplements with(Supplement addedSupplement) {
        List<Supplement> withAdded = new ArrayList<>(supplements);
        withAdded.add(addedSupplement);
        return new NpcSupplements(withAdded, shareCap);
    }

    public boolean isEmpty() {
        return supplements.isEmpty();
    }

    public boolean serves(Set<NpcWeaponFamily> nodeFamilies, Set<String> nodeKeys) {
        for (Supplement supplement : supplements) {
            if (nodeFamilies.contains(supplement.family()) && !Collections.disjoint(nodeKeys, supplement.tags())) {
                return true;
            }
        }
        return false;
    }

    public String describe() {
        StringJoiner described = new StringJoiner("; ");
        for (Supplement supplement : supplements) {
            described.add(String.join("+", supplement.weaponIds()) + " for " + String.join("+", supplement.roles()));
        }
        return described.toString();
    }

    @FunctionalInterface
    public interface Source {

        Source NO_GAPS = (identity, roleId) -> NONE;

        NpcSupplements supplementsFor(NpcBuildIdentity identity, String roleId);
    }
}
