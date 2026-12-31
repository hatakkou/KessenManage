package dev.kessenmanage.loadout;

import java.util.List;
import org.bukkit.Material;

/**
 * 固定装備セットの GUI スロットとプレイヤーインベントリのスロット対応、
 * およびデフォルト装備の定義。
 */
public final class LoadoutLayout {
    /** プレイヤーのインベントリ全体 (ホットバー・メイン・防具・オフハンド) のスロット数。 */
    public static final int PLAYER_SLOTS = 41;
    /** 編集 GUI (チェスト) のスロット数。 */
    public static final int GUI_SIZE = 45;
    /** 編集可能な先頭からのスロット数。残りは飾り用。 */
    public static final int EDITABLE_GUI_SLOTS = 41;

    public record DefaultEntry(int playerSlot, Material material, int amount) {
    }

    /**
     * デフォルトの固定装備。
     * 木の斧×1、土×64×2スタック、りんご×64。
     */
    public static final List<DefaultEntry> DEFAULT_ENTRIES = List.of(
            new DefaultEntry(0, Material.WOODEN_AXE, 1),
            new DefaultEntry(1, Material.DIRT, 64),
            new DefaultEntry(2, Material.DIRT, 64),
            new DefaultEntry(3, Material.APPLE, 64));

    /**
     * GUI スロット → プレイヤーインベントリのスロット番号。
     * 上3段 (0〜26) がメインインベントリ (9〜35)、4段目 (27〜35) がホットバー (0〜8)、
     * 5段目 (36〜40) が防具4枠とオフハンド (36〜40)。41〜44 は -1。
     */
    private static final int[] GUI_TO_PLAYER = buildGuiToPlayer();

    private LoadoutLayout() {
    }

    private static int[] buildGuiToPlayer() {
        int[] map = new int[GUI_SIZE];
        for (int guiSlot = 0; guiSlot < GUI_SIZE; guiSlot++) {
            map[guiSlot] = -1;
        }
        for (int guiSlot = 0; guiSlot < 27; guiSlot++) {
            map[guiSlot] = 9 + guiSlot;
        }
        for (int guiSlot = 27; guiSlot < 36; guiSlot++) {
            map[guiSlot] = guiSlot - 27;
        }
        for (int guiSlot = 36; guiSlot < 41; guiSlot++) {
            map[guiSlot] = guiSlot;
        }
        return map;
    }

    /**
     * GUI スロットに対応するプレイヤーインベントリのスロット番号。編集不可の飾り枠は -1。
     */
    public static int playerSlotForGuiSlot(int guiSlot) {
        if (guiSlot < 0 || guiSlot >= GUI_SIZE) {
            return -1;
        }
        return GUI_TO_PLAYER[guiSlot];
    }

    /**
     * プレイヤーインベントリのスロット番号に対応する GUI スロット。範囲外なら -1。
     */
    public static int guiSlotForPlayerSlot(int playerSlot) {
        if (playerSlot < 0 || playerSlot >= PLAYER_SLOTS) {
            return -1;
        }
        for (int guiSlot = 0; guiSlot < EDITABLE_GUI_SLOTS; guiSlot++) {
            if (GUI_TO_PLAYER[guiSlot] == playerSlot) {
                return guiSlot;
            }
        }
        return -1;
    }
}
