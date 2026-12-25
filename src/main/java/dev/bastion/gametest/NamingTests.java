package dev.bastion.gametest;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.bastion.Bastion;
import dev.bastion.weapon.WeaponModuleItem;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Turret naming overhaul (0.6.0, spec 2026-12-12 "naming overhaul", user "setuju" 20:09): every turret module's new name in
 * both languages (English in id_id too), a "Formerly" / "Dulu" line wherever a language's name changed, no old turret name
 * left where a player reads it, and no two items or blocks sharing a name. Display text only: the ids stay.
 */
@GameTestHolder(Bastion.MOD_ID)
@PrefixGameTestTemplate(false)
public class NamingTests {
    private static final String ARENA = "arena";
    /** id, name before 0.6.0 in en_us, in id_id, new name (both languages). */
    static final String[][] NAMES = {
            {"gun_turret", "Gun Turret", "Turret Senapan", "Sentry Mk1"},
            {"gun_turret_mk2", "Gun Turret Mk2", "Turret Senapan Mk2", "Sentry Mk2"},
            {"executioner_turret", "Executioner", "Executioner", "Executioner Rifle"},
            {"machine_gun_turret", "Machine Gun Turret", "Turret Senapan Mesin", "Gatling Mk1"},
            {"machine_gun_turret_mk2", "Machine Gun Turret Mk2", "Turret Senapan Mesin Mk2", "Gatling Mk2"},
            {"autocannon_turret", "Autocannon Turret", "Turret Autocannon", "Vulcan Autocannon"},
            {"shotgun_turret", "Shotgun Turret", "Turret Shotgun", "Scattergun Mk1"},
            {"shotgun_turret_mk2", "Shotgun Turret Mk2", "Turret Shotgun Mk2", "Scattergun Mk2"},
            {"flak_cannon_turret", "Flak Cannon Turret", "Turret Meriam Flak", "Hellstorm Flak Cannon"},
            {"flamethrower_turret", "Flamethrower Turret", "Turret Pelontar Api", "Incinerator Mk1"},
            {"flamethrower_turret_mk2", "Flamethrower Turret Mk2", "Turret Pelontar Api Mk2", "Incinerator Mk2"},
            {"blue_inferno_turret", "Blue Inferno", "Blue Inferno", "Blue Inferno"},
            {"laser_rifle_turret", "Laser Rifle Turret", "Turret Senapan Laser", "Beam Lance Mk1"},
            {"laser_rifle_turret_mk2", "Laser Rifle Turret Mk2", "Turret Senapan Laser Mk2", "Beam Lance Mk2"},
            {"laser_scythe_turret", "Laser Scythe", "Laser Scythe", "Laser Scythe"},
            {"anti_air_turret", "Anti-Air Turret", "Turret Anti-Udara", "Interceptor Mk1"},
            {"anti_air_turret_mk2", "Anti-Air Turret Mk2", "Turret Anti-Udara Mk2", "Interceptor Mk2"},
            {"skyguard_turret", "Skyguard", "Skyguard", "Aegis Skyguard"},
            {"cobblestone_turret", "Cobblestone Turret", "Turret Batu", "Cobble Slinger"},
            {"snowball_repeater", "Snowball Repeater", "Pelontar Bola Salju", "Snow Repeater"},
            {"potato_shotgun", "Potato Shotgun", "Shotgun Kentang", "Spud Blaster"},
            {"arrow_launcher", "Arrow Launcher", "Pelontar Panah", "Volley Launcher"},
            {"sniper_turret", "Sniper Turret", "Turret Sniper", "Longshot Mk1"},
            {"sniper_turret_mk2", "Longshot Mk2", "Longshot Mk2", "Longshot Mk2"},
            {"reaper_turret", "Reaper Marksman", "Reaper Marksman", "Reaper Marksman"},
            {"rocket_launcher_turret", "Rocket Launcher Turret", "Turret Peluncur Roket", "Salvo Pod Mk1"},
            {"rocket_launcher_turret_mk2", "Salvo Pod Mk2", "Salvo Pod Mk2", "Salvo Pod Mk2"},
            {"cluster_battery_turret", "Devastator Cluster Battery", "Devastator Cluster Battery", "Devastator Cluster Battery"},
            {"repulsor_turret", "Repulsor", "Repulsor", "Repulsor Mk1"},
            {"repulsor_turret_mk2", "Repulsor Mk2", "Repulsor Mk2", "Repulsor Mk2"},
            {"ion_rifle_turret", "Ion Rifle Turret", "Turret Senapan Ion", "Ion Projector Mk1"},
            {"ion_rifle_turret_mk2", "Ion Projector Mk2", "Ion Projector Mk2", "Ion Projector Mk2"},
            {"ion_resonator_turret", "Phased Ion Resonator", "Phased Ion Resonator", "Phased Ion Resonator"},
            {"plasma_repeater_turret", "Plasma Repeater Turret", "Turret Pelontar Plasma", "Plasma Repeater Mk1"},
            {"hyperion_array_turret", "Hyperion Plasma Array", "Hyperion Plasma Array", "Hyperion Plasma Array"},
            {"plasma_repeater_turret_mk2", "Plasma Repeater Mk2", "Plasma Repeater Mk2", "Plasma Repeater Mk2"},
            {"mortar_turret", "Mortar Turret", "Turret Mortir", "Hellfire Mortar Mk1"},
            {"mortar_turret_mk2", "Hellfire Mortar Mk2", "Hellfire Mortar Mk2", "Hellfire Mortar Mk2"},
            {"oblivion_turret", "Oblivion Rail-Cannon", "Oblivion Rail-Cannon", "Oblivion Rail-Cannon"},
            {"harbinger_turret", "Harbinger Swarm Array", "Harbinger Swarm Array", "Harbinger Swarm Array"},
            {"firestorm_turret", "Cataclysm Firestorm", "Cataclysm Firestorm", "Cataclysm Firestorm"},
            {"railgun_turret", "Railgun Turret", "Turret Railgun", "Railgun Mk1"},
            {"railgun_turret_mk2", "Railgun Mk2", "Railgun Mk2", "Railgun Mk2"},
            {"tesla_turret", "Tesla Coil Turret", "Turret Kumparan Tesla", "Tesla Coil Mk1"},
            {"tesla_turret_mk2", "Tesla Coil Mk2", "Tesla Coil Mk2", "Tesla Coil Mk2"},
            {"thunderhead_turret", "Thunderhead Obelisk", "Thunderhead Obelisk", "Thunderhead Obelisk"},
            {"plasma_cannon_turret", "Plasma Cannon Turret", "Turret Meriam Plasma", "Plasma Cannon Mk1"},
            {"plasma_cannon_turret_mk2", "Plasma Cannon Mk2", "Plasma Cannon Mk2", "Plasma Cannon Mk2"},
            {"supernova_cannon_turret", "Supernova Cannon", "Supernova Cannon", "Supernova Cannon"},
            {"missile_launcher_turret", "Missile Launcher Turret", "Turret Peluncur Misil", "Hydra Missile Pod Mk1"},
            {"missile_launcher_turret_mk2", "Hydra Missile Pod Mk2", "Hydra Missile Pod Mk2", "Hydra Missile Pod Mk2"},
            {"repulsor_dome_turret", "Repulsor Dome", "Kubah Repulsor", "Repulsor Dome"},
            {"javelin_turret", "Javelin Missile Turret", "Turret Rudal Javelin", "Javelin"},
            {"brood_cannon_turret", "Brood Cannon Turret", "Turret Meriam Induk", "Broodmother Cannon"},
            {"hive_carrier_turret", "Hive Carrier Turret", "Turret Kapal Induk Sarang", "Hive Carrier"}
    };
    /** Old turret names a player must no longer read, per language (whole words, case-sensitive), once the new names are cut out. */
    private static final List<String> OLD_EN = List.of("Gun Turret", "the Gun", "Gun's", "Machine Gun", "Shotgun", "Flamethrower", "Laser Rifle",
            "Anti-Air", "Sniper Turret", "Sniper charges", "Sniper fires", "Rocket Launcher", "Rocket and Missile", "Missile Launcher", "Cobblestone Turret",
            "Snowball Repeater", "Arrow Launcher", "Ion Rifle", "Mortar Turret", "Mortar fires", "Brood Cannon", "Autocannon", "Flak Cannon",
            "Tesla Coil Turret", "Railgun Turret", "Plasma Cannon Turret", "Plasma Repeater Turret", "Javelin Missile Turret", "Hive Carrier Turret",
            "Skyguard", "Executioner");
    private static final List<String> OLD_ID = List.of("Turret Senapan", "Senapan Mesin", "Machine Gun", "Turret Shotgun", "Shotgun", "Pelontar Api",
            "Senapan Laser", "Anti-Udara", "Meriam Flak", "Turret Batu", "Pelontar Bola Salju", "Pelontar Panah", "Peluncur Roket", "Peluncur Misil",
            "Missile Launcher", "Rocket Launcher", "Kumparan Tesla", "Turret Mortir", "Meriam Induk", "Kapal Induk Sarang", "Pelontar Plasma",
            "Meriam Plasma", "Senapan Ion", "Turret Sniper", "Turret Railgun", "Turret Autocannon", "Turret Rudal", "Kubah Repulsor", "seperti Gun",
            "Skyguard", "Executioner");
    /** Kept names that hold an old word: the Mk3 parts still carry their turret's codename, and subtitles name the Mortars without their Mk. */
    private static final List<String> KEPT = List.of("Hellfire Mortar", "Skyguard Pods", "Skyguard Radar", "Pod Skyguard", "Radar Skyguard", "Executioner Barrel",
            "Executioner Scope", "Laras Executioner", "Teropong Executioner");
    private static final List<String> CHECKED = List.of("item.", "block.", "subtitles.", "tooltip.", "jei.", "research.", "codex.", "message.", "gui.", "screen.", "entity.");

    static JsonObject lang(String lang) {
        try (InputStream in = NamingTests.class.getResourceAsStream("/assets/bastion/lang/" + lang + ".json")) {
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String get(JsonObject lang, String key) {
        return lang.has(key) ? lang.get(key).getAsString() : null;
    }

    /** The table covers exactly the registered turret modules (a module added later must join it). */
    @GameTest(template = ARENA)
    public static void everyTurretModuleIsInTheTable(GameTestHelper helper) {
        Set<String> registered = BuiltInRegistries.ITEM.stream().filter(i -> i instanceof WeaponModuleItem)
                .map(i -> BuiltInRegistries.ITEM.getKey(i).getPath()).collect(Collectors.toSet());
        Set<String> table = Arrays.stream(NAMES).map(r -> r[0]).collect(Collectors.toSet());
        helper.assertTrue(registered.equals(table), "registered but not in the table: " + registered.stream().filter(s -> !table.contains(s)).toList()
                + ", in the table but not registered: " + table.stream().filter(s -> !registered.contains(s)).toList());
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void turretsWearTheirNewNames(GameTestHelper helper) {
        for (String code : List.of("en_us", "id_id")) {
            JsonObject lang = lang(code);
            for (String[] row : NAMES) {
                String name = get(lang, "item.bastion." + row[0]);
                helper.assertTrue(row[3].equals(name), code + " " + row[0] + " is \"" + name + "\", expected \"" + row[3] + "\"");
            }
        }
        helper.succeed();
    }

    /** A Formerly line in a language exactly where that language's name changed, naming the old one word for word. */
    @GameTest(template = ARENA)
    public static void renamedTurretsSayWhatTheyWere(GameTestHelper helper) {
        for (int col : new int[]{1, 2}) {
            String code = col == 1 ? "en_us" : "id_id", prefix = col == 1 ? "Formerly: " : "Dulu: ";
            JsonObject lang = lang(code);
            for (String[] row : NAMES) {
                String key = "tooltip.bastion.formerly." + row[0], line = get(lang, key);
                String expected = row[col].equals(row[3]) ? null : prefix + row[col];
                helper.assertTrue(java.util.Objects.equals(expected, line), code + " " + key + " is \"" + line + "\", expected \"" + expected + "\"");
            }
        }
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void noTwoItemsShareAName(GameTestHelper helper) {
        for (String code : List.of("en_us", "id_id")) {
            Map<String, String> seen = new HashMap<>();
            for (var entry : lang(code).entrySet()) {
                String key = entry.getKey();
                boolean named = key.startsWith("item.bastion.") || key.startsWith("block.bastion.");
                if (!named || key.split("\\.").length != 3) continue;
                String other = seen.put(entry.getValue().getAsString(), key);
                helper.assertTrue(other == null || other.substring(other.indexOf('.')).equals(key.substring(key.indexOf('.'))), // a block and its item may share one
                        code + ": " + other + " and " + key + " are both \"" + entry.getValue().getAsString() + "\"");
            }
        }
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void noOldTurretNameLeft(GameTestHelper helper) {
        for (String code : List.of("en_us", "id_id")) {
            List<Pattern> old = (code.equals("en_us") ? OLD_EN : OLD_ID).stream().map(o -> Pattern.compile("\\b" + Pattern.quote(o) + "\\b")).toList();
            for (var entry : lang(code).entrySet()) {
                String key = entry.getKey(), value = entry.getValue().getAsString();
                if (CHECKED.stream().noneMatch(key::startsWith) || key.startsWith("tooltip.bastion.formerly.")) continue;
                for (String[] row : NAMES) value = value.replace(row[3], "#"); // the new names may hold an old word ("Vulcan Autocannon")
                for (String kept : KEPT) value = value.replace(kept, "#");
                for (Pattern p : old) helper.assertTrue(!p.matcher(value).find(), code + " " + key + " still names the old \"" + p.pattern() + "\": " + entry.getValue().getAsString());
            }
        }
        helper.succeed();
    }
}
