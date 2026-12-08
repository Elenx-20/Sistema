package com.mycompany.tiendaropa;

import java.io.IOException;
import java.net.URL;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ResourceBundle;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.fxml.Initializable;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.stage.Stage;

public class AlmacenController implements Initializable {

    @FXML private TableView<Producto> tabProductos;
    @FXML private TableColumn<Producto, String> colSku;
    @FXML private TableColumn<Producto, String> colPrenda;
    @FXML private TableColumn<Producto, Double> colPrecio;
    @FXML private TableColumn<Producto, Integer> colStock;

    @FXML private TextField txtSku;
    @FXML private TextField txtPrenda;
    @FXML private TextField txtPrecio;
    @FXML private TextField txtStock;
    @FXML private Label lblEstado;

    private ObservableList<Producto> listaProductos;

    @Override
    public void initialize(URL url, ResourceBundle rb) {
        colSku.setCellValueFactory(new PropertyValueFactory<>("sku"));
        colPrenda.setCellValueFactory(new PropertyValueFactory<>("prenda"));
        colPrecio.setCellValueFactory(new PropertyValueFactory<>("precio"));
        colStock.setCellValueFactory(new PropertyValueFactory<>("stock"));

        listaProductos = FXCollections.observableArrayList();
        tabProductos.setItems(listaProductos);

        tabProductos.getSelectionModel().selectedItemProperty().addListener((obs, anterior, sel) -> {
            if (sel != null) {
                txtSku.setText(sel.getSku());
                txtPrenda.setText(sel.getPrenda());
                txtPrecio.setText(String.valueOf(sel.getPrecio()));
                txtStock.setText(String.valueOf(sel.getStock()));
            }
        });

        cargarProductos();
        String usuario = SesionUsuario.getUsuarioActual() != null ? SesionUsuario.getUsuarioActual() : "almacen1";
        lblEstado.setText("Usuario: " + usuario + " (Almacen) | Listo para gestionar stock");
    }

    private void cargarProductos() {
        listaProductos.clear();
        String sql = "SELECT sku, prenda, precio, stock FROM productos ORDER BY sku";
        try (Connection conn = ConexionBD.conectar();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            while (rs.next()) {
                listaProductos.add(new Producto(
                        rs.getString("sku"),
                        rs.getString("prenda"),
                        rs.getDouble("precio"),
                        rs.getInt("stock")
                ));
            }
        } catch (SQLException e) {
            lblEstado.setText("Error al cargar inventario: " + e.getMessage());
        }
    }

    @FXML
    private void btnGuardar() {
        String sku = txtSku.getText().trim().toUpperCase();
        String prenda = txtPrenda.getText().trim();

        if (sku.isEmpty() || prenda.isEmpty()) {
            new Alert(Alert.AlertType.WARNING, "Ingresa el SKU y el nombre/talla de la prenda.").showAndWait();
            return;
        }

        double precio;
        int stock;
        try {
            precio = Double.parseDouble(txtPrecio.getText().trim());
            stock = Integer.parseInt(txtStock.getText().trim());
            if (precio < 0 || stock < 0) {
                throw new NumberFormatException();
            }
        } catch (NumberFormatException e) {
            new Alert(Alert.AlertType.WARNING, "Precio y Stock deben ser números válidos (0 o mayor).").showAndWait();
            return;
        }

        String sql = "INSERT OR REPLACE INTO productos (sku, prenda, precio, stock) VALUES (?, ?, ?, ?)";
        try (Connection conn = ConexionBD.conectar();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, sku);
            ps.setString(2, prenda);
            ps.setDouble(3, precio);
            ps.setInt(4, stock);
            ps.executeUpdate();

            cargarProductos();
            btnLimpiar();
            lblEstado.setText("Inventario actualizado para SKU: " + sku);
        } catch (SQLException e) {
            lblEstado.setText("Error al guardar prenda: " + e.getMessage());
        }
    }

    @FXML
    private void btnLimpiar() {
        txtSku.clear();
        txtPrenda.clear();
        txtPrecio.clear();
        txtStock.clear();
        tabProductos.getSelectionModel().clearSelection();
    }

    @FXML
    private void btnCerrarSesion() {
        try {
            SesionUsuario.cerrar();
            FXMLLoader loader = new FXMLLoader(getClass().getResource("login.fxml"));
            Scene escenaLogin = new Scene(loader.load(), 380, 340);

            Stage ventanaActual = (Stage) lblEstado.getScene().getWindow();
            ventanaActual.setTitle("Changarrito - Inicio de Sesión");
            ventanaActual.setScene(escenaLogin);
            ventanaActual.centerOnScreen();
            ventanaActual.show();
        } catch (IOException e) {
            lblEstado.setText("No se pudo cerrar sesión: " + e.getMessage());
        }
    }
}
