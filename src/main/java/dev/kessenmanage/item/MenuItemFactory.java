package dev.kessenmanage.item;

import dev.kessenmanage.KessenManagePlugin;
import dev.kessenmanage.config.MenuItemSettings;
import java.util.List;
import java.util.Map;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

/**
 * 決闘メニューを開くアイテム「決闘の書」の生成・判定・配布を行う。
 */
public final class MenuItemFactory {
    private static final MiniMessage MINI_MESSAGE = MiniMessage.miniMessage();

    private final KessenManagePlugin plugin;
    private final NamespacedKey menuItemKey;

    public MenuItemFactory(KessenManagePlugin plugin) {
        this.plugin = plugin;
        this.menuItemKey = new NamespacedKey(plugin, "menu_item");
    }

    public ItemStack createMenuItem() {
        MenuItemSettings config = plugin.settings().menuItem();
        ItemStack item = new ItemStack(config.material());
        item.editMeta(meta -> {
            meta.displayName(parse(config.name()));
            if (!config.lore().isEmpty()) {
                List<Component> lore = config.lore().stream().map(MenuItemFactory::parse).toList();
                meta.lore(lore);
            }
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            meta.getPersistentDataContainer().set(menuItemKey, PersistentDataType.BYTE, (byte) 1);
        });
        return item;
    }

    /**
     * アイテムが「決闘の書」かどうかを PDC (PersistentDataContainer) で判定する。
     */
    public boolean isMenuItem(ItemStack item) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) {
            return false;
        }
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return false;
        }
        Byte value = meta.getPersistentDataContainer().get(menuItemKey, PersistentDataType.BYTE);
        return value != null && value == (byte) 1;
    }

    public boolean hasMenuItem(Player player) {
        for (ItemStack item : player.getInventory().getContents()) {
            if (isMenuItem(item)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 決闘の書を 1 冊付与する。すでに持っている場合は付与しない。
     *
     * @param player 受け取るプレイヤー
     * @param notify 結果をチャットで通知するか
     * @return 新たに付与した場合は true
     */
    public boolean give(Player player, boolean notify) {
        if (hasMenuItem(player)) {
            if (notify) {
                player.sendMessage(Component.text("すでに決闘の書を持っています。", NamedTextColor.YELLOW));
            }
            return false;
        }
        ItemStack item = createMenuItem();
        Map<Integer, ItemStack> leftover = player.getInventory().addItem(item);
        if (!leftover.isEmpty()) {
            for (ItemStack remaining : leftover.values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), remaining);
            }
            if (notify) {
                player.sendMessage(Component.text(
                        "インベントリがいっぱいのため、決闘の書を足元にドロップしました。",
                        NamedTextColor.YELLOW));
            }
        } else if (notify) {
            player.sendMessage(Component.text(
                    "決闘の書を受け取りました。右クリックで決闘メニューを開けます。",
                    NamedTextColor.GREEN));
        }
        return true;
    }

    private static Component parse(String raw) {
        return MINI_MESSAGE.deserialize(raw).decoration(TextDecoration.ITALIC, false);
    }
}
