package com.ascension.firstwindow;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.neoforged.fml.loading.progress.ProgressMeter;
import net.neoforged.fml.loading.progress.StartupNotificationManager;

/** How far loading is, from what FML reports and how long each part took last time ({@link Pace}). */
final class LoadingProgress {
    /** A real launch of the whole pack (2026-12-15), for the first launch on a computer. */
    private static final List<String> FIRST_LAUNCH = List.of("600 Discovering mod files", "2500 Found # mod candidates",
            "9000 Launching minecraft", "21000 window", "22500 Loading mods", "31000 overlay", "40000 total");

    private final Path file;
    private final long begin;
    private final Pace pace;
    private double shown;
    private long shownAt;

    LoadingProgress(Path folder, long begin) {
        this.file = folder.resolve("first-window-pace.txt");
        this.begin = begin;
        this.shownAt = begin;
        this.pace = Pace.read(lines(), FIRST_LAUNCH);
    }

    synchronized void sample(long now) {
        for (ProgressMeter meter : StartupNotificationManager.getCurrentProgress()) {
            pace.reached(meter.label().getText().replaceAll("[0-9]+", "#"), millis(now));
        }
    }

    synchronized void reached(String milestone, long now) {
        pace.reached(milestone, millis(now));
    }

    /** Never goes back, and glides over the small steps between a guess and the milestone that corrects it. */
    synchronized double at(long now) {
        double seconds = Math.max(0, (now - shownAt) / 1e9);
        shownAt = now;
        shown += Math.max(0, pace.at(millis(now)) - shown) * (1 - Math.exp(-seconds * 3));
        return shown;
    }

    synchronized void finished(long now) {
        try {
            Files.createDirectories(file.getParent());
            Files.write(file, pace.lines(millis(now)));
        } catch (IOException ignored) {
            // The next launch then uses the numbers before these.
        }
    }

    private long millis(long now) {
        return (now - begin) / 1_000_000;
    }

    private List<String> lines() {
        try {
            return Files.isRegularFile(file) ? Files.readAllLines(file) : List.of();
        } catch (IOException | RuntimeException unreadable) {
            return List.of();
        }
    }
}
