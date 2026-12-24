package com.ascension.journal.internal;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.LoggerContext;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.LoggerConfig;
import org.apache.logging.log4j.core.config.Property;

/**
 * Listens to the server's log for warnings and errors, from every mod. It reads what is logged anyway; the log itself is left as
 * it is.
 *
 * <p>Runs on whichever thread logs, so it does little: the {@link ErrorBook} says whether a complaint is new, and only then is a
 * stack put into words.
 */
final class LogCatcher extends AbstractAppender {

    private static final String NAME = "AscensionJournal";
    private static final int DEEPEST = 60;
    private static final int CAUSES = 5;

    private final ErrorBook book;
    /** Takes a new complaint; the second value is whether it should reach the disk at once. */
    private final BiConsumer<Map<String, Object>, Boolean> tell;

    LogCatcher(ErrorBook book, BiConsumer<Map<String, Object>, Boolean> tell) {
        super(NAME, null, null, true, Property.EMPTY_ARRAY);
        this.book = book;
        this.tell = tell;
    }

    void listen() {
        start();
        LoggerContext context = (LoggerContext) LogManager.getContext(false);
        LoggerConfig root = context.getConfiguration().getRootLogger();
        root.addAppender(this, Level.WARN, null);
        context.updateLoggers();
    }

    void stopListening() {
        LoggerContext context = (LoggerContext) LogManager.getContext(false);
        context.getConfiguration().getRootLogger().removeAppender(NAME);
        context.updateLoggers();
        stop();
    }

    @Override
    public void append(LogEvent event) {
        try {
            Throwable failure = event.getThrown();
            StackTraceElement[] stack = failure == null ? null : failure.getStackTrace();
            String logger = event.getLoggerName();
            String level = event.getLevel().name();
            String message = Scrub.text(event.getMessage().getFormattedMessage());
            String key = ErrorBook.key(level, logger, event.getMessage().getFormat(), failure == null ? null : failure.getClass().getName(),
                    stack == null || stack.length == 0 ? null : stack[0]);
            int id = book.see(key, message);
            if (id == 0) {
                return;
            }
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", id);
            map.put("level", level);
            map.put("by", logger);
            map.put("thread", event.getThreadName());
            map.put("says", message);
            if (failure != null) {
                map.put("stack", words(failure));
            }
            tell.accept(map, event.getLevel().isMoreSpecificThan(Level.ERROR));
        } catch (RuntimeException | LinkageError ignored) {
            // A log line that cannot be read must not become a failure of whoever logged it, and saying so would log again.
        }
    }

    /** The failure and what caused it, line by line. */
    static List<String> words(Throwable failure) {
        List<String> lines = new ArrayList<>();
        Throwable each = failure;
        for (int depth = 0; each != null && depth < CAUSES; depth++) {
            String said = each.getMessage();
            lines.add((depth == 0 ? "" : "caused by ") + each.getClass().getName() + (said == null ? "" : ": " + Scrub.text(said)));
            StackTraceElement[] frames = each.getStackTrace();
            for (int i = 0; i < Math.min(frames.length, DEEPEST); i++) {
                lines.add(" " + StackReading.frame(frames[i]));
            }
            if (frames.length > DEEPEST) {
                lines.add(" ... " + (frames.length - DEEPEST) + " more");
            }
            each = each.getCause() == each ? null : each.getCause();
        }
        return lines;
    }
}
