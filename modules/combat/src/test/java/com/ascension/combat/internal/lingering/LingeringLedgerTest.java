package com.ascension.combat.internal.lingering;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ascension.combat.api.lingering.LingeringKind;
import com.ascension.combat.api.lingering.LingeringKind.Again;
import com.ascension.combat.api.lingering.LingeringKind.Share;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.Holder;
import org.junit.jupiter.api.Test;

/**
 * The rules of damage over time (docs/technical/lingering-damage.md) as arithmetic: when beats fall, what each is worth, and what a second hit does.
 * What a beat does to a real target is {@code LingeringChecks}' on a server.
 */
class LingeringLedgerTest {

    private static final UUID TARGET = new UUID(1, 1);
    private static final UUID ANNA = new UUID(2, 1);
    private static final UUID BEN = new UUID(2, 2);
    private static final float NEAR = 1e-3f;

    private final LingeringLedger ledger = new LingeringLedger();

    /** Three seconds, a beat every half second. What it is dealt as does not matter to the ledger. */
    private static Holder<LingeringKind> kind(Again again, int stacks) {
        return Holder.direct(new LingeringKind(null, 0xFFFFFF, 60, 10, Share.NONE, Map.of(), Optional.empty(), again, stacks));
    }

    private record Fallen(long at, float raw, UUID by) {
    }

    private List<Fallen> run(long from, long to) {
        List<Fallen> fallen = new ArrayList<>();
        for (long now = from; now <= to; now++) {
            for (LingeringLedger.Beat beat : ledger.due(now)) {
                fallen.add(new Fallen(now, beat.raw(), beat.by()));
            }
        }
        return fallen;
    }

    private static float sum(List<Fallen> beats) {
        float all = 0.0f;
        for (Fallen beat : beats) {
            all += beat.raw();
        }
        return all;
    }

    @Test
    void oneHitIsSixBeatsAndThenNothing() {
        assertTrue(ledger.set(TARGET, kind(Again.ONE, 1), ANNA, 60.0f, 0));
        List<Fallen> beats = run(0, 200);
        assertEquals(List.of(10L, 20L, 30L, 40L, 50L, 60L), beats.stream().map(Fallen::at).toList());
        assertEquals(60.0f, sum(beats), NEAR);
        assertTrue(ledger.isEmpty());
    }

    @Test
    void aFastWeaponNeverMovesTheBeat() {
        var kind = kind(Again.ONE, 1);
        List<Fallen> beats = new ArrayList<>();
        for (long now = 0; now <= 100; now++) {
            if (now % 4 == 0) {
                ledger.set(TARGET, kind, ANNA, 60.0f, now);
            }
            for (LingeringLedger.Beat beat : ledger.due(now)) {
                beats.add(new Fallen(now, beat.raw(), beat.by()));
            }
        }
        assertEquals(List.of(10L, 20L, 30L, 40L, 50L, 60L, 70L, 80L, 90L, 100L), beats.stream().map(Fallen::at).toList());
        beats.forEach(beat -> assertEquals(10.0f, beat.raw(), NEAR));
        assertEquals(6, run(101, 300).size(), "three seconds after the last hit it is over");
    }

    @Test
    void ofOneTheStrongerCounts() {
        var kind = kind(Again.ONE, 1);
        ledger.set(TARGET, kind, ANNA, 60.0f, 0);
        assertFalse(ledger.set(TARGET, kind, BEN, 30.0f, 5), "a weaker one from somebody else changes nothing");
        assertEquals(60.0f, ledger.left(TARGET, kind), NEAR);
        assertTrue(ledger.set(TARGET, kind, BEN, 120.0f, 5), "a stronger one takes over");
        List<Fallen> beats = run(0, 200);
        assertEquals(10L, beats.getFirst().at(), "and the beat stays where it was");
        beats.forEach(beat -> assertEquals(BEN, beat.by()));
        assertEquals(20.0f, beats.getFirst().raw(), NEAR);
    }

    @Test
    void ofOneItsOwnerMaySetAWeakerOne() {
        var kind = kind(Again.ONE, 1);
        ledger.set(TARGET, kind, ANNA, 60.0f, 0);
        assertTrue(ledger.set(TARGET, kind, ANNA, 30.0f, 0));
        assertEquals(30.0f, sum(run(0, 200)), NEAR);
    }

    @Test
    void oneForEachStandsSideBySide() {
        var kind = kind(Again.EACH, 1);
        ledger.set(TARGET, kind, ANNA, 60.0f, 0);
        ledger.set(TARGET, kind, BEN, 30.0f, 3);
        ledger.set(TARGET, kind, ANNA, 60.0f, 3);
        assertEquals(2, ledger.due(13).size());
        assertEquals(1, ledger.targets());
        assertEquals(75.0f, sum(run(14, 200)), NEAR);
    }

    @Test
    void stacksGrowToTheirMost() {
        var kind = kind(Again.STACK, 3);
        for (int i = 0; i < 5; i++) {
            ledger.set(TARGET, kind, ANNA, 6.0f, 0);
        }
        assertEquals(18.0f, sum(run(0, 200)), NEAR);
    }

    @Test
    void aDebtIsPaidWholeWhateverIsAddedToIt() {
        var kind = kind(Again.ADD, 1);
        ledger.set(TARGET, kind, null, 12.0f, 0);
        float paid = sum(run(0, 25));
        ledger.set(TARGET, kind, null, 30.0f, 25);
        assertEquals(42.0f - paid, ledger.left(TARGET, kind), NEAR);
        assertEquals(42.0f, paid + sum(run(26, 300)), NEAR);
        assertTrue(ledger.isEmpty());
    }

    @Test
    void easingTakesAShareOfWhatIsStillToCome() {
        var kind = kind(Again.ADD, 1);
        ledger.set(TARGET, kind, null, 20.0f, 0);
        assertEquals(3.0f, ledger.ease(TARGET, kind, 0.15f), NEAR);
        assertEquals(17.0f, sum(run(0, 200)), NEAR);
    }

    @Test
    void endingForgettingAndNothing() {
        var kind = kind(Again.ONE, 1);
        ledger.set(TARGET, kind, ANNA, 60.0f, 0);
        ledger.end(TARGET, kind);
        assertTrue(ledger.isEmpty());
        ledger.set(TARGET, kind, ANNA, 60.0f, 0);
        ledger.forget(TARGET);
        assertTrue(run(0, 200).isEmpty());
        assertFalse(ledger.set(TARGET, kind, ANNA, 0.0f, 0));
        assertFalse(ledger.set(TARGET, kind, ANNA, Float.NaN, 0));
        assertEquals(0.0f, ledger.left(TARGET, kind));
    }

    @Test
    void oneTargetHoldsOnlySoMany() {
        var kind = kind(Again.EACH, 1);
        for (int i = 0; i < LingeringLedger.MOST_ON_ONE; i++) {
            assertTrue(ledger.set(TARGET, kind, new UUID(3, i), 6.0f, 0));
        }
        assertFalse(ledger.set(TARGET, kind, new UUID(3, 999), 6.0f, 0));
    }
}
