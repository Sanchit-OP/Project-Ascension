package com.ascension.combat.client.dev;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** The camera curve's numbers. Whether it looks smooth on screen is a client test, not this. */
class CameraSplineTest {

    private static final double NO_FOV = Double.NaN;

    private static CameraSpline.Key key(double t, double x, double yaw) {
        return new CameraSpline.Key(t, x, 64, 0, yaw, 0, NO_FOV);
    }

    @Test
    void passesThroughEveryKey() {
        CameraSpline s = new CameraSpline(List.of(key(0, 0, 0), key(2, 10, 30), key(5, 4, 60), key(10, 20, 10)), false);
        assertEquals(10, s.duration(), 1e-9);
        assertEquals(0, s.sample(0)[CameraSpline.X], 1e-9);
        assertEquals(10, s.sample(2)[CameraSpline.X], 1e-9);
        assertEquals(4, s.sample(5)[CameraSpline.X], 1e-9);
        assertEquals(20, s.sample(10)[CameraSpline.X], 1e-9);
        assertEquals(60, s.sample(5)[CameraSpline.YAW], 1e-9);
    }

    @Test
    void twoKeysAreAStraightMoveAtASteadySpeed() {
        CameraSpline s = new CameraSpline(List.of(key(0, 0, 0), key(10, 100, 0)), false);
        for (int i = 0; i <= 10; i++) {
            assertEquals(i * 10, s.sample(i)[CameraSpline.X], 1e-9);
        }
    }

    @Test
    void easeStartsAndEndsAtRest() {
        CameraSpline s = new CameraSpline(List.of(key(0, 0, 0), key(10, 100, 0)), true);
        assertEquals(50, s.sample(5)[CameraSpline.X], 1e-9);
        assertTrue(s.sample(0.5)[CameraSpline.X] < 5 - 1, "slower than steady near the start");
    }

    @Test
    void theMotionIsContinuousAcrossAKey() {
        CameraSpline s = new CameraSpline(List.of(key(0, 0, 0), key(1, 5, 0), key(4, 40, 0), key(6, 30, 0)), false);
        double e = 1e-6;
        double before = (s.sample(1)[CameraSpline.X] - s.sample(1 - e)[CameraSpline.X]) / e;
        double after = (s.sample(1 + e)[CameraSpline.X] - s.sample(1)[CameraSpline.X]) / e;
        assertEquals(before, after, 1e-3);
    }

    @Test
    void aRepeatedKeyHoldsStillWithNoDrift() {
        CameraSpline s = new CameraSpline(List.of(key(0, 0, 0), key(3, 10, 0), key(5, 10, 0), key(8, 30, 0)), false);
        for (double t = 3; t <= 5; t += 0.25) {
            assertEquals(10, s.sample(t)[CameraSpline.X], 1e-9);
        }
    }

    @Test
    void yawTakesTheShortWayRound() {
        CameraSpline s = new CameraSpline(List.of(key(0, 0, 170), key(2, 0, -170)), false);
        assertEquals(180, s.sample(1)[CameraSpline.YAW], 1e-9);
    }

    @Test
    void outsideThePathTheCameraHoldsAtTheEnds() {
        CameraSpline s = new CameraSpline(List.of(key(0, 0, 0), key(4, 8, 0)), false);
        assertEquals(0, s.sample(-1)[CameraSpline.X], 1e-9);
        assertEquals(8, s.sample(99)[CameraSpline.X], 1e-9);
    }

    @Test
    void aMissingFieldOfViewCarriesTheOneBefore() {
        CameraSpline s = new CameraSpline(List.of(
                new CameraSpline.Key(0, 0, 0, 0, 0, 0, NO_FOV),
                new CameraSpline.Key(2, 1, 0, 0, 0, 0, 70),
                new CameraSpline.Key(4, 2, 0, 0, 0, 0, NO_FOV),
                new CameraSpline.Key(6, 3, 0, 0, 0, 0, 50)), false);
        assertTrue(s.hasFov());
        assertEquals(70, s.sample(0)[CameraSpline.FOV], 1e-9);
        assertEquals(70, s.sample(3)[CameraSpline.FOV], 1e-9);
        assertEquals(50, s.sample(6)[CameraSpline.FOV], 1e-9);
        assertFalse(new CameraSpline(List.of(key(0, 0, 0), key(1, 1, 0)), false).hasFov());
    }

    @Test
    void timesMustRise() {
        assertThrows(IllegalArgumentException.class, () -> new CameraSpline(List.of(key(0, 0, 0), key(0, 1, 0)), false));
        assertThrows(IllegalArgumentException.class, () -> new CameraSpline(List.of(), false));
    }

    @Test
    void obsAuthenticationMatchesTheProtocolsWorkedExample() {
        // OBS WebSocket 5's worked example (its protocol document); the same answer as Python's hashlib, which obsws-python uses.
        String answer = ObsRecorder.authentication("supersecretpassword",
                "lM1GncleQOaCu9lT1yeUZhFYnqhsLLP1G5lAGo3ixaI=", "+IxH4CnCiqpX1rM9scsNynZzbOe4KhDeYcTNS3PDaeY=");
        assertEquals("1Ct943GAT+6YQUUX47Ia/ncufilbe6+oD6lY+5kaCu4=", answer);
    }
}
