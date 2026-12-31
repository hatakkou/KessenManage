package dev.kessenmanage.loadout;

import dev.kessenmanage.KessenManagePlugin;
import dev.kessenmanage.menu.LoadoutMenu;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

/**
 * 固定装備セットの保存・編集と、決闘参加者の所持品の退避・復元を管理する。
 * データは config.yml とは別の loadout.yml / saved-inventories.yml に保存する。
 */
public final class LoadoutManager {
    private static final String LOADOUT_FILE_NAME = "loadout.yml";
    private static final String BACKUP_FILE_NAME = "saved-inventories.yml";

    private final KessenManagePlugin plugin;
    private final File loadoutFile;
    private final File backupFile;
    private final Map<UUID, SavedInventory> backups = new LinkedHashMap<>();
    private ItemStack[] items = new ItemStack[LoadoutLayout.PLAYER_SLOTS];

    private record SavedInventory(String playerName, ItemStack[] items) {
    }

    public LoadoutManager(KessenManagePlugin plugin) {
        this.plugin = plugin;
        this.loadoutFile = new File(plugin.getDataFolder(), LOADOUT_FILE_NAME);
        this.backupFile = new File(plugin.getDataFolder(), BACKUP_FILE_NAME);
        loadLoadout();
        loadBackups();
    }

    /**
     * 固定装備が1つ以上設定されているか。
     */
    public boolean hasItems() {
        for (ItemStack item : items) {
            if (isPresent(item)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 固定装備セットの一覧 (表示用)。
     */
    public List<Component> summaryLore() {
        List<Component> lore = new ArrayList<>();
        for (ItemStack item : items) {
            if (!isPresent(item)) {
                continue;
            }
            Component name = item.displayName()
                    .decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
            lore.add(Component.text("・", NamedTextColor.GRAY)
                    .append(name)
                    .append(Component.text(" ×" + item.getAmount(), NamedTextColor.GRAY)));
        }
        return lore;
    }

    /**
     * 編集 GUI を開く。
     */
    public void openEditor(Player player) {
        player.openInventory(new LoadoutMenu(items).getInventory());
    }

    /**
     * 編集 GUI の内容を保存する。空の場合は保存せず元の内容を維持する。
     */
    public void saveEditedInventory(Inventory inventory, Player player) {
        ItemStack[] edited = new ItemStack[LoadoutLayout.PLAYER_SLOTS];
        boolean any = false;
        for (int guiSlot = 0; guiSlot < LoadoutLayout.EDITABLE_GUI_SLOTS; guiSlot++) {
            int playerSlot = LoadoutLayout.playerSlotForGuiSlot(guiSlot);
            if (playerSlot < 0) {
                continue;
            }
            ItemStack item = copy(inventory.getItem(guiSlot));
            edited[playerSlot] = item;
            if (item != null) {
                any = true;
            }
        }
        if (!any) {
            player.sendMessage(Component.text(
                    "固定装備が空のため保存しませんでした。デフォルトに戻すには /kessen loadout reset を使用してください。",
                    NamedTextColor.RED));
            return;
        }
        this.items = edited;
        saveLoadout();
        player.sendMessage(Component.text("固定装備セットを保存しました。", NamedTextColor.GREEN));
    }

    /**
     * 固定装備セットをデフォルト (木の斧、土×2スタック、りんご×1スタック) に戻す。
     */
    public void resetToDefaults() {
        this.items = createDefaultItems();
        saveLoadout();
    }

    /**
     * プレイヤーの所持品を退避して固定装備を付与する。
     * すでに未復元の退避データがある場合は、先に復元してから退避し直す。
     */
    public boolean applyTo(Player player) {
        if (!hasItems()) {
            return false;
        }
        UUID playerId = player.getUniqueId();
        if (backups.containsKey(playerId)) {
            restore(player);
        }
        player.closeInventory();
        backups.put(playerId, new SavedInventory(player.getName(), snapshot(player)));
        saveBackups();
        writeInventory(player, items, true);
        return true;
    }

    /**
     * 退避している所持品をプレイヤーに戻す。退避データがなければ false。
     */
    public boolean restore(Player player) {
        UUID playerId = player.getUniqueId();
        SavedInventory backup = backups.get(playerId);
        if (backup == null) {
            return false;
        }
        writeInventory(player, backup.items(), false);
        backups.remove(playerId);
        saveBackups();
        return true;
    }

    /**
     * 指定したプレイヤーのうちオンラインかつ退避データがある人を全員復元する。
     * オフラインのプレイヤーの退避データは次回ログイン時のために残す。
     */
    public void restoreAll(Collection<UUID> playerIds) {
        boolean changed = false;
        for (UUID playerId : playerIds) {
            SavedInventory backup = backups.get(playerId);
            if (backup == null) {
                continue;
            }
            Player player = Bukkit.getPlayer(playerId);
            if (player == null) {
                continue;
            }
            writeInventory(player, backup.items(), false);
            backups.remove(playerId);
            changed = true;
        }
        if (changed) {
            saveBackups();
        }
    }

    /**
     * ログイン時に未復元の退避データがあれば復元する。
     */
    public void restoreOnJoin(Player player) {
        if (!hasBackup(player.getUniqueId())) {
            return;
        }
        if (restore(player)) {
            player.sendMessage(Component.text("決闘前に預かっていた装備を元に戻しました。", NamedTextColor.GREEN));
        }
    }

    public boolean hasBackup(UUID playerId) {
        return backups.containsKey(playerId);
    }

    /**
     * プラグイン無効化時に、開いている編集 GUI を保存して閉じ、
     * オンラインプレイヤーの未復元データをすべて復元する。
     */
    public void shutdown() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.getOpenInventory().getTopInventory().getHolder() instanceof LoadoutMenu) {
                player.closeInventory();
            }
        }
        restoreAll(new ArrayList<>(backups.keySet()));
    }

    private static ItemStack[] createDefaultItems() {
        ItemStack[] defaults = new ItemStack[LoadoutLayout.PLAYER_SLOTS];
        for (LoadoutLayout.DefaultEntry entry : LoadoutLayout.DEFAULT_ENTRIES) {
            defaults[entry.playerSlot()] = new ItemStack(entry.material(), entry.amount());
        }
        return defaults;
    }

    private void loadLoadout() {
        if (!loadoutFile.exists()) {
            this.items = createDefaultItems();
            saveLoadout();
            return;
        }
        YamlConfiguration config = YamlConfiguration.loadConfiguration(loadoutFile);
        List<String> encoded = config.getStringList("items");
        if (encoded.size() != LoadoutLayout.PLAYER_SLOTS) {
            plugin.getLogger().warning(LOADOUT_FILE_NAME + " の装備データが不正なため、デフォルトの固定装備を使用します。");
            this.items = createDefaultItems();
            saveLoadout();
            return;
        }
        ItemStack[] loaded = decodeItems(encoded, LOADOUT_FILE_NAME);
        if (!arrayHasItems(loaded)) {
            plugin.getLogger().warning(LOADOUT_FILE_NAME + " の固定装備が空のため、デフォルトの固定装備を使用します。");
            this.items = createDefaultItems();
            saveLoadout();
            return;
        }
        this.items = loaded;
    }

    private void saveLoadout() {
        YamlConfiguration config = new YamlConfiguration();
        config.set("items", encodeItems(this.items));
        saveYaml(loadoutFile, config);
    }

    private void loadBackups() {
        if (!backupFile.exists()) {
            return;
        }
        YamlConfiguration config = YamlConfiguration.loadConfiguration(backupFile);
        ConfigurationSection players = config.getConfigurationSection("players");
        if (players == null) {
            return;
        }
        for (String key : players.getKeys(false)) {
            UUID playerId;
            try {
                playerId = UUID.fromString(key);
            } catch (IllegalArgumentException ex) {
                plugin.getLogger().warning(BACKUP_FILE_NAME + " に不正なプレイヤーIDがあるため無視します: " + key);
                continue;
            }
            List<String> encoded = players.getStringList(key + ".items");
            if (encoded.size() != LoadoutLayout.PLAYER_SLOTS) {
                plugin.getLogger().severe(BACKUP_FILE_NAME + " の退避データが破損しています: " + key);
                continue;
            }
            String name = players.getString(key + ".name", "");
            backups.put(playerId, new SavedInventory(name, decodeItems(encoded, BACKUP_FILE_NAME)));
        }
    }

    private void saveBackups() {
        YamlConfiguration config = new YamlConfiguration();
        for (Map.Entry<UUID, SavedInventory> entry : backups.entrySet()) {
            String path = "players." + entry.getKey();
            config.set(path + ".name", entry.getValue().playerName());
            config.set(path + ".items", encodeItems(entry.getValue().items()));
        }
        saveYaml(backupFile, config);
    }

    private void saveYaml(File file, YamlConfiguration config) {
        try {
            File parent = file.getParentFile();
            if (parent != null && !parent.exists()) {
                parent.mkdirs();
            }
            config.save(file);
        } catch (IOException ex) {
            plugin.getLogger().log(Level.SEVERE, file.getName() + " を保存できませんでした。", ex);
        }
    }

    private void writeInventory(Player player, ItemStack[] source, boolean selectHotbar) {
        for (int slot = 0; slot < LoadoutLayout.PLAYER_SLOTS; slot++) {
            player.getInventory().setItem(slot, copy(source[slot]));
        }
        if (selectHotbar) {
            for (int slot = 0; slot < 9; slot++) {
                if (isPresent(source[slot])) {
                    player.getInventory().setHeldItemSlot(slot);
                    break;
                }
            }
        }
        player.updateInventory();
    }

    private static ItemStack[] snapshot(Player player) {
        ItemStack[] snapshot = new ItemStack[LoadoutLayout.PLAYER_SLOTS];
        for (int slot = 0; slot < LoadoutLayout.PLAYER_SLOTS; slot++) {
            snapshot[slot] = copy(player.getInventory().getItem(slot));
        }
        return snapshot;
    }

    private List<String> encodeItems(ItemStack[] source) {
        List<String> encoded = new ArrayList<>(LoadoutLayout.PLAYER_SLOTS);
        for (int slot = 0; slot < LoadoutLayout.PLAYER_SLOTS; slot++) {
            ItemStack item = source[slot];
            if (!isPresent(item)) {
                encoded.add("");
                continue;
            }
            try {
                encoded.add(Base64.getEncoder().encodeToString(item.serializeAsBytes()));
            } catch (RuntimeException ex) {
                plugin.getLogger().log(Level.WARNING, "スロット " + slot + " のアイテムを保存できませんでした。", ex);
                encoded.add("");
            }
        }
        return encoded;
    }

    private ItemStack[] decodeItems(List<String> encoded, String fileName) {
        ItemStack[] decoded = new ItemStack[LoadoutLayout.PLAYER_SLOTS];
        for (int slot = 0; slot < LoadoutLayout.PLAYER_SLOTS; slot++) {
            String text = encoded.get(slot);
            if (text == null || text.isBlank()) {
                continue;
            }
            try {
                byte[] bytes = Base64.getDecoder().decode(text);
                decoded[slot] = copy(ItemStack.deserializeBytes(bytes));
            } catch (RuntimeException ex) {
                plugin.getLogger().warning(fileName + " のスロット " + slot
                        + " のアイテムを読み込めなかったため空にします: " + ex.getMessage());
            }
        }
        return decoded;
    }

    private static boolean arrayHasItems(ItemStack[] array) {
        for (ItemStack item : array) {
            if (isPresent(item)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isPresent(ItemStack item) {
        return item != null && !item.getType().isAir();
    }

    private static ItemStack copy(ItemStack item) {
        if (!isPresent(item)) {
            return null;
        }
        return item.clone();
    }
}
