package com.ascension.combat.client.body;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** The arithmetic of a body motion. How it looks is for {@code tools/body-preview} and the game; this is that hands and points are where the files say. */
class BodyMotionTest {

    private static final Path FILES = Path.of("src/main/resources/assets/ascension_combat/body_motion");

    private static Motion read(String text) {
        return Motion.read(JsonParser.parseString(text).getAsJsonObject());
    }

    private static Motion file(String name) throws IOException {
        return read(Files.readString(FILES.resolve(name + ".json")));
    }

    /** Where a place on a box is, right, up and forward of the feet, before the whole body is turned. */
    private static Vector3f on(Skeleton s, int part, Vector3f at) {
        Vector3f there = s.turn[part].transform(new Vector3f(at)).add(s.place[part]);
        return new Vector3f(s.moved.x - there.x, 24.0f + s.moved.y - there.y, s.moved.z - there.z);
    }

    @Test
    void everyFileReadsAndHasNoWildNumbers() throws IOException {
        try (var files = Files.list(FILES)) {
            for (Path path : files.toList()) {
                Motion motion = read(Files.readString(path));
                for (float time = 0.0f; time < motion.length(); time += 0.25f) {
                    Skeleton s = new Skeleton(motion.at(time), time, 20.0f);
                    for (int part = 0; part < Skeleton.PARTS; part++) {
                        assertTrue(s.place[part].isFinite() && s.turn[part].isFinite(), path + " at " + time);
                    }
                    assertTrue(s.item.isFinite(), path + " at " + time);
                }
            }
        }
    }

    @Test
    void theHandIsWhereTheFileSays() {
        Motion motion = read("{\"length\":4,\"in\":0,\"out\":0,\"moments\":[{\"at\":0,\"right_hand\":[7,16,8],\"left_foot\":[-3,0,4]}]}");
        Skeleton s = new Skeleton(motion.at(1.0f), 1.0f, 16.0f);
        assertEquals(0.0f, on(s, Skeleton.RIGHT_ARM, new Vector3f(-1.0f, 10.0f, -2.0f)).distance(7.0f, 16.0f, 8.0f), 0.01f);
        assertEquals(0.0f, on(s, Skeleton.LEFT_LEG, new Vector3f(0.0f, 12.0f, 0.0f)).distance(-3.0f, 0.0f, 4.0f), 0.01f);
    }

    @Test
    void theWeaponPointsWhereTheFileSays() {
        // Straight down, however the arm that holds it is turned.
        Motion motion = read("{\"length\":4,\"in\":0,\"out\":0,\"moments\":[{\"at\":0,\"chest\":[30,20,0],\"right_hand\":[2,15,11],\"blade\":[-90,0,0]}]}");
        Skeleton s = new Skeleton(motion.at(1.0f), 1.0f, 16.0f);
        float ten = (float) Math.toRadians(10.0);
        Vector3f blade = new Vector3f(0.0f, (float) Math.cos(ten), -(float) Math.sin(ten));
        s.item.transform(blade);
        new org.joml.Matrix3f(-1, 0, 0, 0, 0, -1, 0, -1, 0).transform(blade);
        s.turn[Skeleton.RIGHT_ARM].transform(blade);
        assertEquals(0.0f, blade.distance(0.0f, 1.0f, 0.0f), 0.01f); // down is +y in a model
    }

    @Test
    void aPlantedWeaponStandsInTheGround() throws IOException {
        Motion motion = file("last_word");
        for (float reach : new float[] {12.0f, 18.0f, 26.0f, 36.0f}) {
            Skeleton s = new Skeleton(motion.at(20.0f), 20.0f, reach);
            float point = s.grip.y + s.blade.y * reach;
            assertTrue(point < 0.0f, "a weapon " + reach + " long ends at " + point);
            assertTrue(s.grip.y >= 10.0f && s.grip.y <= 18.0f, "the hand on it is at " + s.grip.y);
        }
    }

    @Test
    void bothHandsAreOnTheHilt() throws IOException {
        Skeleton s = new Skeleton(file("last_word").at(20.0f), 20.0f, 20.0f);
        Vector3f right = on(s, Skeleton.RIGHT_ARM, new Vector3f(-1.0f, 10.0f, -2.0f));
        Vector3f left = on(s, Skeleton.LEFT_ARM, new Vector3f(1.0f, 10.0f, -1.0f));
        assertTrue(right.distance(left) < 5.0f, "they are " + right.distance(left) + " apart");
    }

    @Test
    void itComesInAndGoesOut() {
        Motion motion = read("{\"length\":10,\"in\":2,\"out\":4,\"moments\":[{\"at\":0,\"turn\":0}]}");
        assertEquals(0.0f, motion.weight(0.0f));
        assertEquals(0.5f, motion.weight(1.0f), 0.001f);
        assertEquals(1.0f, motion.weight(5.0f));
        assertEquals(0.5f, motion.weight(8.0f), 0.001f);
        assertEquals(0.0f, motion.weight(10.0f));
        assertEquals(0.0f, motion.weight(-1.0f));
    }

    @Test
    void aFileWithAMistakeIsRefused() {
        for (String moments : List.of("{\"at\":0,\"elbow\":3}", "{\"at\":0,\"hips\":[1,2]}", "{\"at\":3},{\"at\":3}")) {
            assertThrows(JsonParseException.class, () -> read("{\"length\":4,\"in\":0,\"out\":0,\"moments\":[" + moments + "]}"), moments);
        }
    }
}
