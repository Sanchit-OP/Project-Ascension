package com.ascension.combat.internal.enchanting.library;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class LibraryStoreTest {

    @Test
    void aHigherLevelReplacesALowerOne() {
        LibraryStore store = new LibraryStore();
        store.absorb("minecraft:sharpness", 2, 5);
        assertEquals(4, store.absorb("minecraft:sharpness", 4, 5).level());
        assertEquals(4, store.absorb("minecraft:sharpness", 1, 5).level());
    }

    @Test
    void twoEqualLevelsMakeTheNextOneUpButNeverPastTheMaximum() {
        LibraryStore store = new LibraryStore();
        store.absorb("minecraft:sharpness", 3, 5);
        assertEquals(4, store.absorb("minecraft:sharpness", 3, 5).level());
        store.set("minecraft:sharpness", 5);
        assertEquals(new LibraryStore.Joined(5, 16), store.absorb("minecraft:sharpness", 5, 5));
    }

    @Test
    void manySmallBooksAddUp() {
        LibraryStore store = new LibraryStore();
        for (int i = 1; i <= 16; i++) {
            LibraryStore.Joined joined = store.absorb("minecraft:sharpness", 1, 5);
            assertEquals(i < 2 ? 1 : i < 4 ? 2 : i < 8 ? 3 : i < 16 ? 4 : 5, joined.level());
            assertEquals(0, joined.left());
        }
        assertEquals(new LibraryStore.Joined(5, 1), store.absorb("minecraft:sharpness", 1, 5));
    }

    @Test
    void whatGoesPastTheTopIsHandedBack() {
        LibraryStore store = new LibraryStore();
        store.set("minecraft:sharpness", 4);
        store.setSpare("minecraft:sharpness", 6);
        assertEquals(750, store.share("minecraft:sharpness"));
        assertEquals(new LibraryStore.Joined(5, 2), store.absorb("minecraft:sharpness", 3, 5));
        assertEquals(List.of(2), LibraryStore.books(2));
        assertEquals(0, store.spare("minecraft:sharpness"));
    }

    @Test
    void nothingIsLostWhenTheLibraryIsBroken() {
        LibraryStore store = new LibraryStore();
        store.absorb("minecraft:sharpness", 3, 5);
        store.absorb("minecraft:sharpness", 2, 5);
        assertEquals(List.of(2, 3), store.booksOf("minecraft:sharpness"));
        LibraryStore next = new LibraryStore();
        store.booksOf("minecraft:sharpness").forEach(level -> next.absorb("minecraft:sharpness", level, 5));
        assertEquals(3, next.level("minecraft:sharpness"));
        assertEquals(2, next.spare("minecraft:sharpness"));
    }

    @Test
    void aBookAboveTheMaximumStaysAndIsNotMade() {
        LibraryStore store = new LibraryStore();
        store.set("minecraft:sharpness", 5);
        assertEquals(new LibraryStore.Joined(6, 16), store.absorb("minecraft:sharpness", 6, 5));
        assertEquals(new LibraryStore.Joined(6, 32), store.absorb("minecraft:sharpness", 6, 5));
        assertEquals(new LibraryStore.Joined(255, 0), store.absorb("minecraft:sharpness", 255, 5));
        assertEquals(new LibraryStore.Joined(255, 0), store.absorb("minecraft:sharpness", 255, 5));
        assertEquals(List.of(255), store.booksOf("minecraft:sharpness"));
    }

    @Test
    void aBookFromALibraryTeachesAndNeverCounts() {
        LibraryStore store = new LibraryStore();
        assertTrue(store.learn("minecraft:sharpness", 3));
        assertFalse(store.learn("minecraft:sharpness", 3));
        assertFalse(store.learn("minecraft:sharpness", 2));
        assertEquals(3, store.level("minecraft:sharpness"));
        assertEquals(0, store.spare("minecraft:sharpness"));
    }

    @Test
    void aFirstBookStoresItsOwnLevel() {
        LibraryStore store = new LibraryStore();
        assertEquals(3, store.absorb("minecraft:sharpness", 3, 5).level());
        assertEquals(1, store.view().size());
    }

    @Test
    void costIsTheSumOfLevelsAndAtLeastOne() {
        assertEquals(9, LibraryStore.cost(List.of(5, 3, 1)));
        assertEquals(1, LibraryStore.cost(List.of()));
    }

    @Test
    void settingZeroRemoves() {
        LibraryStore store = new LibraryStore();
        store.set("a:b", 2);
        store.set("a:b", 0);
        assertTrue(store.isEmpty());
    }
}
