package exiledsector.compat;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.util.FaderUtil;
import com.fs.starfarer.api.util.WeightedRandomPicker;
import org.apache.log4j.Level;
import org.apache.log4j.Logger;
import org.lwjgl.util.vector.Vector2f;

import java.util.List;
import java.util.Random;

public final class NightcrossStardust implements StardustSwarms {

    public static final String CAPACITY_STAT = "na_stardust_respawn_max";
    public static final String REGENERATION_STAT = "na_stardust_respawn_rate";
    public static final NightcrossStardust SWARMS = new NightcrossStardust();
    static final float MOTE_CEILING_MULT = 1.5f;
    static final float SPAWN_FADE_IN_SECONDS = 0.3f;
    static final String SWARM_CLASS = "data.scripts.stardust.NA_StargazerStardust";
    static final String PARAMS_CLASS = SWARM_CLASS + "$StardustParams";
    static final String MEMBER_CLASS = SWARM_CLASS + "$SwarmMember";
    static final String NEBULA_CLASS = "data.scripts.stardust.NA_StargazerStars";
    static final ApiMember GET_SWARM_FOR = ApiMember.staticMethod(SWARM_CLASS, "getSwarmFor", SWARM_CLASS,
            "com.fs.starfarer.api.combat.CombatEntityAPI");
    static final ApiMember CREATE_SWARM_FOR = ApiMember.staticMethod(NEBULA_CLASS, "createSwarmFor", SWARM_CLASS,
            "com.fs.starfarer.api.combat.ShipAPI");
    static final ApiMember ACTIVE_MEMBERS = ApiMember.instanceMethod(SWARM_CLASS, "getNumActiveMembers", ApiMember.INT);
    static final ApiMember MEMBERS_TO_MAINTAIN = ApiMember.instanceMethod(SWARM_CLASS, "getNumMembersToMaintain", ApiMember.INT);
    static final ApiMember GET_PARAMS =ApiMember.instanceMethod(SWARM_CLASS, "getParams", PARAMS_CLASS);
    static final ApiMember SET_MEMBERS_TO_MAINTAIN = ApiMember.instanceSetter(PARAMS_CLASS, "baseMembersToMaintain", ApiMember.INT);
    static final ApiMember SET_INITIAL_MEMBERS = ApiMember.instanceSetter(PARAMS_CLASS, "initialMembers", ApiMember.INT);
    static final ApiMember SET_MEMBER_CEILING = ApiMember.instanceSetter(PARAMS_CLASS, "maxNumMembersToAlwaysRemoveAbove", ApiMember.INT);
    static final ApiMember SET_RESPAWN_RATE = ApiMember.instanceSetter(PARAMS_CLASS, "memberRespawnRate", ApiMember.FLOAT);
    static final ApiMember ADD_MEMBER = ApiMember.instanceMethod(SWARM_CLASS, "addMember", MEMBER_CLASS);
    static final ApiMember TRANSFER_MEMBERS = ApiMember.instanceMethod(SWARM_CLASS, "transferMembersTo", ApiMember.VOID, SWARM_CLASS,
            ApiMember.INT);
    static final ApiMember GET_PICKER = ApiMember.instanceMethod(SWARM_CLASS, "getPicker", "com.fs.starfarer.api.util.WeightedRandomPicker",
            ApiMember.BOOLEAN, ApiMember.BOOLEAN);
    static final ApiMember MEMBER_LOCATION = ApiMember.instanceGetter(MEMBER_CLASS, "loc", "org.lwjgl.util.vector.Vector2f");
    static final ApiMember MEMBER_FADER = ApiMember.instanceGetter(MEMBER_CLASS, "fader", "com.fs.starfarer.api.util.FaderUtil");
    static final List<ApiMember> MEMBERS = List.of(GET_SWARM_FOR, CREATE_SWARM_FOR, ACTIVE_MEMBERS, MEMBERS_TO_MAINTAIN, GET_PARAMS, SET_MEMBERS_TO_MAINTAIN,
            SET_INITIAL_MEMBERS, SET_MEMBER_CEILING, SET_RESPAWN_RATE, ADD_MEMBER, TRANSFER_MEMBERS, GET_PICKER, MEMBER_LOCATION, MEMBER_FADER);
    private static final OptionalApi API = new OptionalApi(MEMBERS, Logger.getLogger(NightcrossStardust.class), Level.WARN,
            "Nightcross Armory's stardust swarm can't be reached, probably because Nightcross changed it; the Stargazer nodes grant no stardust",
            OptionalApi.RuntimeFailure.RETRY_NEXT_CALL);

    private final Random random = new Random();

    private NightcrossStardust() {
    }

    @Override
    public StardustSwarm of(ShipAPI ship) {
        if (ship == null || Global.getCombatEngine() == null) {
            return null;
        }
        Object swarm = API.call(api -> api.handle(GET_SWARM_FOR).invoke(ship), null);
        return swarm == null ? null : new NightcrossSwarm(swarm);
    }

    @Override
    public StardustSwarm createFor(ShipAPI ship) {
        if (ship == null || Global.getCombatEngine() == null) {
            return null;
        }
        Object swarm = API.call(api -> api.handle(CREATE_SWARM_FOR).invoke(ship), null);
        return swarm == null ? null : new NightcrossSwarm(swarm);
    }

    public static boolean reachable() {
        return API.missingMembers().isEmpty();
    }

    private Vector2f randomPointWithin(Vector2f center, float radius) {
        double angle = random.nextDouble() * Math.PI * 2d;
        float distance = radius * (float) Math.sqrt(random.nextDouble());
        return new Vector2f(center.x + distance * (float) Math.cos(angle), center.y + distance * (float) Math.sin(angle));
    }

    private final class NightcrossSwarm implements StardustSwarm {

        private final Object swarm;
        private int maintainedMotes = -1;
        private float maintainedRegeneration = -1f;

        private NightcrossSwarm(Object swarm) {
            this.swarm = swarm;
        }

        @Override
        public int activeMotes() {
            return API.call(api -> (int) api.handle(ACTIVE_MEMBERS).invoke(swarm), 0);
        }

        @Override
        public int maintainedMotes() {
            return API.call(api -> (int) api.handle(MEMBERS_TO_MAINTAIN).invoke(swarm), 0);
        }

        @Override
        public void maintain(int motes, float regenerationPerSecond) {
            if (motes == maintainedMotes && Float.compare(regenerationPerSecond, maintainedRegeneration) == 0) {
                return;
            }
            boolean written = API.call(api -> {
                Object params = api.handle(GET_PARAMS).invoke(swarm);
                api.handle(SET_MEMBERS_TO_MAINTAIN).invoke(params, motes);
                api.handle(SET_INITIAL_MEMBERS).invoke(params, motes);
                api.handle(SET_MEMBER_CEILING).invoke(params, (int) (motes * MOTE_CEILING_MULT));
                api.handle(SET_RESPAWN_RATE).invoke(params, regenerationPerSecond);
                return true;
            }, false);
            if (written) {
                maintainedMotes = motes;
                maintainedRegeneration = regenerationPerSecond;
            }
        }

        @Override
        public void spawnMotes(int count, Vector2f center, float radius) {
            API.call(api -> {
                for (int index = 0; index < count; index++) {
                    Object member = api.handle(ADD_MEMBER).invoke(swarm);
                    ((Vector2f) api.handle(MEMBER_LOCATION).invoke(member)).set(randomPointWithin(center, radius));
                    ((FaderUtil) api.handle(MEMBER_FADER).invoke(member)).setDurationIn(SPAWN_FADE_IN_SECONDS);
                }
                return null;
            }, null);
        }

        @Override
        public void takeAllMotesFrom(StardustSwarm other) {
            if (!(other instanceof NightcrossSwarm donor) || donor.swarm == swarm) {
                return;
            }
            int motes = donor.activeMotes();
            if (motes > 0) {
                API.call(api -> {
                    api.handle(TRANSFER_MEMBERS).invoke(donor.swarm, swarm, motes);
                    return null;
                }, null);
            }
        }

        @Override
        public Vector2f randomMoteLocation() {
            return API.call(api -> {
                Object member = ((WeightedRandomPicker<?>) api.handle(GET_PICKER).invoke(swarm, true, true)).pick();
                return member == null ? null : new Vector2f((Vector2f) api.handle(MEMBER_LOCATION).invoke(member));
            }, null);
        }
    }
}
