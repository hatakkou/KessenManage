package dev.kessenmanage.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class KessenSettingsTest {
    private static final Logger QUIET_LOGGER = createQuietLogger();

    private static Logger createQuietLogger() {
        Logger logger = Logger.getAnonymousLogger();
        logger.setLevel(Level.OFF);
        return logger;
    }

    private static YamlConfiguration loadBundledConfig() throws IOException {
        try (InputStream stream = KessenSettingsTest.class.getResourceAsStream("/config.yml")) {
            assertNotNull(stream, "config.yml should be bundled as a resource");
            try (Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                return YamlConfiguration.loadConfiguration(reader);
            }
        }
    }

    private static YamlConfiguration parse(String yaml) {
        return YamlConfiguration.loadConfiguration(new StringReader(yaml));
    }

    private static String plain(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }

    @Test
    void bundledConfigLoadsDocumentedDefaults() throws IOException {
        KessenSettings settings = KessenSettings.load(loadBundledConfig(), QUIET_LOGGER);

        assertEquals(3, settings.countdownSeconds());
        assertTrue(settings.keepInventoryOnDeath());

        VictorySettings victory = settings.victory();
        assertEquals(200, victory.radius());
        assertEquals("%winner%の勝利！！", victory.titleFormat());
        assertEquals("", victory.subtitleFormat());
        assertEquals("%winner%が%loser%に決闘に勝った！", victory.broadcastFormat());
        assertEquals("決闘は引き分けに終わった！", victory.drawFormat());
        assertEquals(10, victory.fadeInTicks());
        assertEquals(70, victory.stayTicks());
        assertEquals(20, victory.fadeOutTicks());
        assertEquals("minecraft:ui.toast.challenge_complete", victory.soundKey().asString());
        assertEquals(1.0f, victory.soundVolume());
        assertEquals(1.0f, victory.soundPitch());
        Sound sound = victory.sound();
        assertEquals("minecraft:ui.toast.challenge_complete", sound.name().asString());
        assertEquals(Sound.Source.MASTER, sound.source());

        RewardSettings reward = settings.reward();
        assertFalse(reward.enabled());
        assertEquals(RewardRecipients.ALL_WINNERS, reward.recipients());
        assertEquals(2, reward.items().size());
        RewardItemSpec first = reward.items().get(0);
        assertEquals(Material.DIAMOND, first.material());
        assertEquals(3, first.amount());
        assertEquals("<aqua><bold>決闘の報酬</bold></aqua>", first.displayName());
        assertEquals(List.of("<gray>決闘に勝利した証</gray>"), first.lore());
        assertTrue(first.enchantments().isEmpty());
        RewardItemSpec second = reward.items().get(1);
        assertEquals(Material.IRON_SWORD, second.material());
        assertEquals(1, second.amount());
        assertEquals(Map.of("sharpness", 2, "unbreaking", 1), second.enchantments());

        assertEquals(60, settings.requestTimeoutSeconds());
        assertEquals(List.of("赤チーム", "青チーム", "緑チーム", "黄チーム"), settings.teamNames());
        assertEquals(4, settings.maxTeams());

        MenuItemSettings item = settings.menuItem();
        assertTrue(item.enabled());
        assertTrue(item.giveOnJoin());
        assertTrue(item.preventDrop());
        assertEquals(Material.BOOK, item.material());
        assertEquals("<gold><bold>決闘の書</bold></gold>", item.name());
        assertEquals(2, item.lore().size());

        assertFalse(settings.arenaEnabled());
        assertTrue(settings.arenaSpawns().isEmpty());

        ClearSettings clear = settings.clear();
        assertEquals(Material.GOLD_BLOCK, clear.markerMaterial());
        assertEquals(2000, clear.blocksPerTick());
    }

    @Test
    void defaultTitleAndBroadcastRenderExpectedJapaneseMessages() throws IOException {
        KessenSettings settings = KessenSettings.load(loadBundledConfig(), QUIET_LOGGER);
        VictorySettings victory = settings.victory();

        assertEquals("Aliceの勝利！！", plain(victory.title("Alice")));
        assertEquals("", plain(victory.subtitle("Alice")));
        assertEquals("AliceがBobに決闘に勝った！", plain(victory.broadcast("Alice", "Bob")));
        assertEquals("赤チームが青チーム、緑チームに決闘に勝った！",
                plain(victory.broadcast("赤チーム", "青チーム、緑チーム")));
        assertEquals("決闘は引き分けに終わった！", plain(victory.drawMessage()));
    }

    @Test
    void placeholderValuesAreNotInterpretedAsMiniMessage() throws IOException {
        KessenSettings settings = KessenSettings.load(loadBundledConfig(), QUIET_LOGGER);
        VictorySettings victory = settings.victory();

        Component title = victory.title("<red>Alice</red>");
        assertEquals("<red>Alice</red>の勝利！！", plain(title));
        assertTrue(title.children().isEmpty()
                        || title.children().stream().noneMatch(child -> child.color() != null),
                "winner name should be inserted as plain text, not parsed tags");

        Component broadcast = victory.broadcast("A<gold>B", "C<bold>D");
        assertEquals("A<gold>BがC<bold>Dに決闘に勝った！", plain(broadcast));
    }

    @Test
    void customFormatsUseMiniMessageStylingAndPlaceholders() {
        YamlConfiguration config = parse("""
                victory:
                  title-format: "<green>%winner%</green> の勝ち！"
                  subtitle-format: "<gray>%winner% が勝者</gray>"
                  broadcast-format: "<yellow>%winner%</yellow> が <red>%loser%</red> を下した"
                """);

        VictorySettings victory = KessenSettings.load(config, QUIET_LOGGER).victory();

        assertEquals("Alice の勝ち！", plain(victory.title("Alice")));
        assertEquals("Alice が勝者", plain(victory.subtitle("Alice")));
        assertEquals("Alice が Bob を下した", plain(victory.broadcast("Alice", "Bob")));
        assertTrue(victory.title("Alice").color() != null || !victory.title("Alice").children().isEmpty());
    }

    @Test
    void invalidValuesFallBackToDefaults() {
        YamlConfiguration config = parse("""
                countdown-seconds: -5
                victory:
                  radius: 100000
                  title-format: "   "
                  broadcast-format: ""
                  fade-in-ticks: -1
                  stay-ticks: 99999
                  fade-out-ticks: "abc"
                  sound:
                    key: "not a valid key!"
                    volume: -10
                    pitch: 0.1
                reward:
                  recipients: "SOMETHING"
                request:
                  timeout-seconds: 1
                teams:
                  names:
                    - "A"
                    - "   "
                    - "C"
                    - "D"
                    - "E"
                    - "F"
                menu-item:
                  material: "NOT_A_REAL_ITEM_XYZ"
                  name: ""
                clear:
                  marker-material: "NOT_A_REAL_BLOCK_XYZ"
                  blocks-per-tick: 0
                """);

        KessenSettings settings = KessenSettings.load(config, QUIET_LOGGER);

        assertEquals(KessenSettings.DEFAULT_COUNTDOWN_SECONDS, settings.countdownSeconds());
        assertEquals(KessenSettings.DEFAULT_VICTORY_RADIUS, settings.victory().radius());
        assertEquals(KessenSettings.DEFAULT_VICTORY_TITLE, settings.victory().titleFormat());
        assertEquals(KessenSettings.DEFAULT_VICTORY_BROADCAST, settings.victory().broadcastFormat());
        assertEquals(KessenSettings.DEFAULT_TITLE_FADE_IN_TICKS, settings.victory().fadeInTicks());
        assertEquals(KessenSettings.DEFAULT_TITLE_STAY_TICKS, settings.victory().stayTicks());
        assertEquals(KessenSettings.DEFAULT_TITLE_FADE_OUT_TICKS, settings.victory().fadeOutTicks());
        assertEquals("minecraft:" + KessenSettings.DEFAULT_SOUND_KEY, settings.victory().soundKey().asString());
        assertEquals(KessenSettings.DEFAULT_SOUND_VOLUME, settings.victory().soundVolume());
        assertEquals(KessenSettings.DEFAULT_SOUND_PITCH, settings.victory().soundPitch());
        assertEquals(RewardRecipients.ALL_WINNERS, settings.reward().recipients());
        assertEquals(KessenSettings.DEFAULT_REQUEST_TIMEOUT_SECONDS, settings.requestTimeoutSeconds());
        assertEquals(List.of("A", "青チーム", "C", "D"), settings.teamNames());
        assertEquals(4, settings.maxTeams());
        assertEquals(Material.BOOK, settings.menuItem().material());
        assertEquals(KessenSettings.DEFAULT_MENU_ITEM_NAME, settings.menuItem().name());
        assertEquals(KessenSettings.DEFAULT_CLEAR_MARKER_MATERIAL, settings.clear().markerMaterial());
        assertEquals(KessenSettings.DEFAULT_CLEAR_BLOCKS_PER_TICK, settings.clear().blocksPerTick());
    }

    @Test
    void clearSettingsUseCustomValuesAndRejectNonBlockMaterial() {
        YamlConfiguration custom = parse("""
                clear:
                  marker-material: RED_WOOL
                  blocks-per-tick: 500
                """);
        ClearSettings parsed = KessenSettings.load(custom, QUIET_LOGGER).clear();
        assertEquals(Material.RED_WOOL, parsed.markerMaterial());
        assertEquals(500, parsed.blocksPerTick());

        YamlConfiguration nonBlock = parse("""
                clear:
                  marker-material: AIR
                """);
        assertEquals(KessenSettings.DEFAULT_CLEAR_MARKER_MATERIAL,
                KessenSettings.load(nonBlock, QUIET_LOGGER).clear().markerMaterial());
    }

    @Test
    void keepInventoryOnDeathCanBeDisabled() {
        YamlConfiguration config = parse("""
                keep-inventory-on-death: false
                """);

        assertFalse(KessenSettings.load(config, QUIET_LOGGER).keepInventoryOnDeath());
    }

    @Test
    void zeroCountdownAndBoundaryValuesAreAccepted() {
        YamlConfiguration config = parse("""
                countdown-seconds: 0
                victory:
                  radius: 0
                  fade-in-ticks: 0
                  stay-ticks: 0
                  fade-out-ticks: 0
                  sound:
                    key: "ui.toast.challenge_complete"
                    volume: 0.0
                    pitch: 0.5
                request:
                  timeout-seconds: 5
                """);

        KessenSettings settings = KessenSettings.load(config, QUIET_LOGGER);

        assertEquals(0, settings.countdownSeconds());
        assertEquals(0, settings.victory().radius());
        assertEquals(0, settings.victory().fadeInTicks());
        assertEquals(0, settings.victory().stayTicks());
        assertEquals(0, settings.victory().fadeOutTicks());
        assertEquals("minecraft:ui.toast.challenge_complete", settings.victory().soundKey().asString());
        assertEquals(0.0f, settings.victory().soundVolume());
        assertEquals(0.5f, settings.victory().soundPitch());
        assertEquals(5, settings.requestTimeoutSeconds());
    }

    @Test
    void rewardItemsAreParsedAndInvalidEntriesSkipped() {
        YamlConfiguration config = parse("""
                reward:
                  enabled: true
                  recipients: survivors
                  items:
                    - material: diamond
                      amount: 12
                      display-name: "<aqua>ご褒美</aqua>"
                      lore:
                        - "<gray>1 行目</gray>"
                        - "<gray>2 行目</gray>"
                      enchantments:
                        sharpness: 3
                        "minecraft:unbreaking": 2
                    - material: NOT_A_REAL_ITEM
                    - material: GOLD_INGOT
                      amount: 100
                      display-name: 123
                      lore: "not a list"
                      enchantments:
                        - not
                        - a
                        - map
                    - material: EMERALD
                      amount: 0
                      enchantments:
                        protection: 0
                        bad key: 1
                        valid: "not a number"
                    - not-a-map
                """);

        KessenSettings settings = KessenSettings.load(config, QUIET_LOGGER);

        assertTrue(settings.reward().enabled());
        assertEquals(RewardRecipients.SURVIVORS, settings.reward().recipients());
        List<RewardItemSpec> items = settings.reward().items();
        assertEquals(3, items.size(), "invalid material entries should be skipped");

        RewardItemSpec first = items.get(0);
        assertEquals(Material.DIAMOND, first.material());
        assertEquals(12, first.amount());
        assertEquals("<aqua>ご褒美</aqua>", first.displayName());
        assertEquals(List.of("<gray>1 行目</gray>", "<gray>2 行目</gray>"), first.lore());
        assertEquals(Map.of("sharpness", 3, "minecraft:unbreaking", 2), first.enchantments());

        RewardItemSpec second = items.get(1);
        assertEquals(Material.GOLD_INGOT, second.material());
        assertEquals(1, second.amount(), "invalid amount should fall back to 1");
        assertNull(second.displayName(), "non-string display-name should be ignored");
        assertTrue(second.lore().isEmpty());
        assertTrue(second.enchantments().isEmpty());

        RewardItemSpec third = items.get(2);
        assertEquals(Material.EMERALD, third.material());
        assertEquals(1, third.amount());
        assertTrue(third.enchantments().isEmpty());
    }

    @Test
    void arenaSpawnsAreParsedAndInvalidOnesSkipped() {
        YamlConfiguration config = parse("""
                arena:
                  enabled: true
                  spawns:
                    - world: world
                      x: 10.5
                      y: 64.0
                      z: -3.25
                      yaw: 90.0
                      pitch: 0.0
                    - world: world_nether
                      x: 1
                      y: 70
                      z: 2
                    - world: ""
                      x: 1
                      y: 2
                      z: 3
                    - world: world
                      x: "not a number"
                      y: 64
                      z: 0
                    - not-a-map
                """);

        KessenSettings settings = KessenSettings.load(config, QUIET_LOGGER);

        assertTrue(settings.arenaEnabled());
        List<ArenaSpawn> spawns = settings.arenaSpawns();
        assertEquals(2, spawns.size());
        ArenaSpawn first = spawns.get(0);
        assertEquals("world", first.world());
        assertEquals(10.5, first.x());
        assertEquals(64.0, first.y());
        assertEquals(-3.25, first.z());
        assertEquals(90.0f, first.yaw());
        assertEquals(0.0f, first.pitch());
        ArenaSpawn second = spawns.get(1);
        assertEquals("world_nether", second.world());
        assertEquals(0.0f, second.yaw(), "missing yaw defaults to 0");
        assertEquals(0.0f, second.pitch(), "missing pitch defaults to 0");
    }

    @Test
    void arenaDisabledByDefaultWhenOnlySpawnsGiven() {
        YamlConfiguration config = parse("""
                arena:
                  spawns:
                    - world: world
                      x: 1
                      y: 2
                      z: 3
                """);

        KessenSettings settings = KessenSettings.load(config, QUIET_LOGGER);

        assertFalse(settings.arenaEnabled());
        assertEquals(1, settings.arenaSpawns().size());
    }

    @Test
    void menuItemSettingsCanBeCustomized() {
        YamlConfiguration config = parse("""
                menu-item:
                  enabled: false
                  give-on-join: false
                  prevent-drop: false
                  material: paper
                  name: "<red>カスタム書</red>"
                  lore:
                    - "<gray>説明 1</gray>"
                    - "<gray>説明 2</gray>"
                    - "<gray>説明 3</gray>"
                """);

        MenuItemSettings item = KessenSettings.load(config, QUIET_LOGGER).menuItem();

        assertFalse(item.enabled());
        assertFalse(item.giveOnJoin());
        assertFalse(item.preventDrop());
        assertEquals(Material.PAPER, item.material());
        assertEquals("<red>カスタム書</red>", item.name());
        assertEquals(List.of("<gray>説明 1</gray>", "<gray>説明 2</gray>", "<gray>説明 3</gray>"), item.lore());
    }
}
