package dev.kessenmanage.announce;

import dev.kessenmanage.KessenManagePlugin;
import dev.kessenmanage.config.VictorySettings;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;

/**
 * 決闘の勝利・引き分けを演出する。
 * <ul>
 *   <li>勝利時: 勝利プレイヤーの半径 radius ブロック以内にタイトルと効果音を流す</li>
 *   <li>勝利時: 全オンラインプレイヤーのチャットとコンソールに勝利メッセージを送る（音なし）</li>
 *   <li>勝利時: 設定が有効なら勝利側に報酬を付与する</li>
 * </ul>
 */
public final class VictoryAnnouncer {
    private final KessenManagePlugin plugin;

    public VictoryAnnouncer(KessenManagePlugin plugin) {
        this.plugin = plugin;
    }

    public void announceVictory(VictoryOutcome outcome) {
        VictorySettings victory = plugin.settings().victory();

        Component title = victory.title(outcome.winnerName());
        Component subtitle = victory.subtitle(outcome.winnerName());
        Title display = Title.title(title, subtitle, victory.times());
        Sound sound = victory.sound();
        List<Player> anchors = resolveOnlinePlayers(outcome.anchorIds());
        long radiusSquared = (long) victory.radius() * victory.radius();

        for (Player target : plugin.getServer().getOnlinePlayers()) {
            if (isWithinRadius(target, anchors, radiusSquared)) {
                target.showTitle(display);
                target.playSound(sound);
            }
        }

        Component broadcast = victory.broadcast(outcome.winnerName(), outcome.loserNames());
        for (Player online : plugin.getServer().getOnlinePlayers()) {
            online.sendMessage(broadcast);
        }
        plugin.getServer().getConsoleSender().sendMessage(broadcast);

        List<Player> rewardPlayers = resolveOnlinePlayers(outcome.rewardRecipientIds());
        plugin.rewards().giveRewards(rewardPlayers);
    }

    public void announceDraw() {
        Component message = plugin.settings().victory().drawMessage();
        for (Player online : plugin.getServer().getOnlinePlayers()) {
            online.sendMessage(message);
        }
        plugin.getServer().getConsoleSender().sendMessage(message);
    }

    private static List<Player> resolveOnlinePlayers(List<UUID> playerIds) {
        List<Player> players = new ArrayList<>();
        for (UUID playerId : playerIds) {
            Player player = Bukkit.getPlayer(playerId);
            if (player != null && player.isOnline()) {
                players.add(player);
            }
        }
        return players;
    }

    /**
     * いずれかの中心プレイヤーと同じワールドにいて、距離が半径以内か。
     */
    private static boolean isWithinRadius(Player target, List<Player> anchors, long radiusSquared) {
        if (anchors.isEmpty()) {
            return false;
        }
        Location targetLocation = target.getLocation();
        for (Player anchor : anchors) {
            if (!target.getWorld().equals(anchor.getWorld())) {
                continue;
            }
            if (targetLocation.distanceSquared(anchor.getLocation()) <= (double) radiusSquared) {
                return true;
            }
        }
        return false;
    }
}
