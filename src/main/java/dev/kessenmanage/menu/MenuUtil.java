package dev.kessenmanage.menu;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/**
 * メニュー実装で共通に使うプレイヤー一覧やメッセージのヘルパー。
 */
final class MenuUtil {
    private MenuUtil() {
    }

    /**
     * オンラインのプレイヤーを名前順（大文字小文字を無視）で返す。
     */
    static List<Player> onlinePlayers() {
        return onlinePlayersExcluding(null);
    }

    static List<Player> onlinePlayersExcluding(UUID excluded) {
        Collection<? extends Player> online = Bukkit.getOnlinePlayers();
        List<Player> sorted = new ArrayList<>(online.size());
        for (Player player : online) {
            if (excluded == null || !excluded.equals(player.getUniqueId())) {
                sorted.add(player);
            }
        }
        sorted.sort(Comparator.comparing(Player::getName, String.CASE_INSENSITIVE_ORDER));
        return sorted;
    }

    static List<Player> onlinePlayersByIds(Collection<UUID> ids) {
        List<Player> players = new ArrayList<>();
        for (UUID id : ids) {
            Player player = Bukkit.getPlayer(id);
            if (player != null) {
                players.add(player);
            }
        }
        return players;
    }

    static String namesOf(Collection<UUID> ids) {
        List<String> names = new ArrayList<>(ids.size());
        for (UUID id : ids) {
            Player player = Bukkit.getPlayer(id);
            names.add(player == null ? id.toString() : player.getName());
        }
        return String.join("、", names);
    }

    static List<Component> grayLines(List<String> lines) {
        List<Component> result = new ArrayList<>(lines.size());
        for (String line : lines) {
            result.add(Component.text(line, NamedTextColor.GRAY));
        }
        return result;
    }

    static void send(Player player, String message, NamedTextColor color) {
        player.sendMessage(Component.text(message, color));
    }
}
