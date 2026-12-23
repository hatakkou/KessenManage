package dev.kessenmanage.config;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.logging.Logger;
import net.kyori.adventure.key.Key;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;

/**
 * config.yml から読み込んだプラグイン設定のスナップショット。
 */
public final class KessenSettings {
    public static final int MAX_TEAMS = 4;

    public static final int DEFAULT_COUNTDOWN_SECONDS = 3;
    public static final int MAX_COUNTDOWN_SECONDS = 60;

    public static final boolean DEFAULT_KEEP_INVENTORY_ON_DEATH = true;

    public static final int DEFAULT_VICTORY_RADIUS = 200;
    public static final int MAX_VICTORY_RADIUS = 1000;
    public static final String DEFAULT_VICTORY_TITLE = "%winner%の勝利！！";
    public static final String DEFAULT_VICTORY_SUBTITLE = "";
    public static final String DEFAULT_VICTORY_BROADCAST = "%winner%が%loser%に決闘に勝った！";
    public static final String DEFAULT_DRAW_FORMAT = "決闘は引き分けに終わった！";
    public static final String DEFAULT_SOUND_KEY = "ui.toast.challenge_complete";
    public static final float DEFAULT_SOUND_VOLUME = 1.0f;
    public static final float DEFAULT_SOUND_PITCH = 1.0f;
    public static final int DEFAULT_TITLE_FADE_IN_TICKS = 10;
    public static final int DEFAULT_TITLE_STAY_TICKS = 70;
    public static final int DEFAULT_TITLE_FADE_OUT_TICKS = 20;
    public static final int MAX_TITLE_TICKS = 1200;
    public static final double MAX_SOUND_VOLUME = 10.0;
    public static final double MIN_SOUND_PITCH = 0.5;
    public static final double MAX_SOUND_PITCH = 2.0;

    public static final int DEFAULT_REQUEST_TIMEOUT_SECONDS = 60;
    public static final int MIN_REQUEST_TIMEOUT_SECONDS = 5;
    public static final int MAX_REQUEST_TIMEOUT_SECONDS = 3600;

    public static final List<String> DEFAULT_TEAM_NAMES =
            List.of("赤チーム", "青チーム", "緑チーム", "黄チーム");

    public static final Material DEFAULT_MENU_ITEM_MATERIAL = Material.BOOK;
    public static final String DEFAULT_MENU_ITEM_NAME = "<gold><bold>決闘の書</bold></gold>";
    public static final List<String> DEFAULT_MENU_ITEM_LORE = List.of(
            "<gray>右クリックで決闘メニューを開く</gray>",
            "<gray>プレイヤーに向けて右クリックで1対1の申請</gray>");

    public static final Material DEFAULT_CLEAR_MARKER_MATERIAL = Material.GOLD_BLOCK;
    public static final int DEFAULT_CLEAR_BLOCKS_PER_TICK = 2000;
    public static final int MAX_CLEAR_BLOCKS_PER_TICK = 50000;

    private final int countdownSeconds;
    private final boolean keepInventoryOnDeath;
    private final VictorySettings victory;
    private final RewardSettings reward;
    private final int requestTimeoutSeconds;
    private final List<String> teamNames;
    private final MenuItemSettings menuItem;
    private final boolean arenaEnabled;
    private final List<ArenaSpawn> arenaSpawns;
    private final ClearSettings clear;

    private KessenSettings(
            int countdownSeconds,
            boolean keepInventoryOnDeath,
            VictorySettings victory,
            RewardSettings reward,
            int requestTimeoutSeconds,
            List<String> teamNames,
            MenuItemSettings menuItem,
            boolean arenaEnabled,
            List<ArenaSpawn> arenaSpawns,
            ClearSettings clear
    ) {
        this.countdownSeconds = countdownSeconds;
        this.keepInventoryOnDeath = keepInventoryOnDeath;
        this.victory = Objects.requireNonNull(victory, "victory");
        this.reward = Objects.requireNonNull(reward, "reward");
        this.requestTimeoutSeconds = requestTimeoutSeconds;
        this.teamNames = List.copyOf(teamNames);
        this.menuItem = Objects.requireNonNull(menuItem, "menuItem");
        this.arenaEnabled = arenaEnabled;
        this.arenaSpawns = List.copyOf(arenaSpawns);
        this.clear = Objects.requireNonNull(clear, "clear");
    }

    /**
     * 設定セクションから設定を読み込む。
     * 不正な値がある場合は警告をログに出し、デフォルト値で補う。
     */
    public static KessenSettings load(ConfigurationSection config, Logger logger) {
        Objects.requireNonNull(config, "config");
        Objects.requireNonNull(logger, "logger");

        int countdownSeconds = readInt(
                config, "countdown-seconds", DEFAULT_COUNTDOWN_SECONDS, 0, MAX_COUNTDOWN_SECONDS, logger);
        boolean keepInventoryOnDeath = config.getBoolean(
                "keep-inventory-on-death", DEFAULT_KEEP_INVENTORY_ON_DEATH);
        VictorySettings victory = loadVictory(config, logger);
        RewardSettings reward = loadReward(config, logger);
        int requestTimeoutSeconds = readInt(
                config,
                "request.timeout-seconds",
                DEFAULT_REQUEST_TIMEOUT_SECONDS,
                MIN_REQUEST_TIMEOUT_SECONDS,
                MAX_REQUEST_TIMEOUT_SECONDS,
                logger);
        List<String> teamNames = loadTeamNames(config, logger);
        MenuItemSettings menuItem = loadMenuItem(config, logger);
        boolean arenaEnabled = config.getBoolean("arena.enabled", false);
        List<ArenaSpawn> arenaSpawns = loadArenaSpawns(config, logger);
        ClearSettings clear = loadClear(config, logger);

        if (reward.enabled() && reward.items().isEmpty()) {
            logger.warning("reward.enabled が true ですが、有効な報酬アイテムが設定されていません。");
        }
        if (arenaEnabled && arenaSpawns.isEmpty()) {
            logger.warning("arena.enabled が true ですが、有効なスポーン地点が設定されていません。");
        }

        return new KessenSettings(
                countdownSeconds,
                keepInventoryOnDeath,
                victory,
                reward,
                requestTimeoutSeconds,
                teamNames,
                menuItem,
                arenaEnabled,
                arenaSpawns,
                clear);
    }

    private static VictorySettings loadVictory(ConfigurationSection config, Logger logger) {
        int radius = readInt(
                config, "victory.radius", DEFAULT_VICTORY_RADIUS, 0, MAX_VICTORY_RADIUS, logger);
        String titleFormat = readFormat(
                config, "victory.title-format", DEFAULT_VICTORY_TITLE, false, logger);
        String subtitleFormat = readFormat(
                config, "victory.subtitle-format", DEFAULT_VICTORY_SUBTITLE, true, logger);
        String broadcastFormat = readFormat(
                config, "victory.broadcast-format", DEFAULT_VICTORY_BROADCAST, false, logger);
        String drawFormat = readFormat(
                config, "victory.draw-format", DEFAULT_DRAW_FORMAT, false, logger);
        int fadeInTicks = readInt(
                config, "victory.fade-in-ticks", DEFAULT_TITLE_FADE_IN_TICKS, 0, MAX_TITLE_TICKS, logger);
        int stayTicks = readInt(
                config, "victory.stay-ticks", DEFAULT_TITLE_STAY_TICKS, 0, MAX_TITLE_TICKS, logger);
        int fadeOutTicks = readInt(
                config, "victory.fade-out-ticks", DEFAULT_TITLE_FADE_OUT_TICKS, 0, MAX_TITLE_TICKS, logger);

        Key soundKey = parseSoundKey(config.getString("victory.sound.key"), logger);
        double volume = readDouble(
                config, "victory.sound.volume", DEFAULT_SOUND_VOLUME, 0.0, MAX_SOUND_VOLUME, logger);
        double pitch = readDouble(
                config, "victory.sound.pitch", DEFAULT_SOUND_PITCH, MIN_SOUND_PITCH, MAX_SOUND_PITCH, logger);

        return new VictorySettings(
                radius,
                titleFormat,
                subtitleFormat,
                broadcastFormat,
                drawFormat,
                fadeInTicks,
                stayTicks,
                fadeOutTicks,
                soundKey,
                (float) volume,
                (float) pitch);
    }

    private static String readFormat(
            ConfigurationSection config,
            String path,
            String defaultValue,
            boolean allowBlank,
            Logger logger
    ) {
        String value = config.getString(path, defaultValue);
        if (value == null) {
            value = defaultValue;
        }
        if (!allowBlank && value.isBlank()) {
            logger.warning(path + " が空のため、デフォルトの書式を使用します。");
            return defaultValue;
        }
        try {
            VictorySettings.renderTemplate(value, "winner", "loser");
            return value;
        } catch (RuntimeException ex) {
            logger.warning(path + " の MiniMessage 書式が不正なため、デフォルトの書式を使用します: "
                    + ex.getMessage());
            return defaultValue;
        }
    }

    private static Key parseSoundKey(String rawKey, Logger logger) {
        if (rawKey == null) {
            return Key.key(DEFAULT_SOUND_KEY);
        }
        String trimmed = rawKey.trim();
        if (trimmed.isEmpty()) {
            logger.warning("victory.sound.key が空のため、デフォルト (" + DEFAULT_SOUND_KEY + ") を使用します。");
            return Key.key(DEFAULT_SOUND_KEY);
        }
        if (trimmed.indexOf(':') < 0) {
            trimmed = "minecraft:" + trimmed;
        }
        try {
            return Key.key(trimmed);
        } catch (RuntimeException ex) {
            logger.warning("victory.sound.key が不正な値 (\"" + rawKey + "\") のため、デフォルト ("
                    + DEFAULT_SOUND_KEY + ") を使用します。");
            return Key.key(DEFAULT_SOUND_KEY);
        }
    }

    /**
     * 設定で指定された Material がアイテムとして使えるかを判定する。
     * サーバー起動前の単体テストではレジストリが存在しないため、
     * その場合は名前で解決できた時点で有効とみなす。
     */
    private static boolean isValidItemMaterial(Material material) {
        if (material == null
                || material == Material.AIR
                || material == Material.CAVE_AIR
                || material == Material.VOID_AIR) {
            return false;
        }
        try {
            return material.isItem();
        } catch (IllegalStateException | LinkageError ex) {
            return true;
        }
    }

    /**
     * 設定で指定された Material が設置可能なブロックとして使えるかを判定する。
     * サーバー起動前の単体テストではレジストリが存在しないため、
     * その場合は名前で解決できた時点で有効とみなす。
     */
    private static boolean isValidBlockMaterial(Material material) {
        if (material == null
                || material == Material.AIR
                || material == Material.CAVE_AIR
                || material == Material.VOID_AIR) {
            return false;
        }
        try {
            return material.isBlock();
        } catch (IllegalStateException | LinkageError ex) {
            return true;
        }
    }

    private static RewardSettings loadReward(ConfigurationSection config, Logger logger) {
        boolean enabled = config.getBoolean("reward.enabled", false);
        RewardRecipients recipients = parseRecipients(config.getString("reward.recipients"), logger);

        List<RewardItemSpec> items = new ArrayList<>();
        if (config.isList("reward.items")) {
            List<Map<?, ?>> rawItems = config.getMapList("reward.items");
            for (int index = 0; index < rawItems.size(); index++) {
                Map<?, ?> entry = rawItems.get(index);
                String path = "reward.items[" + index + "]";
                if (entry == null) {
                    logger.warning(path + " が空のため、この報酬は使用しません。");
                    continue;
                }
                RewardItemSpec spec = parseRewardItem(entry, path, logger);
                if (spec != null) {
                    items.add(spec);
                }
            }
        } else if (config.contains("reward.items")) {
            logger.warning("reward.items がリストではないため、報酬アイテムを読み込みません。");
        }

        return new RewardSettings(enabled, recipients, items);
    }

    private static RewardRecipients parseRecipients(String raw, Logger logger) {
        if (raw == null || raw.isBlank()) {
            return RewardRecipients.ALL_WINNERS;
        }
        try {
            return RewardRecipients.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            logger.warning("reward.recipients が不正な値 (\"" + raw + "\") のため、ALL_WINNERS を使用します。");
            return RewardRecipients.ALL_WINNERS;
        }
    }

    private static RewardItemSpec parseRewardItem(Map<?, ?> entry, String path, Logger logger) {
        Object rawMaterial = entry.get("material");
        if (!(rawMaterial instanceof String materialText)) {
            logger.warning(path + ".material が文字列ではないため、この報酬は使用しません。");
            return null;
        }
        Material material = Material.matchMaterial(materialText.trim());
        if (!isValidItemMaterial(material)) {
            logger.warning(path + ".material が不正なアイテム (\"" + materialText
                    + "\") のため、この報酬は使用しません。");
            return null;
        }

        int amount = 1;
        Object rawAmount = entry.get("amount");
        if (rawAmount != null) {
            Long parsed = parseInteger(rawAmount);
            if (parsed == null || parsed < 1 || parsed > 64) {
                logger.warning(path + ".amount が不正な値 (" + rawAmount + ") のため、1 を使用します。");
            } else {
                amount = parsed.intValue();
            }
        }

        String displayName = null;
        Object rawName = entry.get("display-name");
        if (rawName instanceof String nameText) {
            if (!nameText.isBlank()) {
                displayName = nameText;
            }
        } else if (rawName != null) {
            logger.warning(path + ".display-name が文字列ではないため、表示名を変更しません。");
        }

        List<String> lore = new ArrayList<>();
        Object rawLore = entry.get("lore");
        if (rawLore instanceof List<?> loreList) {
            for (int lineIndex = 0; lineIndex < loreList.size(); lineIndex++) {
                Object line = loreList.get(lineIndex);
                if (line instanceof String lineText) {
                    lore.add(lineText);
                } else {
                    logger.warning(path + ".lore[" + lineIndex + "] が文字列ではないため、無視します。");
                }
            }
        } else if (rawLore != null) {
            logger.warning(path + ".lore がリストではないため、無視します。");
        }

        Map<String, Integer> enchantments = new LinkedHashMap<>();
        Object rawEnchantments = entry.get("enchantments");
        if (rawEnchantments instanceof Map<?, ?> enchantmentMap) {
            for (Map.Entry<?, ?> enchantmentEntry : enchantmentMap.entrySet()) {
                Object rawKey = enchantmentEntry.getKey();
                if (!(rawKey instanceof String rawKeyText)) {
                    logger.warning(path + ".enchantments に不正なキーがあるため、無視します。");
                    continue;
                }
                String keyText = rawKeyText.trim();
                if (keyText.isEmpty() || keyText.chars().anyMatch(Character::isWhitespace)) {
                    logger.warning(path + ".enchantments に不正なキー (\\\"" + rawKeyText
                            + "\\\") があるため、無視します。");
                    continue;
                }
                Long level = parseInteger(enchantmentEntry.getValue());
                if (level == null || level < 1 || level > 255) {
                    logger.warning(path + ".enchantments." + keyText + " のレベルが不正な値 ("
                            + enchantmentEntry.getValue() + ") のため、無視します。");
                    continue;
                }
                enchantments.put(keyText.trim().toLowerCase(Locale.ROOT), level.intValue());
            }
        } else if (rawEnchantments != null) {
            logger.warning(path + ".enchantments がマップではないため、無視します。");
        }

        return new RewardItemSpec(material, amount, displayName, lore, enchantments);
    }

    private static List<String> loadTeamNames(ConfigurationSection config, Logger logger) {
        List<String> names = new ArrayList<>(DEFAULT_TEAM_NAMES);
        if (config.isList("teams.names")) {
            List<?> rawNames = config.getList("teams.names");
            if (rawNames != null) {
                if (rawNames.size() > MAX_TEAMS) {
                    logger.warning("teams.names は最大 " + MAX_TEAMS + " 件までです。"
                            + " それ以降のチーム名は無視します。");
                }
                int limit = Math.min(rawNames.size(), MAX_TEAMS);
                for (int index = 0; index < limit; index++) {
                    Object raw = rawNames.get(index);
                    if (raw instanceof String text && !text.isBlank()) {
                        names.set(index, text.trim());
                    } else {
                        logger.warning("teams.names[" + index + "] が空または文字列ではないため、デフォルト名 \""
                                + DEFAULT_TEAM_NAMES.get(index) + "\" を使用します。");
                    }
                }
            }
        } else if (config.contains("teams.names")) {
            logger.warning("teams.names がリストではないため、デフォルトのチーム名を使用します。");
        }
        return List.copyOf(names);
    }

    private static MenuItemSettings loadMenuItem(ConfigurationSection config, Logger logger) {
        boolean enabled = config.getBoolean("menu-item.enabled", true);
        boolean giveOnJoin = config.getBoolean("menu-item.give-on-join", true);
        boolean preventDrop = config.getBoolean("menu-item.prevent-drop", true);

        Material material = DEFAULT_MENU_ITEM_MATERIAL;
        String rawMaterial = config.getString("menu-item.material");
        if (rawMaterial != null && !rawMaterial.isBlank()) {
            Material matched = Material.matchMaterial(rawMaterial.trim());
            if (!isValidItemMaterial(matched)) {
                logger.warning("menu-item.material が不正なアイテム (\"" + rawMaterial
                        + "\") のため、BOOK を使用します。");
            } else {
                material = matched;
            }
        }

        String name = config.getString("menu-item.name", DEFAULT_MENU_ITEM_NAME);
        if (name == null || name.isBlank()) {
            logger.warning("menu-item.name が空のため、デフォルトの名前を使用します。");
            name = DEFAULT_MENU_ITEM_NAME;
        }

        List<String> lore;
        if (config.isList("menu-item.lore")) {
            lore = new ArrayList<>();
            List<?> rawLore = config.getList("menu-item.lore");
            if (rawLore != null) {
                for (int index = 0; index < rawLore.size(); index++) {
                    Object line = rawLore.get(index);
                    if (line instanceof String text) {
                        lore.add(text);
                    } else {
                        logger.warning("menu-item.lore[" + index + "] が文字列ではないため、無視します。");
                    }
                }
            }
        } else {
            if (config.contains("menu-item.lore")) {
                logger.warning("menu-item.lore がリストではないため、デフォルトの説明文を使用します。");
            }
            lore = new ArrayList<>(DEFAULT_MENU_ITEM_LORE);
        }

        return new MenuItemSettings(enabled, giveOnJoin, preventDrop, material, name, List.copyOf(lore));
    }

    private static ClearSettings loadClear(ConfigurationSection config, Logger logger) {
        Material markerMaterial = DEFAULT_CLEAR_MARKER_MATERIAL;
        String rawMaterial = config.getString("clear.marker-material");
        if (rawMaterial != null && !rawMaterial.isBlank()) {
            Material matched = Material.matchMaterial(rawMaterial.trim());
            if (!isValidBlockMaterial(matched)) {
                logger.warning("clear.marker-material が不正なブロック (\"" + rawMaterial
                        + "\") のため、" + DEFAULT_CLEAR_MARKER_MATERIAL.name() + " を使用します。");
            } else {
                markerMaterial = matched;
            }
        }
        int blocksPerTick = readInt(
                config,
                "clear.blocks-per-tick",
                DEFAULT_CLEAR_BLOCKS_PER_TICK,
                1,
                MAX_CLEAR_BLOCKS_PER_TICK,
                logger);
        return new ClearSettings(markerMaterial, blocksPerTick);
    }

    private static List<ArenaSpawn> loadArenaSpawns(ConfigurationSection config, Logger logger) {
        if (!config.isList("arena.spawns")) {
            if (config.contains("arena.spawns")) {
                logger.warning("arena.spawns がリストではないため、スポーン地点を読み込みません。");
            }
            return List.of();
        }
        List<ArenaSpawn> spawns = new ArrayList<>();
        List<Map<?, ?>> rawSpawns = config.getMapList("arena.spawns");
        for (int index = 0; index < rawSpawns.size(); index++) {
            Map<?, ?> entry = rawSpawns.get(index);
            String path = "arena.spawns[" + index + "]";
            if (entry == null) {
                logger.warning(path + " が空のため、無視します。");
                continue;
            }
            Object rawWorld = entry.get("world");
            if (!(rawWorld instanceof String worldName) || worldName.isBlank()) {
                logger.warning(path + ".world が不正なため、このスポーン地点は使用しません。");
                continue;
            }
            Double x = parseFiniteDouble(entry.get("x"));
            Double y = parseFiniteDouble(entry.get("y"));
            Double z = parseFiniteDouble(entry.get("z"));
            if (x == null || y == null || z == null) {
                logger.warning(path + " の座標 (x, y, z) が不正なため、このスポーン地点は使用しません。");
                continue;
            }
            Double yaw = entry.get("yaw") == null ? Double.valueOf(0.0) : parseFiniteDouble(entry.get("yaw"));
            Double pitch = entry.get("pitch") == null ? Double.valueOf(0.0) : parseFiniteDouble(entry.get("pitch"));
            if (yaw == null || pitch == null) {
                logger.warning(path + " の向き (yaw, pitch) が不正なため、このスポーン地点は使用しません。");
                continue;
            }
            spawns.add(new ArenaSpawn(
                    worldName.trim(), x, y, z, yaw.floatValue(), pitch.floatValue()));
        }
        return List.copyOf(spawns);
    }

    private static int readInt(
            ConfigurationSection config,
            String path,
            int defaultValue,
            int min,
            int max,
            Logger logger
    ) {
        if (!config.contains(path)) {
            return defaultValue;
        }
        Object raw = config.get(path);
        Long value = parseInteger(raw);
        if (value == null || value < min || value > max) {
            logger.warning(path + " が不正な値 (" + raw + ") のため、" + defaultValue + " を使用します。");
            return defaultValue;
        }
        return value.intValue();
    }

    private static double readDouble(
            ConfigurationSection config,
            String path,
            double defaultValue,
            double min,
            double max,
            Logger logger
    ) {
        if (!config.contains(path)) {
            return defaultValue;
        }
        Object raw = config.get(path);
        Double value = parseFiniteDouble(raw);
        if (value == null || value < min || value > max) {
            logger.warning(path + " が不正な値 (" + raw + ") のため、" + defaultValue + " を使用します。");
            return defaultValue;
        }
        return value;
    }

    private static Long parseInteger(Object raw) {
        if (raw instanceof Number number) {
            double doubleValue = number.doubleValue();
            if (!Double.isFinite(doubleValue) || doubleValue != Math.rint(doubleValue)) {
                return null;
            }
            if (doubleValue < Long.MIN_VALUE || doubleValue > Long.MAX_VALUE) {
                return null;
            }
            return (long) doubleValue;
        }
        if (raw instanceof String text) {
            try {
                return Long.parseLong(text.trim());
            } catch (NumberFormatException ex) {
                return null;
            }
        }
        return null;
    }

    private static Double parseFiniteDouble(Object raw) {
        if (raw instanceof Number number) {
            double value = number.doubleValue();
            return Double.isFinite(value) ? value : null;
        }
        if (raw instanceof String text) {
            try {
                double value = Double.parseDouble(text.trim());
                return Double.isFinite(value) ? value : null;
            } catch (NumberFormatException ex) {
                return null;
            }
        }
        return null;
    }

    public int countdownSeconds() {
        return countdownSeconds;
    }

    public boolean keepInventoryOnDeath() {
        return keepInventoryOnDeath;
    }

    public VictorySettings victory() {
        return victory;
    }

    public RewardSettings reward() {
        return reward;
    }

    public int requestTimeoutSeconds() {
        return requestTimeoutSeconds;
    }

    public List<String> teamNames() {
        return teamNames;
    }

    public int maxTeams() {
        return teamNames.size();
    }

    public MenuItemSettings menuItem() {
        return menuItem;
    }

    public boolean arenaEnabled() {
        return arenaEnabled;
    }

    public List<ArenaSpawn> arenaSpawns() {
        return arenaSpawns;
    }

    public ClearSettings clear() {
        return clear;
    }
}
