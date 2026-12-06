package exiledsector.skills.tags;

import exiledsector.ProjectFiles;
import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public final class TagVocabulary {

    private static final String EDITOR_VOCABULARY_FILE = "tools/editor_vocabulary.json";

    private TagVocabulary() {
    }

    public static List<String> load() throws Exception {
        JSONObject groups = ProjectFiles.readJson(ProjectFiles.projectRoot().resolve(EDITOR_VOCABULARY_FILE)).getJSONObject("tags");
        List<String> vocabulary = new ArrayList<>();
        for (Iterator<?> groupNames = groups.keys(); groupNames.hasNext(); ) {
            JSONArray groupTags = groups.getJSONArray(String.valueOf(groupNames.next()));
            for (int i = 0; i < groupTags.length(); i++) {
                vocabulary.add(groupTags.getString(i));
            }
        }
        return vocabulary;
    }
}
