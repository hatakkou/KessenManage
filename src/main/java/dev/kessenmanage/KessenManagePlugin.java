package dev.kessenmanage;

import dev.kessenmanage.announce.VictoryAnnouncer;
import dev.kessenmanage.clear.RangeClearManager;
import dev.kessenmanage.command.KessenCommand;
import dev.kessenmanage.config.ArenaSpawn;
import dev.kessenmanage.config.KessenSettings;
import dev.kessenmanage.duel.DuelManager;
import dev.kessenmanage.item.MenuItemFactory;
import dev.kessenmanage.listener.ClearListener;
import dev.kessenmanage.listener.DuelListener;
import dev.kessenmanage.listener.LoadoutListener;
import dev.kessenmanage.listener.MenuItemListener;
import dev.kessenmanage.listener.MenuListener;
import dev.kessenmanage.loadout.LoadoutManager;
import dev.kessenmanage.menu.MenuManager;
import dev.kessenmanage.proposal.ProposalManager;
import dev.kessenmanage.reward.RewardService;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.Location;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * KessenManage のメインクラス。
 * プレイヤー間の決闘（1対1・チーム戦・バトルロイヤル）の申請、開始、勝利演出、報酬を管理する。
 */
public final class KessenManagePlugin extends JavaPlugin {
    private KessenSettings settings;
    private DuelManager duels;
    private ProposalManager proposals;
    private VictoryAnnouncer announcer;
    private RewardService rewards;
    private MenuManager menus;
    private MenuItemFactory items;
    private RangeClearManager clear;
    private LoadoutManager loadout;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        loadSettings();

        this.loadout = new LoadoutManager(this);
        this.duels = new DuelManager(this);
        this.proposals = new ProposalManager(this);
        this.announcer = new VictoryAnnouncer(this);
        this.rewards = new RewardService(this);
        this.menus = new MenuManager(this);
        this.items = new MenuItemFactory(this);
        this.clear = new RangeClearManager(this);

        PluginCommand pluginCommand = getCommand("kessen");
        if (pluginCommand == null) {
            getLogger().severe("コマンド 'kessen' が plugin.yml に定義されていないため、プラグインを無効化します。");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        KessenCommand command = new KessenCommand(this);
        pluginCommand.setExecutor(command);
        pluginCommand.setTabCompleter(command);

        PluginManager pluginManager = getServer().getPluginManager();
        pluginManager.registerEvents(new MenuListener(), this);
        pluginManager.registerEvents(new DuelListener(this), this);
        pluginManager.registerEvents(new MenuItemListener(this), this);
        pluginManager.registerEvents(new LoadoutListener(this), this);
        pluginManager.registerEvents(new ClearListener(this), this);

        getLogger().info("KessenManage を有効化しました。");
    }

    @Override
    public void onDisable() {
        if (duels != null) {
            duels.shutdown();
        }
        if (proposals != null) {
            proposals.clear();
        }
        if (loadout != null) {
            loadout.shutdown();
        }
        if (clear != null) {
            clear.shutdown();
        }
    }

    private void loadSettings() {
        this.settings = KessenSettings.load(getConfig(), getLogger());
    }

    /**
     * config.yml をディスクから再読み込みし、設定を反映する。
     */
    public void reloadPluginConfig() {
        reloadConfig();
        loadSettings();
    }

    public KessenSettings settings() {
        return settings;
    }

    public DuelManager duels() {
        return duels;
    }

    public ProposalManager proposals() {
        return proposals;
    }

    public VictoryAnnouncer announcer() {
        return announcer;
    }

    public RewardService rewards() {
        return rewards;
    }

    public MenuManager menus() {
        return menus;
    }

    public MenuItemFactory items() {
        return items;
    }

    public RangeClearManager clear() {
        return clear;
    }

    public LoadoutManager loadout() {
        return loadout;
    }

    /**
     * アリーナのスポーン地点を config.yml に追加して保存する。
     */
    public void addArenaSpawn(Location location) {
        List<Map<String, Object>> serialized = new ArrayList<>();
        for (ArenaSpawn spawn : settings.arenaSpawns()) {
            serialized.add(serializeArenaSpawn(spawn));
        }
        serialized.add(serializeArenaSpawn(new ArenaSpawn(
                location.getWorld().getName(),
                location.getX(),
                location.getY(),
                location.getZ(),
                location.getYaw(),
                location.getPitch())));
        getConfig().set("arena.spawns", serialized);
        saveConfig();
        loadSettings();
    }

    /**
     * アリーナのスポーン地点をすべて削除して保存する。
     */
    public void clearArenaSpawns() {
        getConfig().set("arena.spawns", List.of());
        saveConfig();
        loadSettings();
    }

    /**
     * アリーナ機能の有効・無効を切り替えて保存する。
     */
    public void setArenaEnabled(boolean enabled) {
        getConfig().set("arena.enabled", enabled);
        saveConfig();
        loadSettings();
    }

    private static Map<String, Object> serializeArenaSpawn(ArenaSpawn spawn) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("world", spawn.world());
        map.put("x", spawn.x());
        map.put("y", spawn.y());
        map.put("z", spawn.z());
        map.put("yaw", (double) spawn.yaw());
        map.put("pitch", (double) spawn.pitch());
        return map;
    }
}
