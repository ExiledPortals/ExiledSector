package exiledsector.testkit;

import com.fs.starfarer.api.GameState;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.ModManagerAPI;
import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.campaign.CampaignClockAPI;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CampaignUIAPI;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.campaign.GenericPluginManagerAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.comm.IntelManagerAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.characters.MutableCharacterStatsAPI;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import com.fs.starfarer.api.loading.HullModSpecAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import com.fs.starfarer.campaign.rules.Memory;
import org.apache.log4j.Logger;
import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

public final class TestGame implements BeforeEachCallback, AfterEachCallback, AutoCloseable {

    private final boolean eagerSector;
    private final boolean eagerCombat;
    private MockedStatic<Global> global;
    private SettingsAPI settings;
    private ModManagerAPI modManager;
    private final Set<String> enabledModIds = new HashSet<>();
    private final Map<String, HullModSpecAPI> hullModSpecsById = new HashMap<>();
    private final Map<String, WeaponSpecAPI> weaponSpecsById = new LinkedHashMap<>();
    private final Map<String, ShipVariantAPI> variantsById = new LinkedHashMap<>();
    private final Map<String, FighterWingSpecAPI> fighterWingSpecsById = new LinkedHashMap<>();
    private SectorAPI sector;
    private final Map<String, Object> persistentData = new HashMap<>();
    private MemoryAPI sectorMemory;
    private MemoryAPI playerMemory;
    private CampaignFleetAPI playerFleet;
    private FleetDataAPI playerFleetData;
    private CargoAPI cargo;
    private CampaignClockAPI clock;
    private CampaignUIAPI campaignUI;
    private IntelManagerAPI intelManager;
    private TestCombat combat;
    private TestLuna luna;

    public TestGame() {
        this(false, false);
    }

    private TestGame(boolean eagerSector, boolean eagerCombat) {
        this.eagerSector = eagerSector;
        this.eagerCombat = eagerCombat;
    }

    public static TestGame inCampaign() {
        return new TestGame(true, false);
    }

    public static TestGame inCombat() {
        return new TestGame(false, true);
    }

    public static TestGame open() {
        TestGame game = new TestGame();
        game.start();
        return game;
    }

    public static TestGame openInCampaign() {
        TestGame game = inCampaign();
        game.start();
        return game;
    }

    public static TestGame openInCombat() {
        TestGame game = inCombat();
        game.start();
        return game;
    }

    @Override
    public void beforeEach(ExtensionContext context) {
        start();
    }

    @Override
    public void afterEach(ExtensionContext context) {
        close();
    }

    private void start() {
        global = Mockito.mockStatic(Global.class);
        global.when(() -> Global.getLogger(any())).thenAnswer(call -> Logger.getLogger(call.<Class<?>>getArgument(0)));
        luna = new TestLuna();
        if (eagerSector) {
            sector();
        }
        if (eagerCombat) {
            combat();
        }
    }

    public MockedStatic<Global> global() {
        return global;
    }

    public SettingsAPI settings() {
        if (settings == null) {
            settings = TestMocks.mock(SettingsAPI.class);
            when(settings.getScriptClassLoader()).thenReturn(TestGame.class.getClassLoader());
            when(settings.getModManager()).thenAnswer(call -> modManager());
            when(settings.getHullModSpec(anyString())).thenAnswer(call -> hullModSpecsById.get(call.<String>getArgument(0)));
            when(settings.getAllHullModSpecs()).thenAnswer(call -> new ArrayList<>(hullModSpecsById.values()));
            when(settings.getWeaponSpec(anyString())).thenAnswer(call -> weaponSpecsById.get(call.<String>getArgument(0)));
            when(settings.getAllWeaponSpecs()).thenAnswer(call -> new ArrayList<>(weaponSpecsById.values()));
            when(settings.getVariant(anyString())).thenAnswer(call -> variantsById.get(call.<String>getArgument(0)));
            when(settings.getAllVariantIds()).thenAnswer(call -> new ArrayList<>(variantsById.keySet()));
            when(settings.getFighterWingSpec(anyString())).thenAnswer(call -> fighterWingSpecsById.get(call.<String>getArgument(0)));
            when(settings.getAllFighterWingSpecs()).thenAnswer(call -> new ArrayList<>(fighterWingSpecsById.values()));
            when(settings.computeNumFighterBays(any())).thenAnswer(call -> fighterBays(call.getArgument(0)));
            global.when(Global::getSettings).thenReturn(settings);
        }
        return settings;
    }

    private static int fighterBays(ShipVariantAPI variant) {
        if (variant == null || variant.getHullSpec() == null) {
            return 0;
        }
        int hullBays = variant.getHullSpec().getFighterBays();
        return hullBays == 0 && variant.hasHullMod(HullMods.CONVERTED_HANGAR) ? 1 : hullBays;
    }

    public ModManagerAPI modManager() {
        if (modManager == null) {
            modManager = TestMocks.mock(ModManagerAPI.class);
            when(modManager.isModEnabled(anyString())).thenAnswer(call -> enabledModIds.contains(call.<String>getArgument(0)));
            settings();
        }
        return modManager;
    }

    public TestGame enableMods(String... modIds) {
        modManager();
        enabledModIds.addAll(Set.of(modIds));
        return this;
    }

    public HullModSpecAPI hullMod(String hullModId) {
        return hullMod(hullModId, hullModId);
    }

    public HullModSpecAPI hullMod(String hullModId, String displayName) {
        settings();
        HullModSpecAPI spec = hullModSpecsById.computeIfAbsent(hullModId, id -> {
            HullModSpecAPI created = TestMocks.mock(HullModSpecAPI.class);
            when(created.getId()).thenReturn(id);
            return created;
        });
        when(spec.getDisplayName()).thenReturn(displayName);
        return spec;
    }

    public TestGame weapons(WeaponSpecAPI... specs) {
        settings();
        for (WeaponSpecAPI spec : specs) {
            weaponSpecsById.put(spec.getWeaponId(), spec);
        }
        return this;
    }

    public TestGame variants(ShipVariantAPI... variants) {
        settings();
        for (ShipVariantAPI variant : variants) {
            variantsById.put(variant.getHullVariantId(), variant);
        }
        return this;
    }

    public FighterWingSpecAPI fighterWing(String wingId, ShipVariantAPI wingVariant) {
        settings();
        String wingVariantId = wingVariant.getHullVariantId();
        FighterWingSpecAPI wingSpec = TestMocks.mock(FighterWingSpecAPI.class);
        when(wingSpec.getId()).thenReturn(wingId);
        when(wingSpec.getVariantId()).thenReturn(wingVariantId);
        when(wingSpec.getVariant()).thenReturn(wingVariant);
        fighterWings(wingSpec);
        variants(wingVariant);
        return wingSpec;
    }

    public TestGame fighterWings(FighterWingSpecAPI... wingSpecs) {
        settings();
        for (FighterWingSpecAPI wingSpec : wingSpecs) {
            fighterWingSpecsById.put(wingSpec.getId(), wingSpec);
        }
        return this;
    }

    public TestGame dMods(String... hullModIds) {
        for (String hullModId : hullModIds) {
            HullModSpecAPI spec = hullMod(hullModId);
            when(spec.hasTag(Tags.HULLMOD_DMOD)).thenReturn(true);
            when(spec.getTags()).thenReturn(Set.of(Tags.HULLMOD_DMOD));
        }
        return this;
    }

    public SectorAPI sector() {
        if (sector == null) {
            sector = TestMocks.mock(SectorAPI.class);
            sectorMemory = new Memory();
            playerMemory = new Memory();
            when(sector.getPersistentData()).thenReturn(persistentData);
            when(sector.getGenericPlugins()).thenReturn(TestMocks.mock(GenericPluginManagerAPI.class));
            when(sector.getMemory()).thenReturn(sectorMemory);
            when(sector.getMemoryWithoutUpdate()).thenReturn(sectorMemory);
            when(sector.getPlayerMemoryWithoutUpdate()).thenReturn(playerMemory);
            global.when(Global::getSector).thenReturn(sector);
        }
        return sector;
    }

    public TestGame playerLevel(int level) {
        MutableCharacterStatsAPI playerStats = TestMocks.mock(MutableCharacterStatsAPI.class);
        when(playerStats.getLevel()).thenReturn(level);
        when(sector().getPlayerStats()).thenReturn(playerStats);
        return this;
    }

    public Map<String, Object> persistentData() {
        sector();
        return persistentData;
    }

    public MemoryAPI memory() {
        sector();
        return sectorMemory;
    }

    public MemoryAPI playerMemory() {
        sector();
        return playerMemory;
    }

    public CampaignFleetAPI playerFleet() {
        if (playerFleet == null) {
            playerFleet = TestMocks.mock(CampaignFleetAPI.class);
            when(playerFleet.isPlayerFleet()).thenReturn(true);
            when(sector().getPlayerFleet()).thenReturn(playerFleet);
        }
        return playerFleet;
    }

    public FleetDataAPI playerFleetData() {
        if (playerFleetData == null) {
            playerFleetData = TestMocks.mock(FleetDataAPI.class);
            when(playerFleet().getFleetData()).thenReturn(playerFleetData);
        }
        return playerFleetData;
    }

    public CargoAPI cargo() {
        if (cargo == null) {
            cargo = TestMocks.mock(CargoAPI.class);
            when(playerFleet().getCargo()).thenReturn(cargo);
        }
        return cargo;
    }

    public CampaignClockAPI clock() {
        if (clock == null) {
            clock = TestMocks.mock(CampaignClockAPI.class);
            when(sector().getClock()).thenReturn(clock);
        }
        return clock;
    }

    public CampaignUIAPI campaignUI() {
        if (campaignUI == null) {
            campaignUI = TestMocks.mock(CampaignUIAPI.class);
            when(sector().getCampaignUI()).thenReturn(campaignUI);
        }
        return campaignUI;
    }

    public IntelManagerAPI intelManager() {
        if (intelManager == null) {
            intelManager = TestMocks.mock(IntelManagerAPI.class);
            when(sector().getIntelManager()).thenReturn(intelManager);
        }
        return intelManager;
    }

    public TestCombat combat() {
        if (combat == null) {
            combat = new TestCombat();
            global.when(Global::getCombatEngine).thenReturn(combat.engine());
            global.when(Global::getCurrentState).thenReturn(GameState.COMBAT);
            settings();
        }
        return combat;
    }

    public CombatEngineAPI engine() {
        return combat().engine();
    }

    public TestLuna luna() {
        return luna;
    }

    @Override
    public void close() {
        if (luna != null) {
            luna.close();
            luna = null;
        }
        if (global != null) {
            global.close();
            global = null;
        }
        settings = null;
        modManager = null;
        enabledModIds.clear();
        hullModSpecsById.clear();
        weaponSpecsById.clear();
        variantsById.clear();
        fighterWingSpecsById.clear();
        sector = null;
        persistentData.clear();
        sectorMemory = null;
        playerMemory = null;
        playerFleet = null;
        playerFleetData = null;
        cargo = null;
        clock = null;
        campaignUI = null;
        intelManager = null;
        combat = null;
    }
}
