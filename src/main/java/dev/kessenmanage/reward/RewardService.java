package dev.kessenmanage.reward;

import dev.kessenmanage.KessenManagePlugin;
import dev.kessenmanage.config.RewardItemSpec;
import dev.kessenmanage.config.RewardSettings;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/**
 * 勝利報酬のアイテムを組み立てて勝利側に付与する。
 */
public final class RewardService {
    private static final MiniMessage MINI_MESSAGE = MiniMessage.miniMessage();

    private final KessenManagePlugin plugin;

    public RewardService(KessenManagePlugin plugin) {
        this.plugin = plugin;
    }

    public void giveRewards(List<Player> recipients) {
        RewardSettings reward = plugin.settings().reward();
        if (!reward.enabled() || reward.items().isEmpty() || recipients.isEmpty()) {
            return;
        }

        for (Player player : recipients) {
            if (!player.isOnline()) {
                continue;
            }
            boolean dropped = false;
            for (RewardItemSpec spec : reward.items()) {
                ItemStack item = buildItem(spec);
                Map<Integer, ItemStack> leftover = player.getInventory().addItem(item);
                for (ItemStack remaining : leftover.values()) {
                    player.getWorld().dropItemNaturally(player.getLocation(), remaining);
                    dropped = true;
                }
            }
            Component message = Component.text("決闘の報酬を受け取りました！", NamedTextColor.GOLD);
            if (dropped) {
                message = message.append(Component.text(
                        "（インベントリがいっぱいのため、一部を足元にドロップしました）",
                        NamedTextColor.GRAY));
            }
            player.sendMessage(message);
        }
    }

    private ItemStack buildItem(RewardItemSpec spec) {
        ItemStack item = new ItemStack(spec.material(), spec.amount());
        boolean hasDisplayName = spec.displayName() != null && !spec.displayName().isBlank();
        boolean hasLore = !spec.lore().isEmpty();
        boolean hasEnchantments = !spec.enchantments().isEmpty();
        if (!hasDisplayName && !hasLore && !hasEnchantments) {
            return item;
        }

        item.editMeta(meta -> {
            if (hasDisplayName) {
                meta.displayName(parse(spec.displayName()));
            }
            if (hasLore) {
                meta.lore(spec.lore().stream().map(RewardService::parse).toList());
            }
            for (Map.Entry<String, Integer> entry : spec.enchantments().entrySet()) {
                Enchantment enchantment = findEnchantment(entry.getKey());
                if (enchantment == null) {
                    plugin.getLogger().warning("報酬のエンチャント '" + entry.getKey()
                            + "' が見つからないため、無視します。");
                    continue;
                }
                int level = Math.min(entry.getValue(), enchantment.getMaxLevel());
                if (level != entry.getValue()) {
                    plugin.getLogger().warning("報酬のエンチャント '" + entry.getKey()
                            + "' のレベル " + entry.getValue() + " は最大レベル " + enchantment.getMaxLevel()
                            + " を超えているため、最大レベルに調整します。");
                }
                meta.addEnchant(enchantment, level, true);
            }
        });
        return item;
    }

    private static Component parse(String miniMessage) {
        return MINI_MESSAGE.deserialize(miniMessage).decoration(TextDecoration.ITALIC, false);
    }

    private static Enchantment findEnchantment(String rawKey) {
        String normalized = rawKey.trim().toLowerCase(Locale.ROOT);
        NamespacedKey key = normalized.indexOf(':') >= 0
                ? NamespacedKey.fromString(normalized)
                : NamespacedKey.minecraft(normalized);
        if (key == null) {
            return null;
        }
        return RegistryAccess.registryAccess().getRegistry(RegistryKey.ENCHANTMENT).get(key);
    }
}
