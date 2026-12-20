package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.FactionSpecAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.ids.Factions;
import com.fs.starfarer.api.impl.campaign.ids.FleetTypes;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.ProjectFiles;
import exiledsector.Seeds;
import exiledsector.TestCsv;
import exiledsector.skills.npc.level.NpcBuildQuality;
import exiledsector.skills.npc.splash.NpcSplashPool;
import exiledsector.skills.npc.splash.NpcSplashRates;
import exiledsector.skills.npc.splash.NpcSplashStops;
import exiledsector.skills.npc.splash.NpcSplashes;
import exiledsector.skills.npc.theme.NpcFleetThemeRecord;
import exiledsector.skills.npc.weapon.NpcWeaponOverrides;
import exiledsector.skills.npc.weapon.NpcWeaponProfile;
import exiledsector.skills.npc.weapon.NpcWeaponProfiles;
import exiledsector.skills.npc.weapon.VanillaWeaponData;
import exiledsector.testkit.TestFleet;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.mockito.Mockito;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.StringJoiner;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.when;

class VanillaSplashSampleTest {

    private static final Path SAMPLE_FILE = Path.of("target", "npc-splash-sample.txt");
    private static final List<String> SAMPLED_FACTIONS = List.of(Factions.HEGEMONY, Factions.TRITACHYON, Factions.PIRATES, Factions.LUDDIC_CHURCH,
            Factions.LUDDIC_PATH, Factions.PERSEAN, Factions.DIKTAT, Factions.LIONS_GUARD, Factions.INDEPENDENT, Factions.MERCENARY,
            Factions.SCAVENGERS);
    private static final List<String[]> SAMPLED_FLEETS = List.of(
            new String[]{Factions.HEGEMONY, FleetTypes.PATROL_MEDIUM, null},
            new String[]{Factions.TRITACHYON, FleetTypes.PATROL_MEDIUM, null},
            new String[]{Factions.LUDDIC_CHURCH, FleetTypes.PATROL_MEDIUM, null},
            new String[]{Factions.DIKTAT, FleetTypes.PATROL_MEDIUM, null},
            new String[]{Factions.PERSEAN, FleetTypes.PATROL_MEDIUM, null},
            new String[]{Factions.INDEPENDENT, FleetTypes.PATROL_MEDIUM, null},
            new String[]{Factions.INDEPENDENT, FleetTypes.SCAVENGER_MEDIUM, null},
            new String[]{Factions.MERCENARY, FleetTypes.MERC_PRIVATEER, null},
            new String[]{Factions.PIRATES, FleetTypes.PATROL_MEDIUM, null},
            new String[]{Factions.PIRATES, FleetTypes.RAIDER, null},
            new String[]{Factions.PIRATES, FleetTypes.PATROL_MEDIUM, "pirate_raider_pack"},
            new String[]{Factions.LUDDIC_PATH, FleetTypes.RAIDER, null});
    private static final int SEEDS_PER_VARIANT = 10;
    private static final int LISTED_SPLASHES = 10;
    private static final float[] FIT_PERCENTILES = {0.1f, 0.5f, 0.9f};
    private static final Path RATE_FILE = Path.of("target", "npc-splash-rate-report.txt");
    private static final int RATE_FLEETS_PER_ROW = 25;
    private static final int SHIPS_PER_RATE_FLEET = 8;
    private static final float RATE_SIGMAS = 3f;

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();
    private VanillaShipData ships;
    private final List<WeaponSpecAPI> weaponSpecs = new ArrayList<>();
    private final Map<String, Set<String>> knownWeaponIdsByFaction = new TreeMap<>();
    private final Map<String, FactionAPI> factionsById = new TreeMap<>();

    private record FactionResult(String text, float placeableShare) {
    }

    @BeforeEach
    void installVanilla() throws Exception {
        assumeTrue(VanillaWeaponData.available(), "No vanilla game data at " + VanillaWeaponData.GAME_DATA_FOLDER);
        VanillaWeaponData weapons = VanillaWeaponData.load();
        weapons.install(game);
        weaponSpecs.addAll(weapons.specs());
        ships = VanillaShipData.load();
        List<ShipVariantAPI> stockVariants = new ArrayList<>();
        for (VanillaShipData.StockVariant stock : ships.variants()) {
            stockVariants.add(variant(stock));
        }
        game.variants(stockVariants.toArray(ShipVariantAPI[]::new));
        TestCsv.serve(game.settings(), NpcWeaponOverrides.WEAPON_COLUMN, NpcWeaponOverrides.DATA_PATH,
                ProjectFiles.csvRows(NpcWeaponOverrides.DATA_PATH));
        NpcWeaponOverrides.load();
        TestCsv.serve(game.settings(), NpcSplashStops.WEAPON_COLUMN, NpcSplashStops.DATA_PATH, ProjectFiles.csvRows(NpcSplashStops.DATA_PATH));
        TestCsv.serve(game.settings(), NpcSplashRates.SOURCE_COLUMN, NpcSplashRates.DATA_PATH, ProjectFiles.csvRows(NpcSplashRates.DATA_PATH));
        NpcSplashes.load();
        knownWeaponIdsByFaction.putAll(weapons.knownWeaponIdsByFaction());
        Map<String, Set<String>> knownHullIdsByFaction = ships.knownHullIdsByFaction();
        List<FactionSpecAPI> factionSpecs = new ArrayList<>();
        knownWeaponIdsByFaction.forEach((factionId, knownWeaponIds) -> {
            Set<String> knownHullIds = knownHullIdsByFaction.getOrDefault(factionId, Set.of());
            FactionAPI faction = mock(FactionAPI.class);
            when(faction.getId()).thenReturn(factionId);
            when(faction.getKnownWeapons()).thenReturn(knownWeaponIds);
            when(faction.getKnownShips()).thenReturn(knownHullIds);
            when(faction.isWeaponKnownAt(anyString(), any())).thenReturn(true);
            when(faction.isShipKnownAt(anyString(), any())).thenReturn(true);
            factionsById.put(factionId, faction);
            FactionSpecAPI spec = mock(FactionSpecAPI.class);
            when(spec.getId()).thenReturn(factionId);
            when(spec.getKnownWeapons()).thenReturn(knownWeaponIds);
            factionSpecs.add(spec);
        });
        when(game.settings().getAllFactionSpecs()).thenReturn(factionSpecs);
        List<com.fs.starfarer.api.combat.ShipHullSpecAPI> hullSpecs = new ArrayList<>();
        ships.hullsById().values().forEach(hull -> hullSpecs.add(hull.spec()));
        when(game.settings().getAllShipHullSpecs()).thenReturn(hullSpecs);
    }

    private ShipVariantAPI variant(VanillaShipData.StockVariant stock) {
        TestVariant variant = TestVariant.variant().hullVariantId(stock.variantId()).hullSpec(ships.hullsById().get(stock.hullId()).spec())
                .flux(stock.vents(), stock.capacitors());
        stock.weaponIdsBySlot().forEach((slotId, weaponId) -> {
            WeaponSpecAPI spec = game.settings().getWeaponSpec(weaponId);
            if (spec != null) {
                variant.weapon(slotId, spec);
            }
        });
        return variant.build();
    }

    @Test
    void writesWhatVanillaFactionsWouldSplash() throws Exception {
        StringBuilder sample = new StringBuilder("What vanilla factions would splash into the stock variants of their own hulls, real slots, "
                + SEEDS_PER_VARIANT + " ships per variant, every ship trying, tier cap 3, OP from vents and capacitors only\n");
        Map<String, Float> placeableShareByFaction = new HashMap<>();
        for (String factionId : SAMPLED_FACTIONS) {
            FactionAPI faction = factionsById.get(factionId);
            if (faction != null) {
                FactionResult result = factionSample(faction);
                placeableShareByFaction.put(factionId, result.placeableShare());
                sample.append(result.text());
            }
        }
        sample.append("\nExpected share of ships carrying a splash: table ship chance times the share of that faction's ships that have a slot for one\n");
        for (String[] fleet : SAMPLED_FLEETS) {
            NpcSplashRates.Rate rate = NpcSplashRates.of(new NpcSplashRates.FleetToSplash(fleet[0], fleet[1], fleet[2], false, NpcBuildQuality.FACTION,
                    1f, null));
            float placeable = placeableShareByFaction.getOrDefault(fleet[0], 0f);
            sample.append(String.format(Locale.ROOT, "  %s %s%s: table %.0f%%, slot found %.0f%%, real %.1f%%%n", fleet[0], fleet[1],
                    fleet[2] == null ? "" : " " + fleet[2], 100f * rate.shipChance(), 100f * placeable, 100f * rate.shipChance() * placeable));
        }
        Files.createDirectories(SAMPLE_FILE.getParent());
        Files.writeString(SAMPLE_FILE, sample.toString(), StandardCharsets.UTF_8);
        System.out.println(sample);

        assertFalse(NpcSplashPool.forFaction(factionsById.get(Factions.HEGEMONY), null).candidates().isEmpty());
    }

    @Test
    void reportsTheSplashRateAmongShipsWithRoomAgainstTheTable() throws Exception {
        StringBuilder sample = new StringBuilder("Splashes from our inflater's splash step, " + RATE_FLEETS_PER_ROW + " fleets of " + SHIPS_PER_RATE_FLEET
                + " ships from the faction's stock variants, faction build quality. room: the share of ships with a slot a splash could take at the "
                + "fleet's tier cap. reached: the share of ships with room that got a splash, against the table's ship chance. all: the share of "
                + "every ship that got one\n");
        sample.append(String.format(Locale.ROOT, "  %-40s %7s %8s %9s %8s%n", "fleet", "table", "room", "reached", "all"));
        List<String> problems = new ArrayList<>();
        for (String[] fleetRow : SAMPLED_FLEETS) {
            NpcSplashRates.Rate rate = NpcSplashRates.of(new NpcSplashRates.FleetToSplash(fleetRow[0], fleetRow[1], fleetRow[2], false,
                    NpcBuildQuality.FACTION, 1f, null));
            int shipsSampled = 0;
            int shipsWithRoom = 0;
            int shipsSplashed = 0;
            for (int fleetIndex = 0; fleetIndex < RATE_FLEETS_PER_ROW; fleetIndex++) {
                SampledFleet sampled = sampledFleet(fleetRow, fleetIndex);
                List<NpcSplashPool.Candidate> candidates = NpcSplashPool.forFaction(sampled.faction(), null).candidates();
                List<Boolean> roomByShip = new ArrayList<>();
                for (NpcWeaponStep.ShipFit shipFit : sampled.shipFits()) {
                    roomByShip.add(sampled.splashes().hasRoom(shipFit, candidates, rate.maxTier()));
                }
                sampled.splashes().place(sampled.shipFits(), sampled.faction(), 1f, null);
                for (int shipIndex = 0; shipIndex < SHIPS_PER_RATE_FLEET; shipIndex++) {
                    boolean splashed = carriesSplash(sampled.shipFits().get(shipIndex));
                    if (splashed && !roomByShip.get(shipIndex)) {
                        problems.add(fleetRow[0] + " " + fleetRow[1] + " splashed a ship without room");
                    }
                    shipsSampled++;
                    shipsWithRoom += roomByShip.get(shipIndex) ? 1 : 0;
                    shipsSplashed += splashed ? 1 : 0;
                }
                forgetInvocations(sampled);
            }
            float reached = shipsSplashed / (float) Math.max(1, shipsWithRoom);
            String label = fleetRow[0] + " " + fleetRow[1] + (fleetRow[2] == null ? "" : " " + fleetRow[2]);
            sample.append(String.format(Locale.ROOT, "  %-40s %6.0f%% %7.1f%% %8.1f%% %7.1f%%%n", label, 100f * rate.shipChance(),
                    100f * shipsWithRoom / shipsSampled, 100f * reached, 100f * shipsSplashed / shipsSampled));
            float samplingError = (float) Math.sqrt(rate.shipChance() * (1f - rate.shipChance()) / Math.max(1, shipsWithRoom));
            if (Math.abs(reached - rate.shipChance()) > RATE_SIGMAS * samplingError) {
                problems.add(label + " reached " + reached + " of its ships with room against " + rate.shipChance());
            }
        }
        Files.createDirectories(RATE_FILE.getParent());
        Files.writeString(RATE_FILE, sample.toString(), StandardCharsets.UTF_8);
        System.out.println(sample);

        assertEquals(List.of(), problems);
    }

    private record SampledFleet(FactionAPI faction, List<NpcWeaponStep.ShipFit> shipFits, NpcShipSplashes splashes) {
    }

    private void forgetInvocations(SampledFleet sampled) {
        sampled.shipFits().forEach(this::forgetInvocations);
    }

    private void forgetInvocations(NpcWeaponStep.ShipFit shipFit) {
        Mockito.clearInvocations(weaponSpecs.toArray());
        Mockito.clearInvocations(game.settings(), game.sector());
        List<Object> touched = new ArrayList<>(List.of(shipFit.member(), shipFit.member().getVariant(), shipFit.template()));
        ShipHullSpecAPI hullSpec = shipFit.template().getHullSpec();
        if (hullSpec != null) {
            touched.add(hullSpec);
            touched.addAll(hullSpec.getAllWeaponSlotsCopy());
        }
        touched.stream().filter(candidate -> mockingDetails(candidate).isMock()).forEach(Mockito::clearInvocations);
    }

    private SampledFleet sampledFleet(String[] fleetRow, int fleetIndex) {
        FactionAPI faction = factionsById.get(fleetRow[0]);
        List<VanillaShipData.StockVariant> stocks = ships.variants().stream().filter(stock -> faction.getKnownShips().contains(stock.hullId())).toList();
        Random pickRandom = Seeds.random(String.join("|", fleetRow[0], fleetRow[1], String.valueOf(fleetRow[2]), String.valueOf(fleetIndex)));
        SampleOrdnance ordnance = new SampleOrdnance();
        List<NpcWeaponStep.ShipFit> shipFits = new ArrayList<>();
        List<FleetMemberAPI> members = new ArrayList<>();
        for (int shipIndex = 0; shipIndex < SHIPS_PER_RATE_FLEET; shipIndex++) {
            VanillaShipData.StockVariant stock = stocks.get(pickRandom.nextInt(stocks.size()));
            ShipVariantAPI template = game.settings().getVariant(stock.variantId());
            ShipVariantAPI fitted = template.clone();
            ordnance.register(fitted);
            FleetMemberAPI member = TestMember.member(fleetRow[0] + fleetIndex + "_" + shipIndex).shipName("ISS " + fleetIndex + " " + shipIndex)
                    .hullSpec(template.getHullSpec()).variant(fitted).build();
            members.add(member);
            shipFits.add(new NpcWeaponStep.ShipFit(member, template, null, null, false, false));
        }
        CampaignFleetAPI fleet = TestFleet.fleet().faction(fleetRow[0]).members(members.toArray(FleetMemberAPI[]::new)).build();
        when(fleet.getId()).thenReturn(fleetRow[0] + "_" + fleetRow[1] + "_" + fleetIndex);
        fleet.getMemoryWithoutUpdate().set(MemFlags.MEMORY_KEY_FLEET_TYPE, fleetRow[1]);
        if (fleetRow[2] != null) {
            fleet.getMemoryWithoutUpdate().set(NpcFleetThemeRecord.THEME_MEMORY_KEY, fleetRow[2]);
        }
        return new SampledFleet(faction, shipFits, new NpcShipSplashes(fleet, NpcBuildQuality.FACTION, ordnance));
    }

    private static boolean carriesSplash(NpcWeaponStep.ShipFit shipFit) {
        ShipVariantAPI fitted = shipFit.member().getVariant();
        for (String slotId : fitted.getFittedWeaponSlots()) {
            if (!fitted.getWeaponId(slotId).equals(shipFit.template().getWeaponId(slotId))) {
                return true;
            }
        }
        return false;
    }

    @Test
    void theSplashScalingStartsAtTheVanillaCountOfEligibleWeapons() {
        assertEquals(NpcSplashRates.VANILLA_ELIGIBLE_WEAPONS, NpcSplashPool.eligibleCount());
    }

    @Test
    void noVanillaHardStopIsEverACandidate() {
        for (FactionAPI faction : factionsById.values()) {
            for (NpcSplashPool.Candidate candidate : NpcSplashPool.forFaction(faction, null).candidates()) {
                WeaponSpecAPI spec = candidate.spec();
                assertTrue(spec.getTags().stream().noneMatch(NpcSplashStops.STOP_TAGS::contains), faction.getId() + " " + spec.getWeaponId());
                assertFalse(faction.getKnownWeapons().contains(spec.getWeaponId()), faction.getId() + " " + spec.getWeaponId());
            }
        }
    }

    private FactionResult factionSample(FactionAPI faction) {
        NpcSplashPool.FactionPool pool = NpcSplashPool.forFaction(faction, null);
        SampleOrdnance ordnance = new SampleOrdnance();
        NpcShipSplashes splashes = new NpcShipSplashes(null, NpcBuildQuality.FACTION, ordnance);
        Map<String, Integer> picks = new HashMap<>();
        int tried = 0;
        int splashed = 0;
        for (VanillaShipData.StockVariant stock : ships.variants()) {
            if (!faction.getKnownShips().contains(stock.hullId())) {
                continue;
            }
            ShipVariantAPI template = game.settings().getVariant(stock.variantId());
            for (long seed = 0; seed < SEEDS_PER_VARIANT; seed++) {
                ShipVariantAPI fitted = template.clone();
                ordnance.register(fitted);
                FleetMemberAPI member = TestMember.member(stock.variantId() + seed).hullSpec(template.getHullSpec()).variant(fitted).build();
                NpcWeaponStep.ShipFit shipFit = new NpcWeaponStep.ShipFit(member, template, null, null, false, false);
                tried++;
                boolean splashedShip = splashes.splashShip(shipFit, pool.candidates(), NpcSplashRates.HIGHEST_TIER,
                        Seeds.random(stock.variantId() + "|" + seed));
                forgetInvocations(shipFit);
                if (splashedShip) {
                    splashed++;
                    for (String slotId : fitted.getFittedWeaponSlots()) {
                        String weaponId = fitted.getWeaponId(slotId);
                        if (!weaponId.equals(template.getWeaponId(slotId))) {
                            picks.merge(weaponId, 1, Integer::sum);
                            break;
                        }
                    }
                }
            }
        }
        Map<String, Float> fitById = new HashMap<>();
        pool.candidates().forEach(candidate -> fitById.put(candidate.weaponId(), candidate.fit()));
        int totalPicks = picks.values().stream().mapToInt(Integer::intValue).sum();
        StringJoiner top = new StringJoiner(", ");
        picks.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
                .limit(LISTED_SPLASHES).forEach(pick -> top.add(String.format(Locale.ROOT, "%s %.0f%% (fit %.2f)", pick.getKey(),
                        100f * pick.getValue() / totalPicks, fitById.getOrDefault(pick.getKey(), 0f))));
        float placeableShare = tried == 0 ? 0f : splashed / (float) tried;
        String text = String.format(Locale.ROOT, "%s: knows %d weapons and %d hulls; unknown-weapon fits %s; %d candidates; %d of %d ships (%.0f%%) "
                        + "had a slot for one; most splashed: %s%n", faction.getId(), faction.getKnownWeapons().size(), faction.getKnownShips().size(),
                fitDistribution(faction, pool), pool.candidates().size(), splashed, tried, 100f * placeableShare, top);
        return new FactionResult(text, placeableShare);
    }

    private String fitDistribution(FactionAPI faction, NpcSplashPool.FactionPool pool) {
        List<Float> fits = new ArrayList<>();
        for (WeaponSpecAPI spec : game.settings().getAllWeaponSpecs()) {
            NpcWeaponProfile profile = NpcWeaponProfiles.of(spec.getWeaponId());
            if (profile != null && !faction.getKnownWeapons().contains(spec.getWeaponId()) && !NpcSplashStops.stops(spec)) {
                fits.add(pool.profile().fitOf(spec, profile));
            }
        }
        fits.sort(Float::compare);
        StringJoiner percentiles = new StringJoiner(" ");
        for (float percentile : FIT_PERCENTILES) {
            percentiles.add(String.format(Locale.ROOT, "p%.0f %.2f", percentile * 100f, fits.isEmpty() ? 0f : fits.get(Math.round(percentile * (fits.size() - 1)))));
        }
        long aboveMinimum = pool.candidates().size();
        return String.format(Locale.ROOT, "%s max %.2f (%d weapons, %d pass)", percentiles, fits.isEmpty() ? 0f : fits.get(fits.size() - 1),
                fits.size(), aboveMinimum);
    }

    private final class SampleOrdnance implements NpcOrdnance {

        private final Map<ShipVariantAPI, Float> otherOrdnanceByVariant = new IdentityHashMap<>();

        void register(ShipVariantAPI variant) {
            float used = weaponOrdnance(variant) + variant.getNumFluxVents() + variant.getNumFluxCapacitors();
            otherOrdnanceByVariant.put(variant, Math.max(0f, hullOrdnance(variant) - used));
        }

        @Override
        public float weaponCost(WeaponSpecAPI weapon, ShipVariantAPI variant) {
            return ships.ordnanceOf(weapon);
        }

        @Override
        public float spareOrdnance(ShipVariantAPI variant) {
            return hullOrdnance(variant) - weaponOrdnance(variant) - variant.getNumFluxVents() - variant.getNumFluxCapacitors()
                    - otherOrdnanceByVariant.getOrDefault(variant, 0f);
        }

        @Override
        public void spendSpareOnFlux(ShipVariantAPI variant) {
        }

        private float hullOrdnance(ShipVariantAPI variant) {
            return ships.hullsById().get(variant.getHullSpec().getHullId()).ordnancePoints();
        }

        private float weaponOrdnance(ShipVariantAPI variant) {
            float ordnance = 0f;
            for (String slotId : variant.getFittedWeaponSlots()) {
                WeaponSlotAPI slot = variant.getHullSpec().getWeaponSlotAPI(slotId);
                if (slot != null && !slot.isBuiltIn()) {
                    ordnance += ships.ordnanceOf(variant.getWeaponSpec(slotId));
                }
            }
            return ordnance;
        }
    }
}
