package com.ascension.firstwindow;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import net.neoforged.fml.loading.FMLPaths;

/**
 * What one launch tells the next, in small files, because nothing else exists this early.
 *
 * <p>A crash inside a graphics driver kills the game with no error to catch. So a note is written before our window opens
 * and removed once it has drawn for a while. A launch that finds the note stands aside for NeoForge's window. After one
 * such crash ours is tried again; after two in a row it stays off until this jar changes or the note is deleted.
 */
final class Launches {
    private static final int TOO_MANY = 2;
    private static final Path NOTE = Path.of("local", "ascension", "first-window-opening.txt");
    private static final Path SETTINGS = Path.of("config", "ascension_startscreens-client.toml");

    private Launches() {
    }

    static Optional<String> reasonToStandAside() {
        Path game = FMLPaths.GAMEDIR.get();
        if (Rules.switchedOff(lines(game.resolve(SETTINGS)))) {
            return Optional.of("switched off by the player in " + SETTINGS);
        }
        Rules.Note note = Rules.read(lines(game.resolve(NOTE)), version());
        if (note.standAside()) {
            write(new Rules.Note(note.crashes(), true, note.version()).lines());
            return Optional.of("the last launch ended while it was opening (" + note.crashes() + " in a row; delete "
                    + NOTE + " to try again)");
        }
        return Optional.empty();
    }

    /** Called just before the window opens: until {@link #opened}, a sudden end counts as a crash of ours. */
    static void opening() {
        Rules.Note before = Rules.read(lines(FMLPaths.GAMEDIR.get().resolve(NOTE)), version());
        write(new Rules.Note(before.crashes() + 1, false, version()).lines());
    }

    static void opened() {
        try {
            Files.deleteIfExists(FMLPaths.GAMEDIR.get().resolve(NOTE));
        } catch (IOException ignored) {
            // The next launch then uses NeoForge's window once, which is harmless.
        }
    }

    static Path folder() {
        return FMLPaths.GAMEDIR.get().resolve(NOTE).getParent();
    }

    private static String version() {
        String version = Launches.class.getPackage().getImplementationVersion();
        return version == null ? "dev" : version;
    }

    private static List<String> lines(Path file) {
        try {
            return Files.isRegularFile(file) ? Files.readAllLines(file) : List.of();
        } catch (IOException | RuntimeException unreadable) {
            return List.of();
        }
    }

    private static void write(List<String> lines) {
        try {
            Path file = FMLPaths.GAMEDIR.get().resolve(NOTE);
            Files.createDirectories(file.getParent());
            Files.write(file, lines);
        } catch (IOException ignored) {
            // Without the note we lose only the guard against a driver crash, not the launch.
        }
    }

    /** The decisions, apart from the files, so they can be tested. */
    static final class Rules {
        private Rules() {
        }

        /**
         * @param crashes launches in a row that ended while our window was opening
         * @param stoodAside whether a launch has already stood aside for that crash
         */
        record Note(int crashes, boolean stoodAside, String version) {
            boolean standAside() {
                return crashes >= TOO_MANY || crashes > 0 && !stoodAside;
            }

            List<String> lines() {
                return List.of("crashes=" + crashes, "stoodAside=" + stoodAside, "version=" + version);
            }
        }

        static boolean switchedOff(List<String> settings) {
            return settings.stream().anyMatch(line -> line.strip().replace(" ", "").startsWith("ourScreens=false"));
        }

        /** A note from another version of this jar says nothing about this one. */
        static Note read(List<String> lines, String version) {
            int crashes = 0;
            boolean stoodAside = false;
            String of = "";
            for (String line : lines) {
                String[] pair = line.strip().split("=", 2);
                if (pair.length < 2) {
                    continue;
                }
                switch (pair[0]) {
                    case "crashes" -> crashes = pair[1].chars().allMatch(Character::isDigit) && !pair[1].isEmpty()
                            && pair[1].length() < 6 ? Integer.parseInt(pair[1]) : 0;
                    case "stoodAside" -> stoodAside = Boolean.parseBoolean(pair[1]);
                    case "version" -> of = pair[1];
                    default -> { }
                }
            }
            return of.equals(version) ? new Note(crashes, stoodAside, version) : new Note(0, false, version);
        }
    }
}
