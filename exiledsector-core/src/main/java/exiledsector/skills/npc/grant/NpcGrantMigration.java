package exiledsector.skills.npc.grant;

import com.fs.starfarer.api.campaign.rules.MemoryAPI;

public interface NpcGrantMigration {

    NpcGrantSet legacyGrants(MemoryAPI fleetMemory);

    void forgetLegacyGrants(MemoryAPI fleetMemory);
}
