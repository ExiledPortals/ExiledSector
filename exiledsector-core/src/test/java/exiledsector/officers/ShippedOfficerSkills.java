package exiledsector.officers;

import exiledsector.ProjectFiles;

public final class ShippedOfficerSkills {

    private ShippedOfficerSkills() {
    }

    public static void register() throws Exception {
        OfficerSkills.register(ProjectFiles.csvRows(OfficerSkills.DATA_PATH));
    }
}
