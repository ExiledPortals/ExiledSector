package exiledsector.items.unlocked.spec;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.loading.Description;

public final class OwnDescriptions {

    private OwnDescriptions() {
    }

    public static String key(String id, Description.Type type) {
        return id + "_" + type.name();
    }

    public static void write(String id, Description.Type type, String descriptionText) {
        SettingsAPI settings = Global.getSettings();
        if (settings.getSpec(Description.class, key(id, type), true) instanceof Description ownDescription) {
            ownDescription.setText1(descriptionText);
            return;
        }
        Description ownDescription = new Description(id, type);
        ownDescription.setText1(descriptionText);
        settings.putSpec(Description.class, key(id, type), ownDescription);
    }
}
