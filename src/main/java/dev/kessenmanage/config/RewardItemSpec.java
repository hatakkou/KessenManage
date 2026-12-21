package dev.kessenmanage.config;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.bukkit.Material;

/**
 * 勝利報酬として付与するアイテム 1 種類分の設定。
 *
 * @param material     アイテムの種類
 * @param amount       個数 (1〜64)
 * @param displayName  表示名 (MiniMessage)。null なら名前を変更しない
 * @param lore         説明文 (MiniMessage)
 * @param enchantments エンチャント (キー: レベル)
 */
public record RewardItemSpec(
        Material material,
        int amount,
        String displayName,
        List<String> lore,
        Map<String, Integer> enchantments
) {
    public RewardItemSpec {
        Objects.requireNonNull(material, "material");
        if (amount < 1 || amount > 64) {
            throw new IllegalArgumentException("amount must be between 1 and 64");
        }
        lore = lore == null ? List.of() : List.copyOf(lore);
        enchantments = enchantments == null
                ? Map.of()
                : Collections.unmodifiableMap(new LinkedHashMap<>(enchantments));
    }
}
