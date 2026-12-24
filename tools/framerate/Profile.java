import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import jdk.jfr.consumer.RecordedEvent;
import jdk.jfr.consumer.RecordedFrame;
import jdk.jfr.consumer.RecordingFile;

/**
 * Whose code the game's drawing thread is in, from a Java Flight Recorder file:
 * {@code java tools/framerate/Profile.java recording.jfr [thread=NAME] [of=PACKAGE] [log=GAME.LOG seconds=N]}.
 *
 * <p>Two tables. "In" counts a sample for every mod that appears anywhere on the stack, so a mod is charged for the Minecraft and driver
 * code it calls; the rows add up to more than 100%. "At the top" counts only the code running at that moment. A method a mod mixed into
 * Minecraft carries the mod's id in its name and is charged to that mod. {@code of} lists the methods of one package or mod. {@code log}
 * splits the recording by the scenes FramerateCheck wrote down, each {@code seconds} long.
 */
public class Profile {

    private static final Pattern MIXED_IN = Pattern.compile("^(?:handler|redirect|wrapOperation|modify\\w*|wrapWithCondition|localvar|constant|args)\\$[a-z0-9]+\\$([a-z0-9_]+)\\$.*");
    private static final Pattern SCENE = Pattern.compile("^\\[(\\d\\d:\\d\\d:\\d\\d)\\].*\\[framerate\\] SCENE (\\w+):.*");

    private record Scene(String name, LocalTime from, LocalTime to) {
    }

    private static final class Table {
        final Map<String, Integer> in = new HashMap<>();
        final Map<String, Integer> top = new HashMap<>();
        final Map<String, Integer> methods = new HashMap<>();
        int samples;
    }

    public static void main(String[] args) throws Exception {
        Map<String, String> options = new HashMap<>();
        for (int i = 1; i < args.length; i++) {
            options.put(args[i].substring(0, args[i].indexOf('=')), args[i].substring(args[i].indexOf('=') + 1));
        }
        String thread = options.getOrDefault("thread", "Render thread");
        String detail = options.get("of");
        List<Scene> scenes = new ArrayList<>();
        if (options.containsKey("log")) {
            long seconds = Long.parseLong(options.get("seconds"));
            for (String line : new String(Files.readAllBytes(Path.of(options.get("log"))), StandardCharsets.ISO_8859_1).split("\\R")) {
                Matcher m = SCENE.matcher(line);
                if (m.matches()) {
                    LocalTime end = LocalTime.parse(m.group(1));
                    scenes.add(new Scene(m.group(2), end.minusSeconds(seconds), end));
                }
            }
        }
        Map<String, Table> tables = new LinkedHashMap<>();
        try (RecordingFile file = new RecordingFile(Path.of(args[0]))) {
            while (file.hasMoreEvents()) {
                RecordedEvent event = file.readEvent();
                String type = event.getEventType().getName();
                if (!type.equals("jdk.ExecutionSample") && !type.equals("jdk.NativeMethodSample") || event.getStackTrace() == null) {
                    continue;
                }
                var sampled = event.getThread("sampledThread");
                if (sampled == null || !thread.equals(sampled.getJavaName())) {
                    continue;
                }
                LocalTime at = LocalTime.ofInstant(event.getStartTime(), ZoneId.systemDefault());
                String scene = scenes.isEmpty() ? "everything"
                        : scenes.stream().filter(s -> !at.isBefore(s.from()) && at.isBefore(s.to())).map(Scene::name).findFirst().orElse(null);
                if (scene != null) {
                    count(tables.computeIfAbsent(scene, k -> new Table()), event.getStackTrace().getFrames(), detail);
                }
            }
        }
        tables.forEach((name, table) -> {
            System.out.println("== " + name + ": " + table.samples + " samples of " + thread);
            print("in", table.in, table.samples, tables.size() > 1 ? 22 : 45);
            print("at the top", table.top, table.samples, tables.size() > 1 ? 8 : 25);
            if (detail != null) {
                print("methods of " + detail, table.methods, table.samples, 45);
            }
        });
    }

    private static void count(Table table, List<RecordedFrame> frames, String detail) {
        table.samples++;
        Set<String> owners = new HashSet<>();
        Set<String> seen = new TreeSet<>();
        for (int i = 0; i < frames.size(); i++) {
            String owner = owner(frames.get(i));
            owners.add(owner);
            if (i == 0) {
                table.top.merge(owner, 1, Integer::sum);
            }
            String name = frames.get(i).getMethod().getType().getName() + "." + frames.get(i).getMethod().getName();
            if (detail != null && (name.startsWith(detail) || owner.equals(detail))) {
                seen.add(name);
            }
        }
        owners.forEach(owner -> table.in.merge(owner, 1, Integer::sum));
        seen.forEach(name -> table.methods.merge(name, 1, Integer::sum));
    }

    private static void print(String title, Map<String, Integer> table, int samples, int most) {
        System.out.println("-- " + title);
        table.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(most)
                .forEach(e -> System.out.printf("%6.1f%%  %s%n", 100.0 * e.getValue() / samples, e.getKey()));
    }

    private static String owner(RecordedFrame frame) {
        Matcher mixedIn = MIXED_IN.matcher(frame.getMethod().getName());
        if (mixedIn.matches()) {
            return "mixed in by " + mixedIn.group(1);
        }
        String[] parts = frame.getMethod().getType().getName().split("\\.");
        int keep = parts[0].equals("java") || parts[0].equals("jdk") || parts[0].equals("sun") ? 1 : 3;
        return String.join(".", List.of(parts).subList(0, Math.min(keep, Math.max(1, parts.length - 1))));
    }
}
