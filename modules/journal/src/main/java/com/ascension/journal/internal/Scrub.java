package com.ascension.journal.internal;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Takes out of a text what a journal must not hold: addresses, uuids, tokens, the name of the computer's user in a path, and what
 * a player typed. Log lines are other mods' words, so this has to be done to every one of them.
 *
 * <p>Meant to take out too much rather than too little.
 */
public final class Scrub {

    private static final int LONGEST = 4000;

    private static final Pattern UUID = Pattern.compile("\\b[0-9a-fA-F]{8}-(?:[0-9a-fA-F]{4}-){3}[0-9a-fA-F]{12}\\b");
    private static final Pattern IPV4 = Pattern.compile("(?<![\\w.])(?:[\\w-]+(?:\\.[\\w-]+)*)?/?\\b(?:\\d{1,3}\\.){3}\\d{1,3}(?::\\d{1,5})?(?![\\w.]\\d)");
    /** Three groups at least, so that a time of day or a block's coordinates stay. */
    private static final Pattern IPV6 = Pattern.compile("(?<![\\w:])\\[?(?:(?:[0-9a-fA-F]{1,4}:){3,7}[0-9a-fA-F]{1,4}|(?:[0-9a-fA-F]{1,4}:){1,7}:(?:[0-9a-fA-F]{1,4}(?::[0-9a-fA-F]{1,4})*)?|::(?:[0-9a-fA-F]{1,4}:)*[0-9a-fA-F]{1,4})(?:%\\w+)?\\]?(?::\\d{1,5})?(?![\\w:])");
    private static final Pattern SECRET = Pattern.compile("(?i)\\b((?:access|refresh|auth|session|api|client)?[ _-]?(?:token|secret|password|passwd|pwd|key|bearer|authorization))(\\s*[=:]\\s*|\\s+bearer\\s+)(?:bearer\\s+)?[\"']?[^\\s\"',;)}\\]]{6,}");
    /** Anything as long as a signed token and without a word in it. */
    private static final Pattern BLOB = Pattern.compile("\\b(?=[A-Za-z0-9_+/=-]*\\d)(?=[A-Za-z0-9_+/=-]*[A-Za-z])[A-Za-z0-9_+=-]{32,}(?:\\.[A-Za-z0-9_+=-]+)*\\b");
    private static final Pattern HOME = Pattern.compile("(?i)((?:[a-z]:)?[\\\\/](?:users|home)[\\\\/])[^\\\\/\\s:\"']+");
    private static final Pattern MAIL = Pattern.compile("\\b[\\w.+-]+@[\\w-]+(?:\\.[\\w-]+)+\\b");
    /** What a player typed: a command keeps its name and loses what followed. */
    private static final Pattern COMMAND = Pattern.compile("(?i)(command[^/\\n]{0,40}/)(\\S+)[^\\n]*");
    private static final Pattern CHAT = Pattern.compile("(?i)(chat[^\\n]{0,40}?[:\"'<])[^\\n]*");

    private Scrub() {
    }

    public static String text(String text) {
        String clean = text.length() > LONGEST ? text.substring(0, LONGEST) + "..." : text;
        clean = COMMAND.matcher(clean).replaceAll("$1$2 ...");
        clean = CHAT.matcher(clean).replaceAll("$1...");
        clean = SECRET.matcher(clean).replaceAll(found -> Matcher.quoteReplacement(found.group(1) + "=[secret]"));
        clean = UUID.matcher(clean).replaceAll("[uuid]");
        clean = MAIL.matcher(clean).replaceAll("[mail]");
        clean = IPV4.matcher(clean).replaceAll("[address]");
        clean = IPV6.matcher(clean).replaceAll("[address]");
        clean = HOME.matcher(clean).replaceAll("$1[user]");
        return BLOB.matcher(clean).replaceAll("[blob]");
    }
}
