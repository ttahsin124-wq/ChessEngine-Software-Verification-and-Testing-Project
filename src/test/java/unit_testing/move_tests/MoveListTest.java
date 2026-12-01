package unit_testing.move_tests;

import Move.MoveList;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Unit tests for the fixed-capacity move container. */
@DisplayName("MoveList")
class MoveListTest {

    @Test
    @DisplayName("a new list is empty")
    void newListIsEmpty() {
        assertEquals(0, new MoveList().getSize());
    }

    @Test
    @DisplayName("addMove increases the size and keeps insertion order")
    void addKeepsOrder() {
        MoveList list = new MoveList();
        list.addMove(11);
        list.addMove(22);
        list.addMove(33);
        assertEquals(3, list.getSize());
        assertArrayEquals(new int[]{11, 22, 33}, java.util.Arrays.copyOf(list.getMoves(), 3));
    }

    @Test
    @DisplayName("clear resets the size to 0 and the list can be reused")
    void clearAndReuse() {
        MoveList list = new MoveList();
        list.addMove(1);
        list.addMove(2);
        list.clear();
        assertEquals(0, list.getSize());
        list.addMove(99);
        assertEquals(1, list.getSize());
        assertEquals(99, list.getMoves()[0]);
    }

    @Test
    @DisplayName("boundary: holds exactly 256 moves (more than the chess maximum of 218)")
    void capacity256() {
        MoveList list = new MoveList();
        for (int i = 0; i < 256; i++) list.addMove(i);
        assertEquals(256, list.getSize());
        assertEquals(255, list.getMoves()[255]);
    }

    @Test
    @DisplayName("boundary: the 257th move exceeds the fixed capacity")
    void capacityExceeded() {
        MoveList list = new MoveList();
        for (int i = 0; i < 256; i++) list.addMove(i);
        assertThrows(ArrayIndexOutOfBoundsException.class, () -> list.addMove(256));
    }

    @Test
    @DisplayName("getMoves() returns the backing array, so its length is the capacity, not the size")
    void backingArrayLength() {
        // Documents the API trap behind defect D7 (PlayerBotController checks Moves.length == 0).
        MoveList list = new MoveList();
        assertEquals(256, list.getMoves().length);
        assertEquals(0, list.getSize());
    }
}
