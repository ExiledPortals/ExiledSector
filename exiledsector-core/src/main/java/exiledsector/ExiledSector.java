package exiledsector;

import exiledsector.domain.DomainContributions;
import exiledsector.domain.ExiledSectorDomain;
import exiledsector.items.ItemType;
import exiledsector.items.ItemTypeSupport;
import exiledsector.items.ItemTypes;

import java.util.ArrayList;
import java.util.List;

public final class ExiledSector {

    public static final String LOG_PREFIX = "[ExiledSector] ";
    public static final String MOD_ID = "exiledSector";
    public static final String CONFIG_DIRECTORY = "data/config/exiledSector/";
    private static final String CORE_STRINGS_DIRECTORY = "data/strings/exiledSector/core/";
    private static final String KEY_PREFIX = "exiledSector_";

    private static final DomainContributions<ExiledSectorDomain> ENABLED_DOMAINS = new DomainContributions<>(List::of);
    private static volatile List<ExiledSectorDomain> installedDomains;

    private ExiledSector() {
    }

    public static synchronized void install(List<ExiledSectorDomain> domains) {
        if (installedDomains != null) {
            if (!domainClasses(installedDomains).equals(domainClasses(domains))) {
                throw new IllegalStateException("Exiled Sector's domains are already installed as " + domainClasses(installedDomains));
            }
            return;
        }
        List<ExiledSectorDomain> installing = List.copyOf(domains);
        installing.forEach(domain -> domain.itemTypes().forEach(ItemTypes::register));
        installedDomains = installing;
    }

    public static String configPath(String fileName) {
        return CONFIG_DIRECTORY + fileName;
    }

    public static List<String> stringsDirectories() {
        List<String> directories = new ArrayList<>();
        directories.add(CORE_STRINGS_DIRECTORY);
        domains().forEach(domain -> directories.add(domain.stringsDirectory()));
        return directories;
    }

    public static List<String> stringsPaths(String fileName) {
        return stringsDirectories().stream().map(directory -> directory + fileName).toList();
    }

    public static String key(String name) {
        return KEY_PREFIX + name;
    }

    public static List<ExiledSectorDomain> domains() {
        List<ExiledSectorDomain> domains = installedDomains;
        return domains == null ? List.of() : domains;
    }

    public static List<ExiledSectorDomain> enabledDomains() {
        return ENABLED_DOMAINS.all();
    }

    public static boolean domainEnabledFor(ItemType type) {
        for (ExiledSectorDomain domain : domains()) {
            if (domain.itemTypes().stream().anyMatch(support -> support.type() == type)) {
                return domain.enabled();
            }
        }
        return false;
    }

    public static boolean anyEnabledDomainTakesCraftingItems() {
        return enabledDomains().stream().flatMap(domain -> domain.itemTypes().stream()).anyMatch(ItemTypeSupport::takesCraftingItem);
    }

    private static List<Class<?>> domainClasses(List<ExiledSectorDomain> domains) {
        return domains.stream().<Class<?>>map(Object::getClass).toList();
    }
}
