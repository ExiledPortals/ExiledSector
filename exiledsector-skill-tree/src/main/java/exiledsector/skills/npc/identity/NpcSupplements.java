package exiledsector.skills.npc.identity;

import java.util.Set;

public record NpcSupplements(Set<String> tags, float shareCap) {

    public static final float SHARE_CAP = 0.15f;
    public static final NpcSupplements NONE = new NpcSupplements(Set.of(), SHARE_CAP);

    public NpcSupplements {
        tags = tags == null ? Set.of() : Set.copyOf(tags);
    }

    @FunctionalInterface
    public interface Source {

        // TODO weapon role profiles (NPC fleet pipeline step 2): read the fitted weapons' role profiles, take the job's gap the focus
        //  weapons leave, and return the tree tags of the roles the fitted off-focus weapons fill; the fitted weapon ids have to reach
        //  the build request for that, since it only carries mount shares today
        Source NO_GAPS = (identity, roleId) -> NONE;

        NpcSupplements supplementsFor(NpcBuildIdentity identity, String roleId);
    }
}
