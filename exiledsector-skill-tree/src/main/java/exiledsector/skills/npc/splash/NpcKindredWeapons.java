package exiledsector.skills.npc.splash;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class NpcKindredWeapons {

    static final float TOP_SHARE = 0.25f;
    static final float MAX_PICK_SHARE = 0.3f;

    private NpcKindredWeapons() {
    }

    public static List<NpcSplashPool.Candidate> closest(List<NpcSplashPool.Candidate> foreign) {
        List<NpcSplashPool.Candidate> byFit = new ArrayList<>(foreign);
        byFit.sort(Comparator.comparingDouble((NpcSplashPool.Candidate candidate) -> -candidate.fit()).thenComparing(NpcSplashPool.Candidate::weaponId));
        int topCount = (int) Math.ceil(byFit.size() * TOP_SHARE);
        return byFit.subList(0, topCount).stream().filter(candidate -> candidate.fit() >= NpcSplashPool.MIN_FIT).toList();
    }

    public static int roomBeside(int listedWeapons) {
        return (int) Math.floor(listedWeapons * MAX_PICK_SHARE / (1f - MAX_PICK_SHARE));
    }
}
