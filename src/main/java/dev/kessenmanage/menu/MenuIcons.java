package dev.kessenmanage.menu;

import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

/**
 * GUI 用のアイテム（ボタン・プレイヤーの頭・余白）を生成するヘルパー。
 */
public final class MenuIcons {
    private MenuIcons() {
    }

    public static ItemStack filler() {
        return button(Material.GRAY_STAINED_GLASS_PANE, Component.text(" "), List.of(), false);
    }

    public static ItemStack button(Material material, Component name, List<Component> lore, boolean glow) {
        ItemStack item = new ItemStack(material);
        item.editMeta(meta -> apply(meta, name, lore, glow));
        return item;
    }

    public static ItemStack playerHead(Player player, Component name, List<Component> lore, boolean glow) {
        ItemStack item = new ItemStack(Material.PLAYER_HEAD);
        item.editMeta(SkullMeta.class, meta -> {
            apply(meta, name, lore, glow);
            meta.setOwningPlayer(player);
        });
        return item;
    }

    private static void apply(ItemMeta meta, Component name, List<Component> lore, boolean glow) {
        meta.displayName(plain(name));
        if (lore != null && !lore.isEmpty()) {
            meta.lore(lore.stream().map(MenuIcons::plain).toList());
        }
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        if (glow) {
            meta.setEnchantmentGlintOverride(true);
        }
    }

    private static Component plain(Component component) {
        return component.decoration(TextDecoration.ITALIC, false);
    }
}
