package dev.kessenmanage.loadout;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

class LoadoutLayoutTest {
    @Test
    void defaultLoadoutMatchesSpecification() {
        List<LoadoutLayout.DefaultEntry> entries = LoadoutLayout.DEFAULT_ENTRIES;

        assertEquals(4, entries.size());
        assertEquals(new LoadoutLayout.DefaultEntry(0, Material.WOODEN_AXE, 1), entries.get(0));
        assertEquals(new LoadoutLayout.DefaultEntry(1, Material.DIRT, 64), entries.get(1));
        assertEquals(new LoadoutLayout.DefaultEntry(2, Material.DIRT, 64), entries.get(2));
        assertEquals(new LoadoutLayout.DefaultEntry(3, Material.APPLE, 64), entries.get(3));
    }

    @Test
    void guiSlotsMapToEveryPlayerInventorySlot() {
        Set<Integer> seen = new HashSet<>();
        for (int guiSlot = 0; guiSlot < LoadoutLayout.GUI_SIZE; guiSlot++) {
            int playerSlot = LoadoutLayout.playerSlotForGuiSlot(guiSlot);
            if (guiSlot < LoadoutLayout.EDITABLE_GUI_SLOTS) {
                assertNotNull(playerSlot);
                assertEquals(guiSlot, LoadoutLayout.guiSlotForPlayerSlot(playerSlot));
                seen.add(playerSlot);
            } else {
                assertEquals(-1, playerSlot);
            }
        }
        assertEquals(LoadoutLayout.PLAYER_SLOTS, seen.size());
        assertEquals(-1, LoadoutLayout.playerSlotForGuiSlot(-1));
        assertEquals(-1, LoadoutLayout.playerSlotForGuiSlot(LoadoutLayout.GUI_SIZE));
        assertEquals(-1, LoadoutLayout.guiSlotForPlayerSlot(-1));
        assertEquals(-1, LoadoutLayout.guiSlotForPlayerSlot(LoadoutLayout.PLAYER_SLOTS));
    }

    @Test
    void layoutMatchesExpectedSections() {
        assertEquals(9, LoadoutLayout.playerSlotForGuiSlot(0));
        assertEquals(35, LoadoutLayout.playerSlotForGuiSlot(26));
        assertEquals(0, LoadoutLayout.playerSlotForGuiSlot(27));
        assertEquals(8, LoadoutLayout.playerSlotForGuiSlot(35));
        assertEquals(36, LoadoutLayout.playerSlotForGuiSlot(36));
        assertEquals(40, LoadoutLayout.playerSlotForGuiSlot(40));
        assertEquals(27, LoadoutLayout.guiSlotForPlayerSlot(0));
        assertEquals(0, LoadoutLayout.guiSlotForPlayerSlot(9));
        assertEquals(40, LoadoutLayout.guiSlotForPlayerSlot(40));
    }
}
