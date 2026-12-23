package dev.kessenmanage.config;

import org.bukkit.Material;

/**
 * マーカーで登録したエリアを空気で消去する機能の設定。
 *
 * @param markerMaterial エリアのマーカーとして使うブロック
 * @param blocksPerTick  1ティックあたりに空気へ置き換える最大ブロック数
 */
public record ClearSettings(Material markerMaterial, int blocksPerTick) {
    public ClearSettings {
        if (markerMaterial == null) {
            throw new NullPointerException("markerMaterial");
        }
        if (blocksPerTick < 1) {
            throw new IllegalArgumentException("blocksPerTick must be at least 1");
        }
    }
}
