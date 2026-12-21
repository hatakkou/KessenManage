package dev.kessenmanage.config;

import java.util.Objects;
import org.bukkit.Location;
import org.bukkit.World;

/**
 * 決闘アリーナのスポーン地点 1 つ分の設定。
 *
 * @param world ワールド名
 * @param x     X 座標
 * @param y     Y 座標
 * @param z     Z 座標
 * @param yaw   向き (左右)
 * @param pitch 向き (上下)
 */
public record ArenaSpawn(String world, double x, double y, double z, float yaw, float pitch) {
    public ArenaSpawn {
        Objects.requireNonNull(world, "world");
        if (world.isBlank()) {
            throw new IllegalArgumentException("world must not be blank");
        }
    }

    /**
     * 指定したワールドに変換する。ワールドが読み込まれていない場合は null を返す。
     */
    public Location toLocation(World targetWorld) {
        if (targetWorld == null) {
            return null;
        }
        return new Location(targetWorld, x, y, z, yaw, pitch);
    }
}
