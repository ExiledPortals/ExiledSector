package exiledsector.skills.tags;

import exiledsector.TestCsv;
import org.json.JSONArray;
import org.json.JSONException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(ThemeTagsExtension.class)
class ThemeTagsTest {

    private static void register(String rowsJson) throws JSONException {
        TestCsv.load(ThemeTags.TAG_COLUMN, ThemeTags.PATH, new JSONArray(rowsJson), ThemeTags::load);
    }

    @Test
    void aTagCountsAsEveryAncestor() throws JSONException {
        register("[{\"tag\": \"weapon\", \"parent\": \"\", \"scopes\": \"ship\"},"
                + " {\"tag\": \"ballistic\", \"parent\": \"weapon\", \"scopes\": \"ship\"},"
                + " {\"tag\": \"defence\", \"parent\": \"\", \"scopes\": \"ship\"},"
                + " {\"tag\": \"shield\", \"parent\": \"defence\", \"scopes\": \"ship\"},"
                + " {\"tag\": \"front_shield\", \"parent\": \"shield\", \"scopes\": \"ship\"},"
                + " {\"tag\": \"conditional\", \"parent\": \"\", \"scopes\": \"ship\"},"
                + " {\"tag\": \"low_hull\", \"parent\": \"conditional\", \"scopes\": \"ship\"}]");

        assertEquals("weapon", ThemeTags.parent("ballistic"));
        assertEquals(List.of("front_shield", "shield", "defence"), ThemeTags.withAncestors("front_shield"));
        assertEquals(Set.of("ballistic", "weapon", "low_hull", "conditional"), ThemeTags.allWithAncestors(List.of("ballistic", "low_hull")));
    }

    @Test
    void aTagListedBesideItsOwnAncestorNamesThatAncestor() throws JSONException {
        register("[{\"tag\": \"weapon\", \"parent\": \"\", \"scopes\": \"ship\"},"
                + " {\"tag\": \"ballistic\", \"parent\": \"weapon\", \"scopes\": \"ship\"},"
                + " {\"tag\": \"energy\", \"parent\": \"weapon\", \"scopes\": \"ship\"},"
                + " {\"tag\": \"defence\", \"parent\": \"\", \"scopes\": \"ship\"},"
                + " {\"tag\": \"shield\", \"parent\": \"defence\", \"scopes\": \"ship\"},"
                + " {\"tag\": \"front_shield\", \"parent\": \"shield\", \"scopes\": \"ship\"},"
                + " {\"tag\": \"flux\", \"parent\": \"\", \"scopes\": \"ship\"}]");

        assertEquals(List.of("shield", "defence"), ThemeTags.ancestorsListedBeside("front_shield", List.of("defence", "front_shield", "shield", "flux")));
        assertEquals(List.of(), ThemeTags.ancestorsListedBeside("ballistic", List.of("ballistic", "energy")));
        assertEquals(List.of(), ThemeTags.ancestorsListedBeside("weapon", List.of("weapon", "ballistic")));
    }

    @Test
    void tagsOutsideTheVocabularyHaveNoParentOrScope() {
        assertFalse(ThemeTags.isThemeTag("core"));
        assertFalse(ThemeTags.isThemeTag(null));
        assertNull(ThemeTags.parent("core"));
        assertTrue(ThemeTags.scopes("core").isEmpty());
        assertEquals(List.of("core"), ThemeTags.withAncestors("core"));
    }

    @Test
    void displayNamesComeFromTheCatalogue() {
        assertEquals("Strikecraft", ThemeTags.displayName("strikecraft"));
    }

    @Test
    void rowsWithAnUnknownOrMissingScopeAreSkipped() throws JSONException {
        register("[{\"tag\": \"weapon\", \"parent\": \"\", \"scopes\": \"ship\"},"
                + " {\"tag\": \"odd\", \"parent\": \"\", \"scopes\": \"ship;planet\"},"
                + " {\"tag\": \"bare\", \"parent\": \"\", \"scopes\": \"\"},"
                + " {\"tag\": \"\", \"parent\": \"\", \"scopes\": \"ship\"}]");

        assertEquals(List.of("weapon"), ThemeTags.ids());
    }

    @Test
    void anUnknownParentIsDropped() throws JSONException {
        register("[{\"tag\": \"ballistic\", \"parent\": \"guns\", \"scopes\": \"ship\"}]");

        assertTrue(ThemeTags.isThemeTag("ballistic"));
        assertNull(ThemeTags.parent("ballistic"));
    }

    @Test
    void aParentLoopIsBrokenSoAncestorsStayFinite() throws JSONException {
        register("[{\"tag\": \"first\", \"parent\": \"second\", \"scopes\": \"ship\"},"
                + " {\"tag\": \"second\", \"parent\": \"first\", \"scopes\": \"ship\"}]");

        assertEquals(List.of("second", "first"), ThemeTags.withAncestors("second"));
        assertEquals(List.of("first"), ThemeTags.withAncestors("first"));
    }
}
