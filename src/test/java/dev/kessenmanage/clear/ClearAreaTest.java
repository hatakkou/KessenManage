package dev.kessenmanage.clear;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ClearAreaTest {
    @Test
    void containsOnlyColumnsAtOrAboveTheirLowestY() {
        ClearArea area = new ClearArea("arena", "world", List.of(
                new BlockPos(10, 64, 20),
                new BlockPos(11, 64, 20)));

        assertTrue(area.contains(new BlockPos(10, 64, 20)));
        assertTrue(area.contains(new BlockPos(10, 100, 20)));
        assertTrue(area.contains(new BlockPos(11, 64, 20)));
        assertFalse(area.contains(new BlockPos(10, 63, 20)));
        assertFalse(area.contains(new BlockPos(12, 64, 20)));
        assertFalse(area.contains(new BlockPos(10, 64, 21)));
    }

    @Test
    void exceptionsCanBeAddedAndRemoved() {
        ClearArea area = new ClearArea("arena", "world", List.of(new BlockPos(0, 64, 0)));
        BlockPos exception = new BlockPos(0, 70, 0);

        assertFalse(area.hasException(exception));
        assertTrue(area.addException(exception));
        assertFalse(area.addException(exception));
        assertTrue(area.hasException(exception));
        assertTrue(area.exceptions().contains(exception));
        assertTrue(area.removeException(exception));
        assertFalse(area.removeException(exception));
        assertFalse(area.hasException(exception));
    }

    @Test
    void copiesColumnsAndRejectsEmptyColumns() {
        List<BlockPos> columns = new ArrayList<>(List.of(new BlockPos(0, 64, 0)));
        ClearArea area = new ClearArea("arena", "world", columns);
        columns.clear();

        assertTrue(area.contains(new BlockPos(0, 64, 0)));
        assertThrows(IllegalArgumentException.class,
                () -> new ClearArea("arena", "world", List.of()));
    }
}
