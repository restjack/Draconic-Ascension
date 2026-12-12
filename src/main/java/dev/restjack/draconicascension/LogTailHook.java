package dev.restjack.draconicascension;

import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.LoggerContext;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Configuration;
import org.apache.logging.log4j.core.config.Property;

/**
 * Feeds {@link LogTail} (#453): a small log4j appender on the root logger that keeps only DA's WARN and ERROR lines.
 * Its own class so the plain ring buffer loads without log4j-core (unit tests).
 */
public final class LogTailHook {
    private LogTailHook() {}

    private static boolean installed;

    /** Hooks the appender in once. If log4j isn't the backend, the report just has no warnings. */
    static synchronized void install() {
        if (installed) return;
        installed = true;
        try {
            if (!(LogManager.getContext(false) instanceof LoggerContext ctx)) return;
            AbstractAppender app = new AbstractAppender("DraconicAscensionReport", null, null, true, Property.EMPTY_ARRAY) {
                @Override
                public void append(LogEvent e) {
                    if (!LogTail.ours(e.getLoggerName()) || !e.getLevel().isMoreSpecificThan(Level.WARN)) return;
                    String msg = e.getMessage() == null ? "" : e.getMessage().getFormattedMessage();
                    if (e.getThrown() != null) msg += " (" + e.getThrown() + ")";
                    LogTail.add("[" + e.getLevel().name() + "] " + msg);
                }
            };
            app.start();
            Configuration cfg = ctx.getConfiguration();
            cfg.addAppender(app);
            cfg.getRootLogger().addAppender(app, Level.WARN, null);
            ctx.updateLoggers();
        } catch (RuntimeException | LinkageError e) {
            DraconicAscension.LOG.info("No log tail for /da report: {}", e.toString());
        }
    }
}
