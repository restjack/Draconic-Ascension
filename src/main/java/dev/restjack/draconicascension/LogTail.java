package dev.restjack.draconicascension;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/**
 * The last {@link #SIZE} WARN and ERROR lines of DA's own loggers, kept in memory for {@code /da report} (#453).
 * {@link LogTailHook} feeds it from log4j; nothing is written anywhere. Plain Java, so unit tests use it. Lines are
 * stored raw and scrubbed when the report is made ({@link BugReport#scrub}), each cut to a short length here.
 */
public final class LogTail {
    private LogTail() {}

    public static final int SIZE = 10;
    private static final int KEEP = 400;
    private static final ArrayDeque<String> LINES = new ArrayDeque<>();

    /** Adds one line, dropping the oldest past {@link #SIZE}. */
    public static void add(String line) {
        String s = line.length() > KEEP ? line.substring(0, KEEP) : line;
        synchronized (LINES) {
            LINES.addLast(s);
            while (LINES.size() > SIZE) LINES.removeFirst();
        }
    }

    /** The kept lines, oldest first. */
    public static List<String> recent() {
        synchronized (LINES) {
            return new ArrayList<>(LINES);
        }
    }

    /** True for DA's loggers: the main "DraconicAscension" one and class loggers in DA's package. */
    public static boolean ours(String loggerName) {
        return loggerName != null && (loggerName.equals("DraconicAscension") || loggerName.startsWith("dev.restjack.draconicascension"));
    }
}
