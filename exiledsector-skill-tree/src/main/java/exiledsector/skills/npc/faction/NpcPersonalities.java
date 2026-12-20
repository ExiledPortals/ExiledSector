package exiledsector.skills.npc.faction;

import com.fs.starfarer.api.impl.campaign.ids.Personalities;

import java.util.Random;

public final class NpcPersonalities {

    public static final int STEADY_AGGRESSION = 2;
    static final int CAUTIOUS_AGGRESSION = 1;
    static final int AGGRESSIVE_AGGRESSION = 3;
    static final int MIXED_AGGRESSION = 4;
    static final int RECKLESS_AGGRESSION = 5;
    static final float RECKLESS_SHARE_AT_MIXED_AGGRESSION = 0.5f;

    private NpcPersonalities() {
    }

    public static int knownAggression(int doctrineAggression) {
        return doctrineAggression >= CAUTIOUS_AGGRESSION && doctrineAggression <= RECKLESS_AGGRESSION ? doctrineAggression : STEADY_AGGRESSION;
    }

    public static String forAggression(int doctrineAggression, Random random) {
        if (doctrineAggression <= CAUTIOUS_AGGRESSION) {
            return Personalities.CAUTIOUS;
        }
        if (doctrineAggression == STEADY_AGGRESSION) {
            return Personalities.STEADY;
        }
        if (doctrineAggression == AGGRESSIVE_AGGRESSION) {
            return Personalities.AGGRESSIVE;
        }
        if (doctrineAggression == MIXED_AGGRESSION) {
            return random.nextFloat() < RECKLESS_SHARE_AT_MIXED_AGGRESSION ? Personalities.RECKLESS : Personalities.AGGRESSIVE;
        }
        return Personalities.RECKLESS;
    }

    public static String raisedFromTimid(String personalityId) {
        return Personalities.TIMID.equals(personalityId) ? Personalities.CAUTIOUS : personalityId;
    }
}
