package exiledsector.tools;

import org.json.JSONObject;

import java.util.Locale;

enum SampleContent {
    VANILLA,
    MODLIST;

    static final String REQUEST_KEY = "content";

    String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    static SampleContent of(JSONObject request) {
        String contentId = request.optString(REQUEST_KEY, VANILLA.id());
        for (SampleContent content : values()) {
            if (content.id().equals(contentId)) {
                return content;
            }
        }
        throw new IllegalArgumentException("Unknown sample content " + contentId);
    }
}
