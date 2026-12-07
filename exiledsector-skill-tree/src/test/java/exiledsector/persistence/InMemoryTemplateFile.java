package exiledsector.persistence;

import com.fs.starfarer.api.SettingsAPI;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;

public final class InMemoryTemplateFile {

    public final Map<String, String> contentsByFileName = new HashMap<>();
    private boolean readsFail;

    private InMemoryTemplateFile() {
    }

    public static InMemoryTemplateFile install(SettingsAPI settings) {
        InMemoryTemplateFile file = new InMemoryTemplateFile();
        try {
            when(settings.fileExistsInCommon(anyString())).thenAnswer(call -> file.readsFail || file.contentsByFileName.containsKey(call.<String>getArgument(0)));
            when(settings.readTextFileFromCommon(anyString())).thenAnswer(call -> file.read(call.getArgument(0)));
            doAnswer(call -> file.contentsByFileName.put(call.getArgument(0), call.getArgument(1))).when(settings)
                    .writeTextFileToCommon(anyString(), anyString());
        } catch (IOException unreachable) {
            throw new IllegalStateException(unreachable);
        }
        return file;
    }

    public String templates() {
        return contentsByFileName.get(SkillTreeTemplateStore.COMMON_FILE);
    }

    public void setTemplates(String contents) {
        contentsByFileName.put(SkillTreeTemplateStore.COMMON_FILE, contents);
    }

    public void failReads() {
        readsFail = true;
    }

    private String read(String fileName) throws IOException {
        if (readsFail) {
            throw new IOException("locked by another program");
        }
        return contentsByFileName.get(fileName);
    }
}
