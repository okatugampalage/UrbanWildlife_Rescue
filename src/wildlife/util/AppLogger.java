package wildlife.util;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.FileHandler;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.logging.SimpleFormatter;

/**
 * Configures java.util.logging once so that every class writes to
 * {@code logs/rescue-system.log}. If the file cannot be opened the logs fall
 * back to the console instead of stopping the application.
 */
public final class AppLogger {

    private static Logger root;

    private AppLogger() {
    }

    /**
     * @param type the class that wants a logger
     * @return a logger that belongs to the application's logger hierarchy
     */
    public static synchronized Logger get(Class<?> type) {
        if (root == null) {
            configure();
        }
        return Logger.getLogger(type.getName());
    }

    private static void configure() {
        System.setProperty("java.util.logging.SimpleFormatter.format",
                "%1$tF %1$tT [%4$s] %3$s - %5$s%6$s%n");
        root = Logger.getLogger("wildlife");
        root.setLevel(Level.INFO);
        try {
            Files.createDirectories(Path.of("logs"));
            FileHandler handler = new FileHandler("logs/rescue-system.log", true);
            handler.setFormatter(new SimpleFormatter());
            root.addHandler(handler);
            root.setUseParentHandlers(false);
        } catch (IOException | SecurityException e) {
            root.setUseParentHandlers(true);
            root.warning("File logging disabled: " + e.getMessage());
        }
    }
}
