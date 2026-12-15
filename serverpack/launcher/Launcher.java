import java.io.File;
import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/**
 * Starts a NeoForge server from a host whose panel can only run {@code java -jar <name>.jar} (PebbleHost, 2026-10-25: the panel looked for forge.jar and
 * closed). NeoForge for 1.20.2 and later has no jar to run: it starts from an argument file the installer wrote, which a plain {@code -jar} line cannot pass.
 * This jar, shipped in the server zip as forge.jar and server.jar, finds that file under libraries/net/neoforged/neoforge/ and runs
 * {@code java <the panel's -Xmx/-Xms/-D flags> @user_jvm_args.txt @<args file> nogui} in the same folder, with the console passed straight through, so the panel's
 * console and its Stop button still work.
 *
 * <p>Written for Java 8 on purpose (built with --release 8) so that a panel left on an old Java still starts it and gets a message saying what to change,
 * instead of an "unsupported class file version" line. It does not choose a collector: user_jvm_args.txt does (ZGC, the one the pack was tested with), so the
 * panel's own -XX flags are not forwarded; they would clash with it. Standard library only.
 */
public final class Launcher {

    private static final int MINIMUM_JAVA = 21;

    private Launcher() {
    }

    public static void main(String[] arguments) throws Exception {
        int java = javaFeature(System.getProperty("java.specification.version", "8"));
        if (java < MINIMUM_JAVA) {
            System.err.println("[Ascension launcher] This server runs on Java " + java + " but NeoForge for Minecraft 1.21.1 needs Java " + MINIMUM_JAVA
                    + " or newer. Change the server's Java version to " + MINIMUM_JAVA + " in the host's panel (or ask the host to), then start it again.");
            System.exit(1);
        }

        boolean windows = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("windows");
        File root = new File(System.getProperty("user.dir"));
        File argsFile = findArgsFile(root, windows ? "win_args.txt" : "unix_args.txt");
        if (argsFile == null) {
            System.err.println("[Ascension launcher] NeoForge is not installed in " + root + ": there is no libraries/net/neoforged/neoforge/<version>/"
                    + (windows ? "win_args.txt" : "unix_args.txt") + ". Upload the whole server zip (its libraries/ folder holds NeoForge) into this folder.");
            System.exit(1);
        }

        List<String> command = new ArrayList<String>();
        command.add(System.getProperty("java.home") + File.separator + "bin" + File.separator + (windows ? "java.exe" : "java"));
        List<String> forwarded = new ArrayList<String>();
        for (String flag : ManagementFactory.getRuntimeMXBean().getInputArguments()) {
            if (flag.startsWith("-Xmx") || flag.startsWith("-Xms") || flag.startsWith("-Xss") || flag.startsWith("-D")) {
                forwarded.add(flag);
            }
        }
        command.addAll(forwarded);
        if (new File(root, "user_jvm_args.txt").isFile()) {
            command.add("@user_jvm_args.txt");
        }
        String relative = root.toURI().relativize(argsFile.toURI()).getPath();
        command.add("@" + relative);
        List<String> rest = new ArrayList<String>(Arrays.asList(arguments));
        if (!rest.contains("nogui")) {
            rest.add("nogui");
        }
        command.addAll(rest);

        System.out.println("[Ascension launcher] Java " + java + ", starting NeoForge from " + relative + " with " + (forwarded.isEmpty() ? "no memory flag from the panel" : forwarded));
        ProcessBuilder builder = new ProcessBuilder(command);
        builder.directory(root);
        builder.inheritIO();
        final Process server = builder.start();
        Runtime.getRuntime().addShutdownHook(new Thread() {
            @Override
            public void run() {
                if (server.isAlive()) {
                    // The panel killed this launcher: ask the server to shut down (it saves the world) and give it time.
                    server.destroy();
                    try {
                        if (!server.waitFor(90, TimeUnit.SECONDS)) {
                            server.destroyForcibly();
                        }
                    } catch (InterruptedException e) {
                        server.destroyForcibly();
                    }
                }
            }
        });
        System.exit(server.waitFor());
    }

    /** "1.8" is Java 8, "17" is Java 17. */
    static int javaFeature(String specification) {
        String text = specification.startsWith("1.") ? specification.substring(2) : specification;
        int dot = text.indexOf('.');
        try {
            return Integer.parseInt(dot < 0 ? text : text.substring(0, dot));
        } catch (NumberFormatException e) {
            return 8;
        }
    }

    /** The args file of the newest NeoForge under libraries/net/neoforged/neoforge/, or null. */
    static File findArgsFile(File root, String name) {
        File[] versions = new File(root, "libraries/net/neoforged/neoforge").listFiles();
        if (versions == null) {
            return null;
        }
        List<File> candidates = new ArrayList<File>();
        for (File version : versions) {
            if (new File(version, name).isFile()) {
                candidates.add(version);
            }
        }
        if (candidates.isEmpty()) {
            return null;
        }
        Collections.sort(candidates, new java.util.Comparator<File>() {
            @Override
            public int compare(File a, File b) {
                return compareVersions(a.getName(), b.getName());
            }
        });
        return new File(candidates.get(candidates.size() - 1), name);
    }

    static int compareVersions(String a, String b) {
        String[] left = a.split("[.\\-]");
        String[] right = b.split("[.\\-]");
        for (int i = 0; i < Math.max(left.length, right.length); i++) {
            long x = i < left.length ? number(left[i]) : 0;
            long y = i < right.length ? number(right[i]) : 0;
            if (x != y) {
                return x < y ? -1 : 1;
            }
        }
        return 0;
    }

    private static long number(String part) {
        try {
            return Long.parseLong(part);
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
