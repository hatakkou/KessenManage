package dev.kessenmanage.menu;

import dev.kessenmanage.KessenManagePlugin;
import dev.kessenmanage.duel.DuelOptions;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

/**
 * GUI メニューの表示可否を確認して開く。
 */
public final class MenuManager {
    private final KessenManagePlugin plugin;
    private final Set<UUID> fixedLoadoutEnabled = new HashSet<>();

    public MenuManager(KessenManagePlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * プレイヤーがメニューから申請する決闘のオプション。
     */
    public DuelOptions optionsFor(UUID playerId) {
        return new DuelOptions(fixedLoadoutEnabled.contains(playerId));
    }

    public boolean fixedLoadoutEnabled(UUID playerId) {
        return fixedLoadoutEnabled.contains(playerId);
    }

    /**
     * 装備固定オプションの ON/OFF を切り替える。
     *
     * @return 切り替え後の状態 (true: ON)
     */
    public boolean toggleFixedLoadout(UUID playerId) {
        if (fixedLoadoutEnabled.remove(playerId)) {
            return false;
        }
        fixedLoadoutEnabled.add(playerId);
        return true;
    }

    public void handleQuit(UUID playerId) {
        fixedLoadoutEnabled.remove(playerId);
    }

    /**
     * メニューを利用できる状態か確認する。利用できない場合は理由を伝えて false を返す。
     */
    public boolean ensureCanUse(Player player) {
        if (!player.hasPermission("kessen.duel")) {
            player.sendMessage(Component.text("この機能を利用する権限がありません。", NamedTextColor.RED));
            return false;
        }
        if (plugin.duels().isParticipant(player.getUniqueId())) {
            player.sendMessage(Component.text("決闘中はメニューを利用できません。", NamedTextColor.RED));
            return false;
        }
        return true;
    }

    public void openMain(Player player) {
        if (!ensureCanUse(player)) {
            return;
        }
        new MainMenu(plugin, player).open();
    }

    public void openPlayerSelect(Player player, PlayerSelectMenu.Mode mode) {
        if (!ensureCanUse(player)) {
            return;
        }
        new PlayerSelectMenu(plugin, player, mode).open();
    }

    public void openTeamBuilder(Player player) {
        if (!ensureCanUse(player)) {
            return;
        }
        new TeamBuilderMenu(plugin, player).open();
    }

    public void openRequestList(Player player) {
        if (!ensureCanUse(player)) {
            return;
        }
        new RequestListMenu(plugin, player).open();
    }

    public void openRequestDetail(Player player, String code) {
        if (!ensureCanUse(player)) {
            return;
        }
        new RequestDetailMenu(plugin, player, code).open();
    }
}
