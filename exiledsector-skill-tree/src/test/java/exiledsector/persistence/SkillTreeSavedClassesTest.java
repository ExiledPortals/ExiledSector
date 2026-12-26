package exiledsector.persistence;

import com.thoughtworks.xstream.XStream;
import exiledsector.TestSaves;
import exiledsector.items.ItemSaveAliases;
import exiledsector.skills.SkillTreeDomain;
import exiledsector.testkit.SavedClassGuard;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SkillTreeSavedClassesTest {

    private static final Map<String, String> NEVER_SAVED = Map.of(
            "exiledsector.effectsource.SkillTreeInstaller", "added as a transient sector script",
            "exiledsector.effectsource.NpcFleetSweepScript", "added as a transient sector script",
            "exiledsector.skills.npc.fleet.NpcEliteFleetListener", "added as a transient sector script and listener",
            "exiledsector.skills.npc.inflate.NpcInflaterPlugin", "a transient campaign plugin",
            "exiledsector.ui.refit.PhantomHullModRefitHider$HideOnce", "added as a transient sector script");

    @Test
    void everyClassTheSkillTreeSavesStillLoadsUnderEveryNameAReleaseSavedItUnder() {
        XStream xstream = TestSaves.plain();
        MovedClassAliases.register(xstream);
        ItemSaveAliases.register(xstream);
        new SkillTreeDomain().configureXStream(xstream);
        SavedClassGuard guard = new SavedClassGuard(SkillTreeDomain.class, NEVER_SAVED);
        assertEquals(List.of(), guard.problems(List.of(), xstream));
    }
}
