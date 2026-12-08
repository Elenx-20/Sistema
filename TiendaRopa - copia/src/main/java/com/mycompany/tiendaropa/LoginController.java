package com.mycompany.tiendaropa;

import java.io.IOException;
import java.net.URL;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.stage.Stage;

public class LoginController {

    @FXML private TextField txtUsuario;
    @FXML private PasswordField txtNip;
    @FXML private Label lblMensaje;

    @FXML
    private void iniciarSesion() {
        String usuario = txtUsuario.getText().trim();
        String nip = txtNip.getText().trim();

        if (usuario.isEmpty() || nip.isEmpty()) {
            lblMensaje.setText("Escribe tu usuario y tu NIP.");
            return;
        }

        if (!nip.matches("\\d{4,6}")) {
            lblMensaje.setText("El NIP debe tener de 4 a 6 números.");
            return;
        }

        String sql = "SELECT usuario, rol FROM usuarios WHERE usuario = ? AND nip = ?";

        try (Connection conn = ConexionBD.conectar();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, usuario);
            ps.setString(2, nip);

            ResultSet rs = ps.executeQuery();

            if (rs.next()) {
                String usuarioLogueado = rs.getString("usuario");
                String rolLogueado = rs.getString("rol");

                SesionUsuario.iniciar(usuarioLogueado, rolLogueado);
                abrirPantallaPorRol(usuarioLogueado, rolLogueado);
            } else {
                lblMensaje.setText("Usuario o NIP incorrectos.");
                txtNip.clear();
            }

        } catch (SQLException e) {
            lblMensaje.setText("Error al consultar la BD: " + e.getMessage());
        } catch (IOException e) {
            Throwable causa = (e.getCause() != null) ? e.getCause() : e;
            lblMensaje.setText("Error: " + causa.getClass().getSimpleName() + " - " + causa.getMessage());
            e.printStackTrace();
        }
    }

    private void abrirPantallaPorRol(String usuarioLogueado, String rolLogueado) throws IOException {
        String fxmlDestino;
        String tituloVentana;

        if ("Almacen".equalsIgnoreCase(rolLogueado)) {
            fxmlDestino = "almacen.fxml";
            tituloVentana = "Almacén e Inventario - Usuario: " + usuarioLogueado;
        } else {
            fxmlDestino = "primary.fxml";
            tituloVentana = "Punto de Venta (" + rolLogueado + "): " + usuarioLogueado;
        }

        URL urlFxml = getClass().getResource(fxmlDestino);
        if (urlFxml == null) {
            throw new IOException("No se encontró " + fxmlDestino + " en el paquete");
        }

        FXMLLoader loader = new FXMLLoader(urlFxml);
        Parent root = loader.load();

        Stage stage = (Stage) txtUsuario.getScene().getWindow();
        stage.setTitle(tituloVentana);
        stage.setScene(new Scene(root));
        stage.centerOnScreen();
        stage.show();
    }
}
