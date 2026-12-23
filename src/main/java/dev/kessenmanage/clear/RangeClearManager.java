package dev.kessenmanage.clear;

import dev.kessenmanage.KessenManagePlugin;
import dev.kessenmanage.duel.ActionResult;
import java.io.File;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Logger;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

/**
 * マーカーブロックで登録したエリアの管理・例外指定・空気への消去を担当する。
 */
public final class RangeClearManager {
    public static final int MAX_MARKERS = 4096;

    private static final int MARKER_TARGET_DISTANCE = 100;
    private static final String AREAS_FILE_NAME = "clear-areas.yml";
    private static final Set<String> RESERVED_NAMES = Set.of("register", "delete", "list", "exception");
    private static final int[][] NEIGHBORS = {
            {1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}
    };

    private final KessenManagePlugin plugin;
    private final Map<String, ClearArea> areas = new LinkedHashMap<>();
    private final Set<UUID> exceptionModePlayers = new LinkedHashSet<>();
    private ClearJob activeJob;

    public RangeClearManager(KessenManagePlugin plugin) {
        this.plugin = plugin;
        loadAreas();
    }

    /**
     * 視線先のマーカーブロックと繋がっているマーカー群を1エリアとして登録する。
     */
    public ActionResult registerArea(Player player, String rawName) {
        ActionResult blocked = ensureNoJob();
        if (blocked != null) {
            return blocked;
        }
        String name = rawName == null ? "" : rawName.trim();
        if (name.isEmpty()) {
            return ActionResult.fail("エリア名を指定してください。");
        }
        if (RESERVED_NAMES.contains(name.toLowerCase(Locale.ROOT))) {
            return ActionResult.fail("エリア名に '" + name + "' は使用できません。");
        }
        if (findArea(name) != null) {
            return ActionResult.fail("エリア '" + name + "' は既に登録されています。"
                    + "先に /kessen clear delete " + name + " で削除してください。");
        }

        Material marker = plugin.settings().clear().markerMaterial();
        Block target = player.getTargetBlockExact(MARKER_TARGET_DISTANCE);
        if (target == null || target.getType() != marker) {
            return ActionResult.fail("マーカーブロック (" + marker.name() + ") を視線で狙って実行してください。");
        }

        World world = target.getWorld();
        Set<BlockPos> markers = collectConnectedMarkers(
                world, new BlockPos(target.getX(), target.getY(), target.getZ()), marker);
        if (markers == null) {
            return ActionResult.fail("マーカーブロックが多すぎます (最大 " + MAX_MARKERS + " 個まで)。");
        }

        // 同じ X/Z の柱は最も低いマーカーの Y を基準にする。
        Map<ColumnKey, Integer> minYByColumn = new LinkedHashMap<>();
        for (BlockPos markerPos : markers) {
            ColumnKey key = new ColumnKey(markerPos.x(), markerPos.z());
            Integer current = minYByColumn.get(key);
            if (current == null || markerPos.y() < current) {
                minYByColumn.put(key, markerPos.y());
            }
        }
        List<BlockPos> columns = new ArrayList<>(minYByColumn.size());
        for (Map.Entry<ColumnKey, Integer> entry : minYByColumn.entrySet()) {
            columns.add(new BlockPos(entry.getKey().x(), entry.getValue(), entry.getKey().z()));
        }

        ClearArea area = new ClearArea(name, world.getName(), columns);
        areas.put(name, area);
        saveAreas();
        return ActionResult.ok("エリア '" + name + "' を登録しました (マーカー " + markers.size()
                + " 個 / 柱 " + columns.size() + " 本 / ワールド " + world.getName() + ")。");
    }

    /**
     * 登録済みエリアをティック分割で空気に置き換える。
     */
    public ActionResult clearArea(CommandSender sender, String rawName) {
        ActionResult blocked = ensureNoJob();
        if (blocked != null) {
            return blocked;
        }
        if (!exceptionModePlayers.isEmpty()) {
            return ActionResult.fail("例外指定モード中のプレイヤーがいるため消去できません。"
                    + "先に例外指定モードを終了してください。");
        }
        String name = rawName == null ? "" : rawName.trim();
        ClearArea area = findArea(name);
        if (area == null) {
            return ActionResult.fail("エリア '" + name + "' は登録されていません。");
        }
        World world = Bukkit.getWorld(area.world());
        if (world == null) {
            return ActionResult.fail("ワールド '" + area.world() + "' が読み込まれていないため消去できません。");
        }

        int maxY = world.getMaxHeight() - 1;
        long total = 0;
        for (BlockPos column : area.columns()) {
            if (column.y() <= maxY) {
                total += (long) (maxY - column.y() + 1);
            }
        }
        if (total == 0) {
            return ActionResult.fail("エリア '" + area.name() + "' に消去できる範囲がありません。");
        }

        ClearJob job = new ClearJob(
                area, world, sender, maxY, total, plugin.settings().clear().blocksPerTick());
        activeJob = job;
        job.task = Bukkit.getScheduler().runTaskTimer(plugin, this::tickJob, 1L, 1L);
        return ActionResult.ok("エリア '" + area.name() + "' の消去を開始しました (対象 " + total
                + " ブロック / 例外 " + area.exceptions().size() + " 件)。");
    }

    public ActionResult deleteArea(String rawName) {
        ActionResult blocked = ensureNoJob();
        if (blocked != null) {
            return blocked;
        }
        String name = rawName == null ? "" : rawName.trim();
        ClearArea area = findArea(name);
        if (area == null) {
            return ActionResult.fail("エリア '" + name + "' は登録されていません。");
        }
        areas.remove(area.name());
        saveAreas();
        return ActionResult.ok("エリア '" + area.name() + "' を削除しました。");
    }

    /**
     * 例外指定モードの開始・終了を切り替える。
     */
    public ActionResult toggleExceptionMode(Player player) {
        ActionResult blocked = ensureNoJob();
        if (blocked != null) {
            return blocked;
        }
        UUID playerId = player.getUniqueId();
        if (exceptionModePlayers.remove(playerId)) {
            return ActionResult.ok("例外指定モードを終了しました。");
        }
        exceptionModePlayers.add(playerId);
        return ActionResult.ok("例外指定モードを開始しました。右クリックで追加、左クリックで解除、"
                + "もう一度 /kessen clear exception で終了します。");
    }

    public boolean isSelectingExceptions(Player player) {
        return exceptionModePlayers.contains(player.getUniqueId());
    }

    /**
     * 例外指定モード中のクリックを処理する。
     * クリックしたブロックが属する全てのエリアに例外を追加・解除する。
     */
    public void handleExceptionClick(Player player, Block block, boolean add) {
        if (!isSelectingExceptions(player)) {
            return;
        }
        BlockPos pos = new BlockPos(block.getX(), block.getY(), block.getZ());
        String worldName = block.getWorld().getName();
        List<String> matchedNames = new ArrayList<>();
        boolean changed = false;
        for (ClearArea area : areas.values()) {
            if (!area.world().equals(worldName) || !area.contains(pos)) {
                continue;
            }
            matchedNames.add(area.name());
            if (add) {
                if (area.addException(pos)) {
                    changed = true;
                }
            } else {
                if (area.removeException(pos)) {
                    changed = true;
                }
            }
        }
        if (matchedNames.isEmpty()) {
            sendActionBar(player, "このブロックはどのエリアにも属していません。", NamedTextColor.RED);
            return;
        }
        String joined = String.join("、", matchedNames);
        if (changed) {
            saveAreas();
            int count = exceptionCount(matchedNames);
            if (add) {
                sendActionBar(player, "例外に追加: " + joined + " (例外 " + count + " 件)", NamedTextColor.GREEN);
            } else {
                sendActionBar(player, "例外から解除: " + joined + " (例外 " + count + " 件)", NamedTextColor.GREEN);
            }
        } else if (add) {
            sendActionBar(player, "既に例外に登録されています: " + joined, NamedTextColor.YELLOW);
        } else {
            sendActionBar(player, "例外に登録されていません: " + joined, NamedTextColor.YELLOW);
        }
    }

    public void handleQuit(Player player) {
        exceptionModePlayers.remove(player.getUniqueId());
    }

    public List<String> areaNames() {
        return List.copyOf(areas.keySet());
    }

    public List<String> areaListLines() {
        if (areas.isEmpty()) {
            return List.of("登録されているエリアはありません。");
        }
        List<String> lines = new ArrayList<>();
        int index = 1;
        for (ClearArea area : areas.values()) {
            lines.add(index + ". " + area.name() + " (ワールド: " + area.world()
                    + " / 柱: " + area.columns().size()
                    + " / 例外: " + area.exceptions().size() + ")");
            index++;
        }
        return lines;
    }

    public void shutdown() {
        if (activeJob != null) {
            if (activeJob.task != null) {
                activeJob.task.cancel();
            }
            activeJob = null;
        }
        exceptionModePlayers.clear();
    }

    private void tickJob() {
        ClearJob job = activeJob;
        if (job == null) {
            return;
        }
        boolean done = job.advance();
        if (done) {
            if (job.task != null) {
                job.task.cancel();
            }
            activeJob = null;
            send(job.sender, "エリア '" + job.area.name() + "' の消去が完了しました ("
                    + job.changed + " ブロックを空気に置換 / 例外 "
                    + job.area.exceptions().size() + " 件を保持)。", NamedTextColor.GREEN);
            return;
        }
        if (job.sender instanceof Player player && player.isOnline()) {
            int percent = (int) Math.min(100, job.processed * 100 / job.total);
            player.sendActionBar(Component.text("エリア '" + job.area.name() + "' を消去中... "
                    + percent + "% (" + job.processed + "/" + job.total + ")", NamedTextColor.YELLOW));
        }
    }

    private ActionResult ensureNoJob() {
        if (activeJob == null) {
            return null;
        }
        return ActionResult.fail("現在エリア '" + activeJob.area.name()
                + "' を消去中です。完了までお待ちください。");
    }

    private ClearArea findArea(String name) {
        if (name == null) {
            return null;
        }
        ClearArea exact = areas.get(name);
        if (exact != null) {
            return exact;
        }
        for (ClearArea area : areas.values()) {
            if (area.name().equalsIgnoreCase(name)) {
                return area;
            }
        }
        return null;
    }

    private int exceptionCount(List<String> names) {
        int total = 0;
        for (String name : names) {
            ClearArea area = areas.get(name);
            if (area != null) {
                total += area.exceptions().size();
            }
        }
        return total;
    }

    private static Set<BlockPos> collectConnectedMarkers(World world, BlockPos start, Material marker) {
        Set<BlockPos> visited = new LinkedHashSet<>();
        Deque<BlockPos> queue = new ArrayDeque<>();
        visited.add(start);
        queue.add(start);
        while (!queue.isEmpty()) {
            BlockPos current = queue.poll();
            for (int[] offset : NEIGHBORS) {
                int x = current.x() + offset[0];
                int y = current.y() + offset[1];
                int z = current.z() + offset[2];
                if (y < world.getMinHeight() || y >= world.getMaxHeight()) {
                    continue;
                }
                BlockPos next = new BlockPos(x, y, z);
                if (visited.contains(next)) {
                    continue;
                }
                if (world.getBlockAt(x, y, z).getType() != marker) {
                    continue;
                }
                if (visited.size() >= MAX_MARKERS) {
                    return null;
                }
                visited.add(next);
                queue.add(next);
            }
        }
        return visited;
    }

    private void loadAreas() {
        File file = areasFile();
        if (!file.isFile()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        if (!yaml.isList("areas")) {
            if (yaml.contains("areas")) {
                plugin.getLogger().warning(AREAS_FILE_NAME + " の areas がリストではないため読み込みません。");
            }
            return;
        }
        List<Map<?, ?>> rawAreas = yaml.getMapList("areas");
        for (int index = 0; index < rawAreas.size(); index++) {
            Map<?, ?> entry = rawAreas.get(index);
            String path = "areas[" + index + "]";
            if (entry == null) {
                plugin.getLogger().warning(AREAS_FILE_NAME + " の " + path + " が空のため無視します。");
                continue;
            }
            if (!(entry.get("name") instanceof String rawName) || rawName.isBlank()
                    || !(entry.get("world") instanceof String rawWorld) || rawWorld.isBlank()) {
                plugin.getLogger().warning(AREAS_FILE_NAME + " の " + path + " の name/world が不正なため無視します。");
                continue;
            }
            String name = rawName.trim();
            String world = rawWorld.trim();
            if (findArea(name) != null) {
                plugin.getLogger().warning(AREAS_FILE_NAME + " に同名のエリア '" + name + "' があるため無視します。");
                continue;
            }
            List<BlockPos> columns = parsePositionList(
                    entry.get("columns"), path + ".columns", plugin.getLogger());
            if (columns == null || columns.isEmpty()) {
                plugin.getLogger().warning(AREAS_FILE_NAME + " の " + path + " に有効な柱がないため無視します。");
                continue;
            }
            ClearArea area = new ClearArea(name, world, columns);
            if (entry.get("exceptions") instanceof List<?> rawExceptions) {
                for (int exIndex = 0; exIndex < rawExceptions.size(); exIndex++) {
                    BlockPos pos = parsePos(rawExceptions.get(exIndex));
                    if (pos == null || !area.contains(pos)) {
                        plugin.getLogger().warning(AREAS_FILE_NAME + " の " + path + ".exceptions[" + exIndex
                                + "] が不正なため無視します。");
                        continue;
                    }
                    area.addException(pos);
                }
            }
            areas.put(name, area);
        }
    }

    private void saveAreas() {
        YamlConfiguration yaml = new YamlConfiguration();
        List<Map<String, Object>> serializedAreas = new ArrayList<>();
        for (ClearArea area : areas.values()) {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("name", area.name());
            entry.put("world", area.world());
            List<Map<String, Object>> serializedColumns = new ArrayList<>();
            for (BlockPos column : area.columns()) {
                serializedColumns.add(serializePos(column));
            }
            entry.put("columns", serializedColumns);
            List<Map<String, Object>> serializedExceptions = new ArrayList<>();
            for (BlockPos exception : area.exceptions()) {
                serializedExceptions.add(serializePos(exception));
            }
            entry.put("exceptions", serializedExceptions);
            serializedAreas.add(entry);
        }
        yaml.set("areas", serializedAreas);
        File file = areasFile();
        File parent = file.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            plugin.getLogger().warning(AREAS_FILE_NAME + " の保存先フォルダを作成できませんでした。");
            return;
        }
        try {
            yaml.save(file);
        } catch (IOException exception) {
            plugin.getLogger().warning(AREAS_FILE_NAME + " の保存に失敗しました: " + exception.getMessage());
        }
    }

    private File areasFile() {
        return new File(plugin.getDataFolder(), AREAS_FILE_NAME);
    }

    private static List<BlockPos> parsePositionList(Object raw, String path, Logger logger) {
        if (!(raw instanceof List<?> list)) {
            logger.warning(AREAS_FILE_NAME + " の " + path + " がリストではないため無視します。");
            return null;
        }
        List<BlockPos> positions = new ArrayList<>();
        for (int index = 0; index < list.size(); index++) {
            BlockPos pos = parsePos(list.get(index));
            if (pos == null) {
                logger.warning(AREAS_FILE_NAME + " の " + path + "[" + index + "] が不正な座標のため無視します。");
                continue;
            }
            positions.add(pos);
        }
        return positions;
    }

    private static BlockPos parsePos(Object raw) {
        if (!(raw instanceof Map<?, ?> map)) {
            return null;
        }
        Integer x = parseInteger(map.get("x"));
        Integer y = parseInteger(map.get("y"));
        Integer z = parseInteger(map.get("z"));
        if (x == null || y == null || z == null) {
            return null;
        }
        return new BlockPos(x, y, z);
    }

    private static Integer parseInteger(Object raw) {
        if (raw instanceof Number number) {
            double value = number.doubleValue();
            if (!Double.isFinite(value) || value != Math.rint(value)
                    || value < Integer.MIN_VALUE || value > Integer.MAX_VALUE) {
                return null;
            }
            return (int) value;
        }
        if (raw instanceof String text) {
            try {
                return Integer.parseInt(text.trim());
            } catch (NumberFormatException exception) {
                return null;
            }
        }
        return null;
    }

    private static Map<String, Object> serializePos(BlockPos pos) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("x", pos.x());
        map.put("y", pos.y());
        map.put("z", pos.z());
        return map;
    }

    private static void send(CommandSender sender, String message, NamedTextColor color) {
        sender.sendMessage(Component.text(message, color));
    }

    private static void sendActionBar(Player player, String message, NamedTextColor color) {
        player.sendActionBar(Component.text(message, color));
    }

    private record ColumnKey(int x, int z) {
    }

    /**
     * 1回分のエリア消去処理。1ティックごとに blocksPerTick 個ずつ処理する。
     */
    private static final class ClearJob {
        private final ClearArea area;
        private final World world;
        private final CommandSender sender;
        private final int maxY;
        private final int blocksPerTick;
        private final long total;
        private int columnIndex;
        private int currentY;
        private long processed;
        private long changed;
        private BukkitTask task;

        private ClearJob(
                ClearArea area,
                World world,
                CommandSender sender,
                int maxY,
                long total,
                int blocksPerTick
        ) {
            this.area = area;
            this.world = world;
            this.sender = sender;
            this.maxY = maxY;
            this.total = total;
            this.blocksPerTick = blocksPerTick;
            this.currentY = area.columns().get(0).y();
        }

        private boolean advance() {
            int budget = blocksPerTick;
            List<BlockPos> columns = area.columns();
            while (budget > 0 && columnIndex < columns.size()) {
                BlockPos column = columns.get(columnIndex);
                if (currentY < column.y()) {
                    currentY = column.y();
                }
                if (currentY > maxY) {
                    columnIndex++;
                    if (columnIndex < columns.size()) {
                        currentY = columns.get(columnIndex).y();
                    }
                    continue;
                }
                BlockPos pos = new BlockPos(column.x(), currentY, column.z());
                if (!area.hasException(pos)) {
                    Block block = world.getBlockAt(pos.x(), pos.y(), pos.z());
                    if (block.getType() != Material.AIR) {
                        block.setType(Material.AIR, false);
                        changed++;
                    }
                }
                processed++;
                currentY++;
                budget--;
                if (currentY > maxY) {
                    columnIndex++;
                    if (columnIndex < columns.size()) {
                        currentY = columns.get(columnIndex).y();
                    }
                }
            }
            return columnIndex >= columns.size();
        }
    }
}
