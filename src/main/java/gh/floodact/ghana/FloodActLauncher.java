package gh.floodact.ghana;

import javafx.application.Application;

/**
 * Plain Java entry point for the non-modular JavaFX application.
 *
 * <p>The OpenJFX Maven plugin's CLASSPATH runtime mode rejects a configured
 * main class that extends {@link Application}. Keep the JavaFX lifecycle in
 * {@link FloodActApplication} and use this small launcher as the process entry
 * point. This also avoids the JDK 27 {@code jdk.jsobject} module-path issue
 * encountered when the plugin is forced onto MODULEPATH.</p>
 */
public final class FloodActLauncher {
    private FloodActLauncher() {
        // Utility entry point; do not instantiate.
    }

    public static void main(String[] args) {
        Application.launch(FloodActApplication.class, args);
    }
}