package dev.kessenmanage.clear;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * マーカーブロックから登録した消去エリア。
 * columns の各座標を柱の最下点として、その位置から上を消去対象にする。
 */
public final class ClearArea {
    private final String name;
    private final String world;
    private final List<BlockPos> columns;
    private final Set<BlockPos> exceptions = new LinkedHashSet<>();

    public ClearArea(String name, String world, List<BlockPos> columns) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("name must not be blank");
        }
        if (world == null || world.isBlank()) {
            throw new IllegalArgumentException("world must not be blank");
        }
        Objects.requireNonNull(columns, "columns");
        if (columns.isEmpty()) {
            throw new IllegalArgumentException("columns must not be empty");
        }
        this.name = name;
        this.world = world;
        this.columns = List.copyOf(new ArrayList<>(columns));
    }

    public String name() {
        return name;
    }

    public String world() {
        return world;
    }

    public List<BlockPos> columns() {
        return columns;
    }

    public Set<BlockPos> exceptions() {
        return Collections.unmodifiableSet(exceptions);
    }

    /**
     * 指定した座標がこのエリアの消去対象に含まれるかを返す。
     * 同じ X/Z にある柱の最下点以上の Y なら対象。
     */
    public boolean contains(BlockPos pos) {
        for (BlockPos column : columns) {
            if (column.x() == pos.x() && column.z() == pos.z() && pos.y() >= column.y()) {
                return true;
            }
        }
        return false;
    }

    public boolean addException(BlockPos pos) {
        return exceptions.add(pos);
    }

    public boolean removeException(BlockPos pos) {
        return exceptions.remove(pos);
    }

    public boolean hasException(BlockPos pos) {
        return exceptions.contains(pos);
    }
}
