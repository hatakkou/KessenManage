package dev.kessenmanage.config;

import java.util.List;
import org.bukkit.Material;

/**
 * 決闘メニューを開くアイテム「決闘の書」の設定。
 *
 * @param enabled    メニューアイテム機能を使うか
 * @param giveOnJoin 参加時に自動で配布するか
 * @param preventDrop 捨てる操作を禁止するか
 * @param material   アイテムの種類
 * @param name       表示名 (MiniMessage)
 * @param lore       説明文 (MiniMessage)
 */
public record MenuItemSettings(
        boolean enabled,
        boolean giveOnJoin,
        boolean preventDrop,
        Material material,
        String name,
        List<String> lore
) {
    public MenuItemSettings {
        if (material == null) {
            throw new NullPointerException("material");
        }
        if (name == null) {
            throw new NullPointerException("name");
        }
        lore = lore == null ? List.of() : List.copyOf(lore);
    }
}
