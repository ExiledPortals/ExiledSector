package exiledsector.testkit;

import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.characters.MutableCharacterStatsAPI;
import com.fs.starfarer.api.characters.MutableCharacterStatsAPI.SkillLevelAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.characters.PersonalityAPI;
import com.fs.starfarer.api.characters.SkillSpecAPI;
import com.fs.starfarer.api.impl.campaign.ids.Personalities;
import com.fs.starfarer.campaign.rules.Memory;
import org.mockito.invocation.InvocationOnMock;
import org.mockito.stubbing.Answer;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.mockito.Mockito.RETURNS_DEFAULTS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.withSettings;

public final class TestPerson {

    private final PersonState state = new PersonState();

    private TestPerson() {
    }

    public static TestPerson officer() {
        return new TestPerson();
    }

    public static PersonAPI defaultCaptain() {
        TestPerson captain = new TestPerson();
        captain.state.defaultCaptain = true;
        return captain.build();
    }

    public TestPerson personality(String personalityId) {
        state.personalityId = personalityId;
        return this;
    }

    public TestPerson aiCore() {
        state.aiCoreId = "alpha_core";
        return this;
    }

    public TestPerson level(int level) {
        state.level = level;
        return this;
    }

    public TestPerson skill(String skillId, float skillLevel) {
        state.skillLevels.put(skillId, skillLevel);
        state.combatSkillIds.add(skillId);
        return this;
    }

    public TestPerson admiralSkill(String skillId) {
        state.skillLevels.put(skillId, 1f);
        state.admiralSkillIds.add(skillId);
        return this;
    }

    public TestPerson id(String personId) {
        state.personId = personId;
        return this;
    }

    public TestPerson nonCombatSkill(String skillId, float skillLevel) {
        state.skillLevels.put(skillId, skillLevel);
        return this;
    }

    public PersonAPI build() {
        state.stats = mock(MutableCharacterStatsAPI.class, withSettings().defaultAnswer(new StatsAnswer(state)));
        return mock(PersonAPI.class, withSettings().defaultAnswer(state));
    }

    private static final class PersonState implements Answer<Object> {

        private String personalityId = Personalities.STEADY;
        private boolean defaultCaptain;
        private String aiCoreId;
        private int level = 1;
        private final Map<String, Float> skillLevels = new LinkedHashMap<>();
        private final Set<String> combatSkillIds = new HashSet<>();
        private final Set<String> admiralSkillIds = new HashSet<>();
        private String personId = "person_" + System.identityHashCode(this);
        private final MemoryAPI memory = new Memory();
        private MutableCharacterStatsAPI stats;

        @Override
        public Object answer(InvocationOnMock invocation) throws Throwable {
            Object[] arguments = invocation.getArguments();
            switch (invocation.getMethod().getName()) {
                case "getPersonalityAPI":
                    return personality(personalityId);
                case "setPersonality":
                    personalityId = (String) arguments[0];
                    return null;
                case "getId":
                    return personId;
                case "isDefault":
                    return defaultCaptain;
                case "isAICore":
                    return aiCoreId != null;
                case "getAICoreId":
                    return aiCoreId;
                case "getStats":
                    return stats;
                case "getMemoryWithoutUpdate":
                case "getMemory":
                    return memory;
                default:
                    return RETURNS_DEFAULTS.answer(invocation);
            }
        }

        private static PersonalityAPI personality(String personalityId) {
            if (personalityId == null) {
                return null;
            }
            return mock(PersonalityAPI.class, call -> "getId".equals(call.getMethod().getName()) ? personalityId : RETURNS_DEFAULTS.answer(call));
        }
    }

    private record StatsAnswer(PersonState state) implements Answer<Object> {

        @Override
        public Object answer(InvocationOnMock invocation) throws Throwable {
            Object[] arguments = invocation.getArguments();
            switch (invocation.getMethod().getName()) {
                case "getLevel":
                    return state.level;
                case "getSkillLevel":
                    return state.skillLevels.getOrDefault((String) arguments[0], 0f);
                case "hasSkill":
                    return state.skillLevels.getOrDefault((String) arguments[0], 0f) > 0f;
                case "setSkillLevel":
                    state.skillLevels.put((String) arguments[0], (Float) arguments[1]);
                    return null;
                case "getSkillsCopy":
                    return skillsCopy();
                default:
                    return RETURNS_DEFAULTS.answer(invocation);
            }
        }

        private List<SkillLevelAPI> skillsCopy() {
            List<SkillLevelAPI> skills = new ArrayList<>();
            state.skillLevels.forEach((skillId, skillLevel) -> {
                SkillSpecAPI skill = mock(SkillSpecAPI.class, call -> switch (call.getMethod().getName()) {
                    case "getId" -> skillId;
                    case "isCombatOfficerSkill" -> state.combatSkillIds.contains(skillId);
                    case "isAdmiralSkill" -> state.admiralSkillIds.contains(skillId);
                    default -> RETURNS_DEFAULTS.answer(call);
                });
                skills.add(mock(SkillLevelAPI.class, call -> switch (call.getMethod().getName()) {
                    case "getSkill" -> skill;
                    case "getLevel" -> skillLevel;
                    default -> RETURNS_DEFAULTS.answer(call);
                }));
            });
            return skills;
        }
    }
}
