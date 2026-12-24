package com.ascension.journal.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ascension.journal.internal.JournalFiles.Lying;
import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import java.util.zip.GZIPInputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class JournalFilesTest {

    @TempDir
    Path folder;

    /** Everything that can be read before the file ends, however it ends. */
    private static String readable(Path file) throws IOException {
        ByteArrayOutputStream text = new ByteArrayOutputStream();
        try (InputStream in = new GZIPInputStream(Files.newInputStream(file))) {
            for (int b = in.read(); b >= 0; b = in.read()) {
                text.write(b);
            }
        } catch (EOFException cut) {
            // As after a kill.
        }
        return text.toString(StandardCharsets.UTF_8);
    }

    @Test
    void theOldestGoFirst() {
        List<Lying> files = List.of(new Lying("2026-03", 10), new Lying("2026-01", 10), new Lying("2026-02", 10));
        assertEquals(List.of("2026-01"), JournalFiles.tooMany(files, 2, 1000));
        assertEquals(List.of("2026-01", "2026-02"), JournalFiles.tooMany(files, 10, 15));
        assertEquals(List.of(), JournalFiles.tooMany(files, 3, 30));
    }

    @Test
    void aFileThatIsNeverClosedCanBeReadUpToTheLastFlush() throws IOException {
        JournalFile file = new JournalFile(folder.resolve("a.jsonl.gz"));
        file.write(Map.of("k", "one"));
        file.flush();
        file.write(Map.of("k", "two"));
        Path copy = Files.copy(file.path(), folder.resolve("killed.jsonl.gz"));
        file.close();
        assertEquals("{\"k\":\"one\"}\n", readable(copy));
        assertEquals("{\"k\":\"one\"}\n{\"k\":\"two\"}\n", readable(file.path()));
    }

    @Test
    void thePenBeginsGoesOnAndEnds() throws IOException {
        Pen pen = new Pen(folder, new Pen.Limits(5, 1 << 20, 1 << 16));
        pen.write("early", false, 0, () -> Map.of("n", 0));
        pen.beginFirst(() -> Map.of("format", 1));
        pen.start();
        pen.write("later", false, 0.2, () -> Map.of("n", 1));
        pen.write("broken", false, 0, () -> {
            throw new IllegalStateException("cannot be put into words");
        });
        pen.write("not a number", false, 0, () -> Map.of("n", Double.NaN));
        pen.finish();
        List<Path> files;
        try (Stream<Path> all = Files.list(folder)) {
            files = all.toList();
        }
        assertEquals(1, files.size());
        String text = readable(files.getFirst());
        assertTrue(text.startsWith("{\"t\":"), text);
        assertTrue(text.contains("\"k\":\"head\""), text);
        assertTrue(text.contains("\"k\":\"early\""), "what came before the file was begun is in it");
        assertTrue(text.contains("\"k\":\"later\""), "a line that waits is written when the pen is put down");
        assertTrue(text.contains("\"k\":\"unwritten\""), text);
        assertEquals(1, pen.dropped(), "a number that is none costs its line and nothing else");
    }

    @Test
    void aFullQueueDropsAndCountsAndNeverWaits() {
        Pen pen = new Pen(folder, new Pen.Limits(5, 1 << 20, 1 << 16));
        for (int i = 0; i < Pen.ROOM + 100; i++) {
            pen.write("x", false, 0, Map::of);
        }
        assertEquals(100, pen.dropped());
    }

    @Test
    void aFileThatGrowsTooLongGoesOnInAnother() throws IOException {
        Pen pen = new Pen(folder, new Pen.Limits(50, 1 << 30, 2000));
        pen.beginFirst(() -> Map.of("format", 1));
        pen.start();
        java.util.Random random = new java.util.Random(1);
        for (int i = 0; i < 600; i++) {
            byte[] noise = new byte[90];
            random.nextBytes(noise);
            String text = java.util.HexFormat.of().formatHex(noise);
            pen.write("noise", true, 0, () -> Map.of("text", text));
        }
        pen.finish();
        try (Stream<Path> all = Files.list(folder)) {
            List<Path> files = all.toList();
            assertTrue(files.size() > 1, "one file only");
            for (Path each : files) {
                assertTrue(readable(each).startsWith("{\"t\":"), "each begins with a head");
                assertTrue(readable(each).contains("\"format\":1"));
            }
        }
    }
}
