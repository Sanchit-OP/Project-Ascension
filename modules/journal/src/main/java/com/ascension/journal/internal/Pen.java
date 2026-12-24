package com.ascension.journal.internal;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Writes the journal, on a thread of its own. Everybody else only puts lines into a queue of fixed length; if it is full the line
 * is let go and counted, and nobody ever waits for the disk.
 *
 * <p>A line may come as a promise ({@link Supplier}) that is only kept here, so sorting a minute's ticks or reading a stack costs
 * the server's thread nothing.
 *
 * <p>What is written reaches the disk after {@link #FLUSH_SECONDS} at the latest, and at once for a line that says it is urgent.
 */
final class Pen {

    private static final Logger LOGGER = LoggerFactory.getLogger(Pen.class);
    private static final DateTimeFormatter NAME = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");

    static final int ROOM = 2048;
    /** Kept free for the few lines that begin and end a file. */
    private static final int SPARE = 64;
    private static final int FLUSH_SECONDS = 15;

    /** @param due when it may be written, for a line that waits for news of its own */
    private record Line(long due, boolean urgent, boolean begins, Supplier<Map<String, Object>> words) {
    }

    /** How much may lie in the folder, and how long one file may get. */
    record Limits(int files, long folderBytes, long fileBytes) {
    }

    private final BlockingQueue<Line> queue = new ArrayBlockingQueue<>(ROOM + SPARE);
    private final AtomicLong dropped = new AtomicLong();
    private final AtomicLong written = new AtomicLong();
    private final long zero = System.nanoTime();
    private final Path folder;
    private volatile Limits limits;

    @Nullable
    private volatile Thread thread;
    @Nullable
    private volatile Path lying;
    private volatile boolean closing;
    @Nullable
    private volatile CountDownLatch flushWanted;

    // From here on only the writing thread's.
    @Nullable
    private JournalFile file;
    /** The lines every file begins with, so that each can be read by itself. */
    private final List<Map<String, Object>> beginning = new ArrayList<>();
    private final List<Line> held = new ArrayList<>();
    private boolean broken;
    private int part;

    Pen(Path folder, Limits limits) {
        this.folder = folder;
        this.limits = limits;
    }

    /** Seconds since this pen was made: the journal's clock. */
    double now() {
        return (System.nanoTime() - zero) / 1.0e9;
    }

    /** Puts a line into the queue, or drops it. Any thread. */
    void write(String kind, boolean urgent, double waitSeconds, Supplier<Map<String, Object>> words) {
        if (closing || queue.size() >= ROOM || !queue.offer(line(kind, urgent, false, waitSeconds, words))) {
            dropped.incrementAndGet();
        }
    }

    /** The settings can only be read once the mods are loaded, which is after the first lines may have come. */
    void limit(Limits limits) {
        this.limits = limits;
    }

    /** As {@link #begin}, before anything is written: what already waits comes after this line. */
    void beginFirst(Supplier<Map<String, Object>> head) {
        List<Line> waiting = new ArrayList<>();
        queue.drainTo(waiting);
        begin(head);
        waiting.forEach(queue::offer);
    }

    /**
     * Begins a new file with this line. The one before, if there is one, is ended.
     */
    void begin(Supplier<Map<String, Object>> head) {
        if (!queue.offer(line("head", true, true, 0, head))) {
            dropped.incrementAndGet();
        }
    }

    private Line line(String kind, boolean urgent, boolean begins, double waitSeconds, Supplier<Map<String, Object>> words) {
        long at = System.nanoTime();
        double t = Round.two((at - zero) / 1.0e9);
        return new Line(at + (long) (waitSeconds * 1.0e9), urgent, begins, () -> {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("t", t);
            map.put("k", kind);
            map.putAll(words.get());
            return map;
        });
    }

    void start() {
        Thread writer = new Thread(this::run, "Ascension journal");
        writer.setDaemon(true);
        writer.setPriority(Thread.MIN_PRIORITY);
        thread = writer;
        writer.start();
    }

    /** Writes what is waiting and closes the file. Waits for that three seconds at most. */
    void finish() {
        closing = true;
        Thread writer = thread;
        if (writer == null) {
            return;
        }
        try {
            writer.join(3000);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    /** For a program that is about to end: what is waiting reaches the disk, the file stays open. */
    void flushNow() {
        Thread writer = thread;
        if (writer == null || !writer.isAlive()) {
            return;
        }
        CountDownLatch done = new CountDownLatch(1);
        flushWanted = done;
        try {
            if (!done.await(2, TimeUnit.SECONDS)) {
                return;
            }
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    long dropped() {
        return dropped.get();
    }

    long written() {
        return written.get();
    }

    /** The file being written, or null. */
    @Nullable
    Path lying() {
        return lying;
    }

    private void run() {
        long flushed = System.nanoTime();
        boolean dirty = false;
        while (true) {
            boolean urgent = false;
            Line next = null;
            try {
                next = queue.poll(1, TimeUnit.SECONDS);
            } catch (InterruptedException nobodyMeansThis) {
                // Nothing here interrupts this thread; whoever does gets a line written a second early.
            }
            while (next != null) {
                if (!closing && next.due > System.nanoTime()) {
                    held.add(next);
                } else {
                    dirty = true;
                    urgent |= next.urgent;
                    put(next);
                }
                next = queue.poll();
            }
            for (int i = 0; i < held.size(); i++) {
                if (closing || held.get(i).due <= System.nanoTime()) {
                    dirty = true;
                    put(held.remove(i--));
                }
            }
            CountDownLatch wanted = flushWanted;
            if (dirty && (urgent || wanted != null || System.nanoTime() - flushed > TimeUnit.SECONDS.toNanos(FLUSH_SECONDS))) {
                flush();
                dirty = false;
                flushed = System.nanoTime();
            }
            if (wanted != null) {
                flushWanted = null;
                wanted.countDown();
            }
            if (closing && queue.isEmpty() && held.isEmpty()) {
                break;
            }
        }
        close();
    }

    private void put(Line line) {
        Map<String, Object> words;
        try {
            words = line.words.get();
        } catch (RuntimeException unreadable) {
            words = Map.of("t", Round.two(now()), "k", "unwritten", "why", unreadable.toString());
        }
        if (line.begins) {
            beginning.clear();
            part = 1;
            open();
        }
        if ("head".equals(words.get("k")) || "settings".equals(words.get("k"))) {
            beginning.add(words);
        }
        write(words);
        if (file != null && file.bytes() > limits.fileBytes()) {
            part++;
            open();
            for (Map<String, Object> each : beginning) {
                Map<String, Object> again = new LinkedHashMap<>(each);
                again.put("part", part);
                write(again);
            }
        }
    }

    private void write(Map<String, Object> words) {
        if (file == null) {
            return;
        }
        try {
            file.write(words);
            written.incrementAndGet();
        } catch (IOException failure) {
            giveUp(failure);
        } catch (RuntimeException unwritable) {
            // A number that is not one, for instance. The line is lost, the journal goes on.
            dropped.incrementAndGet();
        }
    }

    private void open() {
        close();
        if (broken) {
            return;
        }
        try {
            Files.createDirectories(folder);
            // Room for the new one too: one file and its full size less.
            JournalFiles.makeRoom(folder, Math.max(0, limits.files() - 1), Math.max(0, limits.folderBytes() - limits.fileBytes()));
            String name = NAME.format(LocalDateTime.now());
            Path path = folder.resolve(name + JournalFiles.ENDING);
            for (int again = 2; Files.exists(path); again++) {
                path = folder.resolve(name + "_" + again + JournalFiles.ENDING);
            }
            file = new JournalFile(path);
            lying = path;
        } catch (IOException failure) {
            giveUp(failure);
        }
    }

    private void flush() {
        if (file != null) {
            try {
                file.flush();
            } catch (IOException failure) {
                giveUp(failure);
            }
        }
    }

    private void close() {
        JournalFile old = file;
        file = null;
        lying = null;
        if (old != null) {
            try {
                old.close();
            } catch (IOException failure) {
                giveUp(failure);
            }
        }
    }

    /** A full or missing disk ends the journal and nothing else. */
    private void giveUp(IOException failure) {
        if (broken) {
            return;
        }
        broken = true;
        LOGGER.warn("The server's journal cannot be written and stops here: {}", failure.toString());
        close();
    }
}
