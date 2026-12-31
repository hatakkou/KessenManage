package dev.kessenmanage.command;

import dev.kessenmanage.KessenManagePlugin;
import dev.kessenmanage.config.ArenaSpawn;
import dev.kessenmanage.config.KessenSettings;
import dev.kessenmanage.duel.ActionResult;
import dev.kessenmanage.duel.DuelMode;
import dev.kessenmanage.duel.DuelOptions;
import dev.kessenmanage.duel.DuelSide;
import dev.kessenmanage.duel.TeamParser;
import dev.kessenmanage.proposal.DuelProposal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

/**
 * /kessen コマンド（エイリアス /duel）。メニュー表示・決闘開始・申請操作・管理を担当する。
 */
public final class KessenCommand implements CommandExecutor, TabCompleter {
    private static final String PERMISSION_DUEL = "kessen.duel";
    private static final String PERMISSION_ITEM = "kessen.item";
    private static final String PERMISSION_START = "kessen.start";
    private static final String PERMISSION_STOP = "kessen.stop";
    private static final String PERMISSION_LOADOUT = "kessen.loadout";
    private static final String PERMISSION_ARENA = "kessen.arena";
    private static final String PERMISSION_CLEAR = "kessen.clear";
    private static final String PERMISSION_ADMIN = "kessen.admin";

    private final KessenManagePlugin plugin;

    public KessenCommand(KessenManagePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            return handleMenu(sender);
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        return switch (sub) {
            case "menu" -> handleMenu(sender);
            case "item" -> handleItem(sender, args);
            case "start" -> handleStart(sender, args);
            case "team" -> handleTeam(sender, args);
            case "stop" -> handleStop(sender);
            case "win" -> handleWin(sender, args);
            case "accept" -> handleAccept(sender, args);
            case "deny", "decline", "reject" -> handleDeny(sender, args);
            case "withdraw" -> handleWithdraw(sender, args);
            case "status" -> handleStatus(sender);
            case "reload" -> handleReload(sender);
            case "arena" -> handleArena(sender, args);
            case "loadout" -> handleLoadout(sender, args);
            case "clear" -> handleClear(sender, args);
            default -> {
                sendUsage(sender, label);
                yield true;
            }
        };
    }

    private boolean handleMenu(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            reply(sender, "このコマンドはプレイヤーのみ実行できます。", NamedTextColor.RED);
            return true;
        }
        if (!player.hasPermission(PERMISSION_DUEL)) {
            reply(sender, "この機能を利用する権限がありません。", NamedTextColor.RED);
            return true;
        }
        plugin.menus().openMain(player);
        return true;
    }

    private boolean handleItem(CommandSender sender, String[] args) {
        if (args.length > 2) {
            reply(sender, "使い方: /kessen item [プレイヤー|セレクタ]", NamedTextColor.YELLOW);
            return true;
        }
        if (args.length == 1) {
            if (!(sender instanceof Player player)) {
                reply(sender, "このコマンドはプレイヤーのみ実行できます。対象を指定する場合は "
                        + "/kessen item <プレイヤー|セレクタ> を使用してください。", NamedTextColor.RED);
                return true;
            }
            if (!requirePermission(sender, PERMISSION_DUEL)) {
                return true;
            }
            if (!plugin.settings().menuItem().enabled()) {
                reply(sender, "メニューアイテム機能は config.yml で無効になっています。", NamedTextColor.RED);
                return true;
            }
            plugin.items().give(player, true);
            return true;
        }
        if (!requirePermission(sender, PERMISSION_ITEM)) {
            return true;
        }
        if (!plugin.settings().menuItem().enabled()) {
            reply(sender, "メニューアイテム機能は config.yml で無効になっています。", NamedTextColor.RED);
            return true;
        }
        String targetArg = args[1];
        List<Player> targets;
        try {
            targets = resolveItemTargets(sender, targetArg);
        } catch (IllegalArgumentException exception) {
            reply(sender, "対象の指定が正しくありません: " + targetArg, NamedTextColor.RED);
            return true;
        }
        if (targets.isEmpty()) {
            reply(sender, "対象のプレイヤーが見つかりません: " + targetArg, NamedTextColor.RED);
            return true;
        }
        List<String> givenTo = new ArrayList<>();
        for (Player target : targets) {
            if (plugin.items().give(target, true)) {
                givenTo.add(target.getName());
            }
        }
        if (givenTo.isEmpty()) {
            reply(sender, "対象のプレイヤーはすでに決闘の書を持っています。", NamedTextColor.YELLOW);
        } else {
            reply(sender, "決闘の書を " + String.join("、", givenTo) + " に渡しました。", NamedTextColor.GREEN);
        }
        return true;
    }

    /**
     * 対象指定（プレイヤー名または @p/@a/@r/@s などのセレクタ）から付与対象のプレイヤーを解決する。
     */
    private static List<Player> resolveItemTargets(CommandSender sender, String target) {
        List<Player> targets = new ArrayList<>();
        if (!target.startsWith("@")) {
            Player player = Bukkit.getPlayerExact(target);
            if (player != null) {
                targets.add(player);
            }
            return targets;
        }
        for (Entity entity : Bukkit.selectEntities(sender, target)) {
            if (entity instanceof Player player && player.isOnline() && !targets.contains(player)) {
                targets.add(player);
            }
        }
        return targets;
    }

    private boolean handleStart(CommandSender sender, String[] args) {
        if (!requirePermission(sender, PERMISSION_START)) {
            return true;
        }
        List<String> playerArgs = new ArrayList<>(Arrays.asList(args).subList(1, args.length));
        boolean fixedLoadout = removeFixedFlag(playerArgs);
        if (playerArgs.size() < 2) {
            reply(sender, "使い方: /kessen start <プレイヤー1> <プレイヤー2> [プレイヤー3 ...] [-fixed]",
                    NamedTextColor.YELLOW);
            return true;
        }
        List<Player> players = new ArrayList<>();
        List<String> unknown = new ArrayList<>();
        for (String name : playerArgs) {
            Player target = Bukkit.getPlayerExact(name);
            if (target == null) {
                unknown.add(name);
            } else {
                players.add(target);
            }
        }
        if (!unknown.isEmpty()) {
            reply(sender, "オンラインのプレイヤーが見つかりません: " + String.join("、", unknown), NamedTextColor.RED);
            return true;
        }
        List<DuelSide> sides = new ArrayList<>(players.size());
        for (Player player : players) {
            sides.add(DuelSide.of(player.getName(), player.getUniqueId()));
        }
        ActionResult result = plugin.duels().startDuel(
                DuelMode.FFA, sides, new DuelOptions(fixedLoadout));
        replyResult(sender, result);
        return true;
    }

    private boolean handleTeam(CommandSender sender, String[] args) {
        if (!requirePermission(sender, PERMISSION_START)) {
            return true;
        }
        List<String> teamArgs = new ArrayList<>(Arrays.asList(args).subList(1, args.length));
        boolean fixedLoadout = removeFixedFlag(teamArgs);
        TeamParser.Result parsed = TeamParser.parse(teamArgs, plugin.settings().maxTeams());
        if (!parsed.success()) {
            reply(sender, parsed.error(), NamedTextColor.RED);
            return true;
        }

        List<String> unknown = new ArrayList<>();
        List<DuelSide> sides = new ArrayList<>(parsed.teams().size());
        List<String> teamNames = plugin.settings().teamNames();
        for (int teamIndex = 0; teamIndex < parsed.teams().size(); teamIndex++) {
            List<UUID> members = new ArrayList<>();
            for (String name : parsed.teams().get(teamIndex)) {
                Player target = Bukkit.getPlayerExact(name);
                if (target == null) {
                    unknown.add(name);
                } else {
                    members.add(target.getUniqueId());
                }
            }
            if (!members.isEmpty()) {
                sides.add(new DuelSide(teamNames.get(teamIndex), members));
            }
        }
        if (!unknown.isEmpty()) {
            reply(sender, "オンラインのプレイヤーが見つかりません: " + String.join("、", unknown), NamedTextColor.RED);
            return true;
        }
        ActionResult result = plugin.duels().startDuel(
                DuelMode.TEAM, sides, new DuelOptions(fixedLoadout));
        replyResult(sender, result);
        return true;
    }

    /**
     * 末尾の -fixed フラグを取り除き、指定されていたら true を返す。
     */
    private static boolean removeFixedFlag(List<String> args) {
        if (!args.isEmpty() && args.get(args.size() - 1).equalsIgnoreCase("-fixed")) {
            args.remove(args.size() - 1);
            return true;
        }
        return false;
    }

    private boolean handleStop(CommandSender sender) {
        if (!requirePermission(sender, PERMISSION_STOP)) {
            return true;
        }
        replyResult(sender, plugin.duels().stopDuel());
        return true;
    }

    private boolean handleWin(CommandSender sender, String[] args) {
        if (!requirePermission(sender, PERMISSION_STOP)) {
            return true;
        }
        if (args.length != 2) {
            reply(sender, "使い方: /kessen win <プレイヤー>", NamedTextColor.YELLOW);
            return true;
        }
        Player winner = Bukkit.getPlayerExact(args[1]);
        if (winner == null) {
            reply(sender, "オンラインのプレイヤーが見つかりません: " + args[1], NamedTextColor.RED);
            return true;
        }
        if (!plugin.duels().hasSession()) {
            reply(sender, "現在進行中の決闘はありません。", NamedTextColor.RED);
            return true;
        }
        replyResult(sender, plugin.duels().forceWin(winner));
        return true;
    }

    private boolean handleAccept(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            reply(sender, "このコマンドはプレイヤーのみ実行できます。", NamedTextColor.RED);
            return true;
        }
        if (!requirePermission(sender, PERMISSION_DUEL)) {
            return true;
        }
        if (args.length != 2) {
            reply(sender, "使い方: /kessen accept <申請ID>", NamedTextColor.YELLOW);
            return true;
        }
        ActionResult result = plugin.proposals().accept(args[1], player);
        replyResult(sender, result);
        return true;
    }

    private boolean handleDeny(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            reply(sender, "このコマンドはプレイヤーのみ実行できます。", NamedTextColor.RED);
            return true;
        }
        if (!requirePermission(sender, PERMISSION_DUEL)) {
            return true;
        }
        if (args.length != 2) {
            reply(sender, "使い方: /kessen deny <申請ID>", NamedTextColor.YELLOW);
            return true;
        }
        ActionResult result = plugin.proposals().deny(args[1], player);
        replyResult(sender, result);
        return true;
    }

    private boolean handleWithdraw(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            reply(sender, "このコマンドはプレイヤーのみ実行できます。", NamedTextColor.RED);
            return true;
        }
        if (!requirePermission(sender, PERMISSION_DUEL)) {
            return true;
        }
        if (args.length != 2) {
            reply(sender, "使い方: /kessen withdraw <申請ID>", NamedTextColor.YELLOW);
            return true;
        }
        ActionResult result = plugin.proposals().withdraw(args[1], player);
        replyResult(sender, result);
        return true;
    }

    private boolean handleStatus(CommandSender sender) {
        if (!requirePermission(sender, PERMISSION_DUEL)) {
            return true;
        }
        reply(sender, "【現在の決闘状況】", NamedTextColor.GOLD);
        for (String line : plugin.duels().statusLines()) {
            reply(sender, line, NamedTextColor.WHITE);
        }
        if (sender instanceof Player player) {
            int pending = plugin.proposals().pendingIncomingCount(player.getUniqueId());
            List<String> pendingCodes = plugin.proposals().pendingIncomingCodes(player.getUniqueId());
            if (pending > 0) {
                reply(sender, "承認待ちの申請: " + pending + " 件 (ID: "
                        + String.join(", ", pendingCodes) + ")", NamedTextColor.YELLOW);
            } else {
                reply(sender, "承認待ちの申請はありません。", NamedTextColor.GRAY);
            }
        }
        return true;
    }

    private boolean handleReload(CommandSender sender) {
        if (!requirePermission(sender, PERMISSION_ADMIN)) {
            return true;
        }
        plugin.reloadPluginConfig();
        reply(sender, "KessenManage の設定を再読み込みしました。", NamedTextColor.GREEN);
        return true;
    }

    private boolean handleLoadout(CommandSender sender, String[] args) {
        if (!requirePermission(sender, PERMISSION_LOADOUT)) {
            return true;
        }
        if (args.length == 1) {
            if (!(sender instanceof Player player)) {
                reply(sender, "このコマンドはプレイヤーのみ実行できます。", NamedTextColor.RED);
                return true;
            }
            if (plugin.loadout().hasBackup(player.getUniqueId())) {
                reply(sender, "固定装備の決闘中は装備セットを編集できません。", NamedTextColor.RED);
                return true;
            }
            plugin.loadout().openEditor(player);
            return true;
        }
        if (args.length == 2 && args[1].equalsIgnoreCase("reset")) {
            plugin.loadout().resetToDefaults();
            reply(sender, "固定装備セットをデフォルト (木の斧、土×128、りんご×64) に戻しました。", NamedTextColor.GREEN);
            return true;
        }
        reply(sender, "使い方: /kessen loadout [reset]", NamedTextColor.YELLOW);
        return true;
    }

    private boolean handleArena(CommandSender sender, String[] args) {
        if (!requirePermission(sender, PERMISSION_ARENA)) {
            return true;
        }
        String action = args.length >= 2 ? args[1].toLowerCase(Locale.ROOT) : "";
        switch (action) {
            case "add" -> {
                if (!(sender instanceof Player player)) {
                    reply(sender, "この操作はプレイヤーのみ実行できます。", NamedTextColor.RED);
                    return true;
                }
                Location location = player.getLocation();
                plugin.addArenaSpawn(location);
                int total = plugin.settings().arenaSpawns().size();
                reply(sender, "アリーナのスポーン地点を追加しました (合計 " + total + " 箇所: "
                        + location.getWorld().getName() + ", "
                        + formatCoord(location.getX()) + ", "
                        + formatCoord(location.getY()) + ", "
                        + formatCoord(location.getZ()) + ")。", NamedTextColor.GREEN);
                if (!plugin.settings().arenaEnabled()) {
                    reply(sender, "現在 arena.enabled は false です。/kessen arena enable で有効にできます。",
                            NamedTextColor.YELLOW);
                }
            }
            case "clear" -> {
                plugin.clearArenaSpawns();
                reply(sender, "登録されているスポーン地点をすべて削除しました。", NamedTextColor.GREEN);
            }
            case "enable" -> {
                plugin.setArenaEnabled(true);
                int total = plugin.settings().arenaSpawns().size();
                if (total == 0) {
                    reply(sender, "アリーナを有効にしましたが、スポーン地点が 1 つも登録されていません。"
                            + "/kessen arena add で追加してください。", NamedTextColor.YELLOW);
                } else {
                    reply(sender, "アリーナを有効にしました (登録スポーン地点: " + total + " 箇所)。",
                            NamedTextColor.GREEN);
                }
            }
            case "disable" -> {
                plugin.setArenaEnabled(false);
                reply(sender, "アリーナを無効にしました。決闘開始時のテレポートは行われません。", NamedTextColor.GREEN);
            }
            case "list" -> {
                KessenSettings settings = plugin.settings();
                List<ArenaSpawn> spawns = settings.arenaSpawns();
                reply(sender, "アリーナ設定: " + (settings.arenaEnabled() ? "有効" : "無効")
                        + " / スポーン地点 " + spawns.size() + " 箇所", NamedTextColor.GOLD);
                if (spawns.isEmpty()) {
                    reply(sender, "スポーン地点は登録されていません。", NamedTextColor.GRAY);
                } else {
                    for (int index = 0; index < spawns.size(); index++) {
                        ArenaSpawn spawn = spawns.get(index);
                        reply(sender, (index + 1) + ". " + spawn.world() + " ("
                                + formatCoord(spawn.x()) + ", "
                                + formatCoord(spawn.y()) + ", "
                                + formatCoord(spawn.z()) + ") yaw="
                                + String.format(Locale.ROOT, "%.1f", spawn.yaw())
                                + " pitch=" + String.format(Locale.ROOT, "%.1f", spawn.pitch()),
                                NamedTextColor.WHITE);
                    }
                }
            }
            default -> reply(sender, "使い方: /kessen arena <add|clear|enable|disable|list>", NamedTextColor.YELLOW);
        }
        return true;
    }

    private boolean handleClear(CommandSender sender, String[] args) {
        if (!requirePermission(sender, PERMISSION_CLEAR)) {
            return true;
        }
        if (args.length < 2) {
            reply(sender, "使い方: /kessen clear <register <エリア名>|delete <エリア名>|exception|list|エリア名>",
                    NamedTextColor.YELLOW);
            return true;
        }
        String action = args[1].toLowerCase(Locale.ROOT);
        switch (action) {
            case "register" -> {
                if (args.length != 3) {
                    reply(sender, "使い方: /kessen clear register <エリア名>", NamedTextColor.YELLOW);
                    return true;
                }
                if (!(sender instanceof Player player)) {
                    reply(sender, "この操作はプレイヤーのみ実行できます。", NamedTextColor.RED);
                    return true;
                }
                replyResult(sender, plugin.clear().registerArea(player, args[2]));
            }
            case "delete" -> {
                if (args.length != 3) {
                    reply(sender, "使い方: /kessen clear delete <エリア名>", NamedTextColor.YELLOW);
                    return true;
                }
                replyResult(sender, plugin.clear().deleteArea(args[2]));
            }
            case "exception" -> {
                if (args.length != 2) {
                    reply(sender, "使い方: /kessen clear exception", NamedTextColor.YELLOW);
                    return true;
                }
                if (!(sender instanceof Player player)) {
                    reply(sender, "この操作はプレイヤーのみ実行できます。", NamedTextColor.RED);
                    return true;
                }
                replyResult(sender, plugin.clear().toggleExceptionMode(player));
            }
            case "list" -> {
                if (args.length != 2) {
                    reply(sender, "使い方: /kessen clear list", NamedTextColor.YELLOW);
                    return true;
                }
                reply(sender, "【登録エリア一覧】", NamedTextColor.GOLD);
                for (String line : plugin.clear().areaListLines()) {
                    reply(sender, line, NamedTextColor.WHITE);
                }
            }
            default -> {
                if (args.length != 2) {
                    reply(sender, "使い方: /kessen clear <エリア名>", NamedTextColor.YELLOW);
                    return true;
                }
                replyResult(sender, plugin.clear().clearArea(sender, args[1]));
            }
        }
        return true;
    }

    private static String formatCoord(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }

    private boolean requirePermission(CommandSender sender, String permission) {
        if (!sender.hasPermission(permission)) {
            reply(sender, "このコマンドを実行する権限がありません。", NamedTextColor.RED);
            return false;
        }
        return true;
    }

    private static void reply(CommandSender sender, String message, NamedTextColor color) {
        sender.sendMessage(Component.text(message, color));
    }

    private static void replyResult(CommandSender sender, ActionResult result) {
        reply(sender, result.message(), result.success() ? NamedTextColor.GREEN : NamedTextColor.RED);
    }

    private static void sendUsage(CommandSender sender, String label) {
        reply(sender, "【KessenManage コマンド一覧】", NamedTextColor.GOLD);
        reply(sender, "/" + label + " menu - 決闘メニューを開く", NamedTextColor.WHITE);
        reply(sender, "/" + label + " item [player] - 決闘の書を受け取る / 指定したプレイヤーに渡す", NamedTextColor.WHITE);
        reply(sender, "/" + label + " start <players...> [-fixed] - バトルロイヤルを開始", NamedTextColor.WHITE);
        reply(sender, "/" + label + " team <players...> vs <players...> [vs ...] [-fixed] - チーム戦を開始",
                NamedTextColor.WHITE);
        reply(sender, "/" + label + " loadout [reset] - 固定装備セットを編集 / 初期化", NamedTextColor.WHITE);
        reply(sender, "/" + label + " stop - 進行中の決闘を中止", NamedTextColor.WHITE);
        reply(sender, "/" + label + " win <player> - 指定プレイヤーの勝利で終了", NamedTextColor.WHITE);
        reply(sender, "/" + label + " accept <id> / deny <id> / withdraw <id> - 申請の承認・拒否・取り下げ",
                NamedTextColor.WHITE);
        reply(sender, "/" + label + " status - 決闘の状況を表示", NamedTextColor.WHITE);
        reply(sender, "/" + label + " arena <add|clear|enable|disable|list> - アリーナ設定", NamedTextColor.WHITE);
        reply(sender, "/" + label + " clear <エリア名> - 登録済みエリアを空気で消去 (register/delete/exception/list)",
                NamedTextColor.WHITE);
        reply(sender, "/" + label + " reload - 設定を再読み込み", NamedTextColor.WHITE);
    }

    @Override
    public List<String> onTabComplete(
            CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return filter(rootCommands(sender), args[0]);
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        String current = args[args.length - 1];
        switch (sub) {
            case "item" -> {
                if (args.length == 2 && sender.hasPermission(PERMISSION_ITEM)) {
                    List<String> options = new ArrayList<>(onlinePlayerNames());
                    options.addAll(List.of("@p", "@a", "@r", "@s"));
                    return filter(options, current);
                }
                return List.of();
            }
            case "start" -> {
                List<String> options = new ArrayList<>(onlinePlayerNames());
                options.add("-fixed");
                return filter(options, current);
            }
            case "team" -> {
                List<String> options = new ArrayList<>(onlinePlayerNames());
                options.add("vs");
                options.add("-fixed");
                return filter(options, current);
            }
            case "loadout" -> {
                if (args.length == 2) {
                    return filter(List.of("reset"), current);
                }
                return List.of();
            }
            case "win" -> {
                return filter(onlinePlayerNames(), current);
            }
            case "accept", "deny", "decline", "reject", "withdraw" -> {
                if (args.length != 2 || !(sender instanceof Player player)) {
                    return List.of();
                }
                List<String> codes = new ArrayList<>();
                for (DuelProposal proposal : plugin.proposals().proposalsFor(player.getUniqueId())) {
                    codes.add(proposal.code());
                }
                return filter(codes, current);
            }
            case "arena" -> {
                if (args.length == 2) {
                    return filter(List.of("add", "clear", "enable", "disable", "list"), current);
                }
                return List.of();
            }
            case "clear" -> {
                if (args.length == 2) {
                    List<String> options = new ArrayList<>(List.of("register", "delete", "exception", "list"));
                    options.addAll(plugin.clear().areaNames());
                    return filter(options, current);
                }
                if (args.length == 3 && args[1].equalsIgnoreCase("delete")) {
                    return filter(plugin.clear().areaNames(), current);
                }
                return List.of();
            }
            default -> {
                return List.of();
            }
        }
    }

    private List<String> rootCommands(CommandSender sender) {
        List<String> options = new ArrayList<>();
        if (sender.hasPermission(PERMISSION_DUEL)) {
            options.addAll(List.of("menu", "item", "status", "accept", "deny", "withdraw"));
        }
        if (sender.hasPermission(PERMISSION_START)) {
            options.addAll(List.of("start", "team"));
        }
        if (sender.hasPermission(PERMISSION_STOP)) {
            options.addAll(List.of("stop", "win"));
        }
        if (sender.hasPermission(PERMISSION_LOADOUT)) {
            options.add("loadout");
        }
        if (sender.hasPermission(PERMISSION_ARENA)) {
            options.add("arena");
        }
        if (sender.hasPermission(PERMISSION_CLEAR)) {
            options.add("clear");
        }
        if (sender.hasPermission(PERMISSION_ADMIN)) {
            options.add("reload");
        }
        return options;
    }

    private static List<String> onlinePlayerNames() {
        List<String> names = new ArrayList<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            names.add(player.getName());
        }
        return names;
    }

    private static List<String> filter(List<String> options, String prefix) {
        String lower = prefix == null ? "" : prefix.toLowerCase(Locale.ROOT);
        List<String> result = new ArrayList<>();
        for (String option : options) {
            if (option.toLowerCase(Locale.ROOT).startsWith(lower)) {
                result.add(option);
            }
        }
        return result;
    }
}
