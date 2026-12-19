package gh.floodact.ghana;

import gh.floodact.ghana.core.AppContext;
import gh.floodact.ghana.ui.MainShell;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;

public final class FloodActApplication extends Application {
    private AppContext context;

    @Override public void start(Stage stage) {
        try {
            context = AppContext.create();
            MainShell shell = new MainShell(context);
            Scene scene = new Scene(shell, 1480, 920);
            var stylesheet = getClass().getResource("/styles/app.css");
            if (stylesheet != null) scene.getStylesheets().add(stylesheet.toExternalForm());
            stage.setTitle("FloodAct Ghana | Flood Intelligence & Early Warning Workspace");
            stage.setMinWidth(1120);
            stage.setMinHeight(720);
            stage.setScene(scene);
            stage.show();
        } catch (Exception ex) {
            ex.printStackTrace();
            javafx.scene.control.Alert alert = new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.ERROR);
            alert.setTitle("FloodAct Ghana could not start");
            alert.setHeaderText("Local workspace initialisation failed");
            alert.setContentText(ex.getMessage() == null ? ex.toString() : ex.getMessage());
            alert.showAndWait();
            if (context != null) context.close();
            javafx.application.Platform.exit();
        }
    }

    @Override public void stop() { if (context != null) context.close(); }
    public static void main(String[] args) { launch(args); }
}
