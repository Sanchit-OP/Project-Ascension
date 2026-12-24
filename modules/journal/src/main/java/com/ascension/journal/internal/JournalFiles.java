package com.ascension.journal.internal;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/** The folder the journals lie in, and which of them have to go. */
public final class JournalFiles {

    static final String ENDING = ".jsonl.gz";

    /** One file, by name and size. The names begin with the date, so their order is their age. */
    record Lying(String name, long bytes) {
    }

    private JournalFiles() {
    }

    /** The oldest files that have to go for {@code most} files and {@code mostBytes} bytes to be kept, the oldest first. */
    static List<String> tooMany(List<Lying> files, int most, long mostBytes) {
        List<Lying> oldestFirst = new ArrayList<>(files);
        oldestFirst.sort(Comparator.comparing(Lying::name));
        long bytes = oldestFirst.stream().mapToLong(Lying::bytes).sum();
        int left = oldestFirst.size();
        List<String> gone = new ArrayList<>();
        for (Lying each : oldestFirst) {
            if (left <= most && bytes <= mostBytes) {
                break;
            }
            gone.add(each.name());
            bytes -= each.bytes();
            left--;
        }
        return gone;
    }

    /** Makes room before a new file is begun. Only files with our own ending are ever touched. */
    static void makeRoom(Path folder, int most, long mostBytes) throws IOException {
        List<Lying> files = new ArrayList<>();
        try (Stream<Path> lying = Files.list(folder)) {
            for (Path each : (Iterable<Path>) lying::iterator) {
                if (each.getFileName().toString().endsWith(ENDING)) {
                    files.add(new Lying(each.getFileName().toString(), Files.size(each)));
                }
            }
        }
        for (String name : tooMany(files, most, mostBytes)) {
            Files.deleteIfExists(folder.resolve(name));
        }
    }
}
