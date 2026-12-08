package com.mycompany.tiendaropa;

import java.io.IOException;
import java.net.URL;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class App extends Application {

    private static Scene scene;

    @Override
    public void start(Stage stage) throws IOException {
        scene = new Scene(loadFXML("login"), 380, 340);
        aplicarEstilos(scene);
        stage.setTitle("Tienda de Ropa POS - Inicio de Sesión");
        stage.setScene(scene);
        stage.centerOnScreen();
        stage.show();
    }

    static void setRoot(String fxml) throws IOException {
        scene.setRoot(loadFXML(fxml));
    }

    private static javafx.scene.Parent loadFXML(String fxml) throws IOException {
        FXMLLoader fxmlLoader = new FXMLLoader(App.class.getResource(fxml + ".fxml"));
        return fxmlLoader.load();
    }

    private void aplicarEstilos(Scene targetScene) {
        if (targetScene == null) {
            return;
        }
        URL css = App.class.getResource("estilos.css");
        if (css == null) {
            css = App.class.getResource("/com/mycompany/tiendaropa/estilos.css");
        }
        if (css != null) {
            String externa = css.toExternalForm();
            if (!targetScene.getStylesheets().contains(externa)) {
                targetScene.getStylesheets().add(externa);
            }
        }
    }

    public static void main(String[] args) {
        launch();
    }
}
