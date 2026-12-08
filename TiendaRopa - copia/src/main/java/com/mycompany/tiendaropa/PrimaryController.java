package com.mycompany.tiendaropa;

import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.Image;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.Barcode128;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import java.awt.Desktop;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileWriter;
import java.io.IOException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Optional;
import java.util.ResourceBundle;
import java.util.function.BiConsumer;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.fxml.Initializable;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputDialog;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.TilePane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Modality;
import javafx.stage.Stage;

public class PrimaryController implements Initializable {

    @FXML private Button btnInventario;
    @FXML private TextField txtSku;
    @FXML private TextField txtCantidad;
    @FXML private TableView<ItemCarrito> tabCarrito;
    @FXML private TableColumn<ItemCarrito, String> colSku;
    @FXML private TableColumn<ItemCarrito, String> colPrenda;
    @FXML private TableColumn<ItemCarrito, Double> colPrecio;
    @FXML private TableColumn<ItemCarrito, Integer> colCant;
    @FXML private TableColumn<ItemCarrito, Double> colSubtotal;
    @FXML private Label lblTicket;
    @FXML private Label lblTotal;
    @FXML private TextField txtPago;
    @FXML private Label lblCambio;
    @FXML private CheckBox chkTicketPDF;
    @FXML private Label lblInfo;

    private ObservableList<ItemCarrito> listaCarrito;
    private final String URL_BD = "jdbc:sqlite:tienda_ropa.db";
    private double totalVenta = 0.0;
    private int numeroTicketActual = 1;

    @Override
    public void initialize(URL url, ResourceBundle rb) {
        colSku.setCellValueFactory(new PropertyValueFactory<>("sku"));
        colPrenda.setCellValueFactory(new PropertyValueFactory<>("prenda"));
        colPrecio.setCellValueFactory(new PropertyValueFactory<>("precio"));
        colCant.setCellValueFactory(new PropertyValueFactory<>("cantidad"));
        colSubtotal.setCellValueFactory(new PropertyValueFactory<>("subtotal"));

        listaCarrito = FXCollections.observableArrayList();
        tabCarrito.setItems(listaCarrito);

        inicializarBD();
        actualizarNumeroTicket();
        aplicarPermisosRol();
        actualizarBarraEstado("Listo para cobrar");
        configurarAtajosTeclado();

        txtSku.setOnAction(e -> btnAgregar());
        txtPago.textProperty().addListener((obs, viejo, nuevo) -> calcularCambioEnVivo());
    }

    private void configurarAtajosTeclado() {
        Platform.runLater(() -> {
            if (lblInfo != null && lblInfo.getScene() != null) {
                Scene escena = lblInfo.getScene();
                escena.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
                    switch (event.getCode()) {
                        case F2:
                            btnBuscarPrenda();
                            event.consume();
                            break;
                        case F3:
                            btnInventario();
                            event.consume();
                            break;
                        case F4:
                            btnCorteCaja();
                            event.consume();
                            break;
                        default:
                            break;
                    }
                });
            }
        });
    }

    private void aplicarEstilos(Scene scene) {
        if (scene == null) {
            return;
        }
        URL css = getClass().getResource("estilos.css");
        if (css == null) {
            css = getClass().getResource("/com/mycompany/tiendaropa/estilos.css");
        }
        if (css != null) {
            String externa = css.toExternalForm();
            if (!scene.getStylesheets().contains(externa)) {
                scene.getStylesheets().add(externa);
            }
        }
    }

    private boolean esRolAdmin() {
        try {
            return SesionUsuario.esAdmin();
        } catch (Throwable ignored) {
            String rol = SesionUsuario.getRolActual();
            return rol != null && rol.equalsIgnoreCase("Admin");
        }
    }

    private void aplicarPermisosRol() {
        boolean admin = esRolAdmin();
        if (btnInventario != null) {
            btnInventario.setDisable(!admin);
            btnInventario.setOpacity(admin ? 1.0 : 0.45);
        }
        if (!admin && chkTicketPDF != null) {
            chkTicketPDF.setSelected(true);
        }
    }

    private Connection conectar() throws SQLException {
        return DriverManager.getConnection(URL_BD);
    }

    private void inicializarBD() {
        String sqlProductos = "CREATE TABLE IF NOT EXISTS productos ("
                + "sku TEXT PRIMARY KEY, "
                + "prenda TEXT NOT NULL, "
                + "precio REAL NOT NULL, "
                + "stock INTEGER NOT NULL, "
                + "imagen TEXT, "
                + "genero TEXT DEFAULT 'Unisex', "
                + "color TEXT DEFAULT 'Multicolor')";

        String sqlVentas = "CREATE TABLE IF NOT EXISTS ventas ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "fecha TEXT NOT NULL, "
                + "total REAL NOT NULL)";

        String[] catalogoDefault = {
            "INSERT OR IGNORE INTO productos (sku, prenda, precio, stock, imagen, genero, color) VALUES ('P-101', 'Playera Básica Negra (M)', 250.0, 20, '/com/mycompany/tiendaropa/img/p-101.png', 'Hombre', 'Negro')",
            "INSERT OR IGNORE INTO productos (sku, prenda, precio, stock, imagen, genero, color) VALUES ('P-102', 'Playera Básica Blanca (L)', 250.0, 18, '/com/mycompany/tiendaropa/img/p-102.png', 'Unisex', 'Blanco')",
            "INSERT OR IGNORE INTO productos (sku, prenda, precio, stock, imagen, genero, color) VALUES ('P-103', 'Playera Estampada Urbana (S)', 320.0, 12, '/com/mycompany/tiendaropa/img/p-103.png', 'Unisex', 'Multicolor')",
            "INSERT OR IGNORE INTO productos (sku, prenda, precio, stock, imagen, genero, color) VALUES ('P-104', 'Playera Oversize Oliva (XL)', 340.0, 15, '/com/mycompany/tiendaropa/img/p-104.png', 'Hombre', 'Oliva')",
            "INSERT OR IGNORE INTO productos (sku, prenda, precio, stock, imagen, genero, color) VALUES ('P-105', 'Playera Básica CH', 240.0, 16, '/com/mycompany/tiendaropa/img/p-105.png', 'Hombre', 'Negro')",
            "INSERT OR IGNORE INTO productos (sku, prenda, precio, stock, imagen, genero, color) VALUES ('P-106', 'Playera Básica MD', 250.0, 18, '/com/mycompany/tiendaropa/img/p-106.png', 'Unisex', 'Blanco')",
            "INSERT OR IGNORE INTO productos (sku, prenda, precio, stock, imagen, genero, color) VALUES ('P-107', 'Playera Básica Grande', 260.0, 15, '/com/mycompany/tiendaropa/img/p-107.png', 'Mujer', 'Gris')",
            "INSERT OR IGNORE INTO productos (sku, prenda, precio, stock, imagen, genero, color) VALUES ('J-201', 'Jeans Mezclilla Recto (32)', 650.0, 15, '/com/mycompany/tiendaropa/img/j-201.png', 'Hombre', 'Azul Mezclilla')",
            "INSERT OR IGNORE INTO productos (sku, prenda, precio, stock, imagen, genero, color) VALUES ('J-202', 'Jeans Skinny Negro (30)', 680.0, 10, '/com/mycompany/tiendaropa/img/j-202.png', 'Mujer', 'Negro')",
            "INSERT OR IGNORE INTO productos (sku, prenda, precio, stock, imagen, genero, color) VALUES ('J-203', 'Pantalón Cargo Beige (32)', 720.0, 12, '/com/mycompany/tiendaropa/img/j-203.png', 'Unisex', 'Beige')",
            "INSERT OR IGNORE INTO productos (sku, prenda, precio, stock, imagen, genero, color) VALUES ('J-204', 'Pantalón Básico CH', 580.0, 14, '/com/mycompany/tiendaropa/img/j-204.png', 'Hombre', 'Negro')",
            "INSERT OR IGNORE INTO productos (sku, prenda, precio, stock, imagen, genero, color) VALUES ('J-205', 'Pantalón Básico MD', 600.0, 16, '/com/mycompany/tiendaropa/img/j-205.png', 'Mujer', 'Beige')",
            "INSERT OR IGNORE INTO productos (sku, prenda, precio, stock, imagen, genero, color) VALUES ('J-206', 'Pantalón Básico Grande', 620.0, 12, '/com/mycompany/tiendaropa/img/j-206.png', 'Unisex', 'Azul Marino')",
            "INSERT OR IGNORE INTO productos (sku, prenda, precio, stock, imagen, genero, color) VALUES ('S-301', 'Sudadera Hoodie Gris (L)', 590.0, 14, '/com/mycompany/tiendaropa/img/s-301.png', 'Unisex', 'Gris')",
            "INSERT OR IGNORE INTO productos (sku, prenda, precio, stock, imagen, genero, color) VALUES ('S-302', 'Sudadera Cerrada Roja (M)', 550.0, 9, '/com/mycompany/tiendaropa/img/s-302.png', 'Mujer', 'Rojo')",
            "INSERT OR IGNORE INTO productos (sku, prenda, precio, stock, imagen, genero, color) VALUES ('S-303', 'Suéter Tejido Marino (M)', 610.0, 11, '/com/mycompany/tiendaropa/img/s-303.png', 'Hombre', 'Azul Marino')",
            "INSERT OR IGNORE INTO productos (sku, prenda, precio, stock, imagen, genero, color) VALUES ('C-401', 'Chamarra Mezclilla (M)', 890.0, 7, '/com/mycompany/tiendaropa/img/c-401.png', 'Mujer', 'Azul Claro')",
            "INSERT OR IGNORE INTO productos (sku, prenda, precio, stock, imagen, genero, color) VALUES ('C-402', 'Chamarra Rompevientos Negra (XL)', 750.0, 11, '/com/mycompany/tiendaropa/img/c-402.png', 'Hombre', 'Negro')",
            "INSERT OR IGNORE INTO productos (sku, prenda, precio, stock, imagen, genero, color) VALUES ('V-501', 'Vestido Casual Floral (S)', 620.0, 8, '/com/mycompany/tiendaropa/img/v-501.png', 'Mujer', 'Floral')",
            "INSERT OR IGNORE INTO productos (sku, prenda, precio, stock, imagen, genero, color) VALUES ('G-601', 'Gorra Plana Negra (Unitalla)', 280.0, 25, '/com/mycompany/tiendaropa/img/g-601.png', 'Unisex', 'Negro')",
            "INSERT OR IGNORE INTO productos (sku, prenda, precio, stock, imagen, genero, color) VALUES ('C-602', 'Cinturón Piel Café (34)', 350.0, 16, '/com/mycompany/tiendaropa/img/c-602.png', 'Hombre', 'Café')"
        };

        String sqlLimpiarAntiguos = "DELETE FROM productos WHERE sku NOT IN ("
                + "'P-101','P-102','P-103','P-104','P-105','P-106','P-107',"
                + "'J-201','J-202','J-203','J-204','J-205','J-206',"
                + "'S-301','S-302','S-303',"
                + "'C-401','C-402','V-501','G-601','C-602')";

        try (Connection con = conectar(); Statement st = con.createStatement()) {
            st.execute(sqlProductos);
            try {
                st.execute("ALTER TABLE productos ADD COLUMN imagen TEXT");
            } catch (SQLException ignored) {
            }
            try {
                st.execute("ALTER TABLE productos ADD COLUMN genero TEXT DEFAULT 'Unisex'");
            } catch (SQLException ignored) {
            }
            try {
                st.execute("ALTER TABLE productos ADD COLUMN color TEXT DEFAULT 'Multicolor'");
            } catch (SQLException ignored) {
            }
            st.execute("UPDATE productos SET genero = 'Unisex' WHERE genero IS NULL OR TRIM(genero) = ''");
            st.execute("UPDATE productos SET color = 'Multicolor' WHERE color IS NULL OR TRIM(color) = ''");
            st.execute(sqlVentas);
            st.execute(sqlLimpiarAntiguos);
            for (String sqlInsert : catalogoDefault) {
                st.execute(sqlInsert);
            }
        } catch (SQLException e) {
            actualizarBarraEstado("Error BD: " + e.getMessage());
        }
    }

    private String guardarCopiaImagenProducto(File archivoOrigen, String sku) {
        if (archivoOrigen == null || !archivoOrigen.exists()) {
            return Producto.resolverRutaImagenPorSku(sku);
        }
        try {
            File carpetaImg = new File("imagenes_productos");
            if (!carpetaImg.exists()) {
                carpetaImg.mkdirs();
            }
            String nombre = archivoOrigen.getName();
            String ext = ".png";
            int punto = nombre.lastIndexOf('.');
            if (punto >= 0) {
                ext = nombre.substring(punto).toLowerCase();
            }
            String limpioSku = (sku == null || sku.isBlank())
                    ? "prod"
                    : sku.trim().toLowerCase().replaceAll("[^a-z0-9-_]", "_");
            File destino = new File(carpetaImg, limpioSku + ext);
            Files.copy(archivoOrigen.toPath(), destino.toPath(), StandardCopyOption.REPLACE_EXISTING);
            return destino.getPath();
        } catch (IOException ex) {
            return archivoOrigen.getAbsolutePath();
        }
    }

    private javafx.scene.image.Image cargarImagenSegura(String ruta, double ancho, double alto) {
        String candidata = (ruta == null || ruta.isBlank())
                ? "/com/mycompany/tiendaropa/img/default.png"
                : ruta.trim();

        try {
            if (candidata.startsWith("/")) {
                URL url = getClass().getResource(candidata);
                if (url != null) {
                    return new javafx.scene.image.Image(url.toExternalForm(), ancho, alto, true, true);
                }
            }

            File archivo = new File(candidata);
            if (archivo.exists() && archivo.isFile()) {
                return new javafx.scene.image.Image(archivo.toURI().toString(), ancho, alto, true, true);
            }

            URL urlDefault = getClass().getResource("/com/mycompany/tiendaropa/img/default.png");
            if (urlDefault != null) {
                return new javafx.scene.image.Image(urlDefault.toExternalForm(), ancho, alto, true, true);
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private void actualizarNumeroTicket() {
        String sql = "SELECT COALESCE(MAX(id), 0) + 1 AS siguiente FROM ventas";
        try (Connection con = conectar(); Statement st = con.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            if (rs.next()) {
                numeroTicketActual = rs.getInt("siguiente");
                lblTicket.setText(String.format("TICKET: #%04d", numeroTicketActual));
            }
        } catch (SQLException e) {
            lblTicket.setText("TICKET: #0001");
        }
    }

    private void actualizarBarraEstado(String estado) {
        String hoy = LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
        String usuario = (SesionUsuario.getUsuarioActual() != null && !SesionUsuario.getUsuarioActual().isBlank())
                ? SesionUsuario.getUsuarioActual()
                : "Mostrador";
        String rol = (SesionUsuario.getRolActual() != null && !SesionUsuario.getRolActual().isBlank())
                ? SesionUsuario.getRolActual()
                : "Mostrador";
        lblInfo.setText(usuario + " (" + rol + ") | " + hoy + " | " + estado);
    }

    // ================= CARRITO Y COBRO =================

    @FXML
    private void btnAgregar() {
        String sku = txtSku.getText().trim().toUpperCase();
        if (sku.isEmpty()) {
            actualizarBarraEstado("Escribe un SKU o usa F2: Buscar Prenda");
            return;
        }

        int cant;
        try {
            cant = Integer.parseInt(txtCantidad.getText().trim());
            if (cant <= 0) throw new NumberFormatException();
        } catch (NumberFormatException e) {
            actualizarBarraEstado("Cantidad inválida");
            return;
        }

        String sql = "SELECT prenda, precio, stock FROM productos WHERE sku = ?";
        try (Connection con = conectar(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, sku);
            ResultSet rs = ps.executeQuery();

            if (rs.next()) {
                String prenda = rs.getString("prenda");
                double precio = rs.getDouble("precio");
                int stock = rs.getInt("stock");

                for (ItemCarrito item : listaCarrito) {
                    if (item.getSku().equals(sku)) {
                        if (item.getCantidad() + cant > stock) {
                            actualizarBarraEstado("Stock insuficiente (Disponibles: " + stock + ")");
                            return;
                        }
                        item.setCantidad(item.getCantidad() + cant);
                        tabCarrito.refresh();
                        recalcularTotal();
                        limpiarEntradaSku();
                        actualizarBarraEstado("Cantidad actualizada en ticket");
                        return;
                    }
                }

                if (cant > stock) {
                    actualizarBarraEstado("Stock insuficiente (Disponibles: " + stock + ")");
                    return;
                }

                listaCarrito.add(new ItemCarrito(sku, prenda, precio, cant));
                recalcularTotal();
                limpiarEntradaSku();
                actualizarBarraEstado("Agregado: " + prenda);
            } else {
                actualizarBarraEstado("SKU '" + sku + "' no existe");
            }
        } catch (SQLException e) {
            actualizarBarraEstado("Error SQL: " + e.getMessage());
        }
    }

    private void limpiarEntradaSku() {
        txtSku.clear();
        txtCantidad.setText("1");
        txtSku.requestFocus();
    }

    private void recalcularTotal() {
        totalVenta = 0.0;
        for (ItemCarrito item : listaCarrito) {
            totalVenta += item.getSubtotal();
        }
        lblTotal.setText(String.format("$%.2f", totalVenta));
        calcularCambioEnVivo();
    }

    private void calcularCambioEnVivo() {
        try {
            double pago = Double.parseDouble(txtPago.getText().trim());
            double cambio = pago - totalVenta;
            lblCambio.setText(cambio >= 0 ? String.format("$%.2f", cambio) : "$0.00");
        } catch (NumberFormatException e) {
            lblCambio.setText("$0.00");
        }
    }

    @FXML
    private void btnSumarCantidad() {
        try {
            int actual = Integer.parseInt(txtCantidad.getText().trim());
            txtCantidad.setText(String.valueOf(actual + 1));
        } catch (NumberFormatException e) {
            txtCantidad.setText("1");
        }
    }

    @FXML
    private void btnEditar() {
        ItemCarrito sel = tabCarrito.getSelectionModel().getSelectedItem();
        if (sel == null) {
            actualizarBarraEstado("Selecciona una prenda del ticket para editar cantidad");
            return;
        }

        TextInputDialog dialog = new TextInputDialog(String.valueOf(sel.getCantidad()));
        dialog.setTitle("Editar Cantidad");
        dialog.setHeaderText("Prenda: " + sel.getPrenda());
        dialog.setContentText("Nueva cantidad:");

        Optional<String> res = dialog.showAndWait();
        res.ifPresent(valor -> {
            try {
                int nuevaCant = Integer.parseInt(valor.trim());
                if (nuevaCant <= 0) {
                    listaCarrito.remove(sel);
                } else {
                    sel.setCantidad(nuevaCant);
                    tabCarrito.refresh();
                }
                recalcularTotal();
                actualizarBarraEstado("Ticket actualizado");
            } catch (NumberFormatException e) {
                actualizarBarraEstado("Cantidad inválida");
            }
        });
    }

    @FXML
    private void btnEliminar() {
        ItemCarrito sel = tabCarrito.getSelectionModel().getSelectedItem();
        if (sel != null) {
            listaCarrito.remove(sel);
            recalcularTotal();
            actualizarBarraEstado("Prenda quitada del ticket");
        } else {
            actualizarBarraEstado("Selecciona una prenda para quitar");
        }
    }

    @FXML
    private void btnCobrar() {
        if (listaCarrito.isEmpty()) {
            actualizarBarraEstado("El ticket está vacío");
            return;
        }

        double pago;
        try {
            pago = Double.parseDouble(txtPago.getText().trim());
        } catch (NumberFormatException e) {
            actualizarBarraEstado("Ingresa con cuánto paga el cliente");
            txtPago.requestFocus();
            return;
        }

        if (pago < totalVenta) {
            actualizarBarraEstado("Falta dinero para cubrir el total");
            return;
        }

        double cambio = pago - totalVenta;
        String fechaHora = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        String cajero = (SesionUsuario.getUsuarioActual() != null && !SesionUsuario.getUsuarioActual().isBlank())
                ? SesionUsuario.getUsuarioActual()
                : "Mostrador";

        try (Connection con = conectar()) {
            PreparedStatement psVenta = con.prepareStatement("INSERT INTO ventas (fecha, total) VALUES (?, ?)");
            psVenta.setString(1, fechaHora);
            psVenta.setDouble(2, totalVenta);
            psVenta.executeUpdate();

            PreparedStatement psStock = con.prepareStatement("UPDATE productos SET stock = stock - ? WHERE sku = ?");
            for (ItemCarrito item : listaCarrito) {
                psStock.setInt(1, item.getCantidad());
                psStock.setString(2, item.getSku());
                psStock.executeUpdate();
            }

            String rutaComprobante = null;
            if (chkTicketPDF != null && chkTicketPDF.isSelected()) {
                rutaComprobante = generarTicketPDF(numeroTicketActual, fechaHora, cajero, totalVenta, pago, cambio);
            }

            Alert alerta = new Alert(Alert.AlertType.INFORMATION);
            alerta.setTitle("Venta Completada");
            alerta.setHeaderText(String.format("Ticket #%04d cobrado con éxito", numeroTicketActual));
            alerta.setContentText(String.format(
                    "Total: $%.2f\nPagó con: $%.2f\nCambio: $%.2f%s",
                    totalVenta, pago, cambio,
                    rutaComprobante != null ? "\nComprobante: " + rutaComprobante : ""
            ));
            alerta.showAndWait();

            listaCarrito.clear();
            recalcularTotal();
            txtPago.clear();
            lblCambio.setText("$0.00");
            actualizarNumeroTicket();
            actualizarBarraEstado("Venta registrada correctamente");
        } catch (SQLException e) {
            actualizarBarraEstado("Error al cobrar: " + e.getMessage());
        }
    }

    private String generarTicketPDF(int numTicket, String fecha, String cajero, double total, double pago, double cambio) {
        File carpeta = new File("tickets");
        if (!carpeta.exists()) {
            carpeta.mkdirs();
        }

        String baseNombre = String.format("tickets/ticket_%04d", numTicket);
        File archivoPdf = new File(baseNombre + ".pdf");

        String direccionTienda = "Av. Té 950, Granjas México, Iztacalco, 08400 Ciudad de México, CDMX";

        Document document = new Document(PageSize.A6, 14f, 14f, 14f, 14f);
        try {
            PdfWriter writer = PdfWriter.getInstance(document, new FileOutputStream(archivoPdf));
            document.open();

            Font fontMarca = new Font(Font.HELVETICA, 13f, Font.BOLD);
            Font fontDireccion = new Font(Font.HELVETICA, 7.2f, Font.NORMAL);
            Font fontMeta = new Font(Font.HELVETICA, 8f, Font.NORMAL);
            Font fontMetaBold = new Font(Font.HELVETICA, 8f, Font.BOLD);
            Font fontCabeceraTabla = new Font(Font.HELVETICA, 8f, Font.BOLD);
            Font fontItem = new Font(Font.HELVETICA, 8f, Font.NORMAL);
            Font fontTotalLabel = new Font(Font.HELVETICA, 9f, Font.BOLD);
            Font fontTotalValor = new Font(Font.HELVETICA, 9.5f, Font.BOLD);
            Font fontPie = new Font(Font.HELVETICA, 8.5f, Font.ITALIC);

            Paragraph pMarca = new Paragraph("TIENDA DE ROPA POS", fontMarca);
            pMarca.setAlignment(Element.ALIGN_CENTER);
            pMarca.setSpacingAfter(2f);
            document.add(pMarca);

            Paragraph pDir = new Paragraph(direccionTienda, fontDireccion);
            pDir.setAlignment(Element.ALIGN_CENTER);
            pDir.setSpacingAfter(8f);
            document.add(pDir);

            PdfPTable tablaMeta = new PdfPTable(2);
            tablaMeta.setWidthPercentage(100f);
            tablaMeta.setWidths(new float[]{1.1f, 1.9f});
            tablaMeta.setSpacingAfter(6f);

            agregarCeldaSinBorde(tablaMeta, "Ticket:", fontMetaBold, Element.ALIGN_LEFT);
            agregarCeldaSinBorde(tablaMeta, String.format("#%04d", numTicket), fontMetaBold, Element.ALIGN_RIGHT);
            agregarCeldaSinBorde(tablaMeta, "Fecha:", fontMeta, Element.ALIGN_LEFT);
            agregarCeldaSinBorde(tablaMeta, fecha, fontMeta, Element.ALIGN_RIGHT);
            agregarCeldaSinBorde(tablaMeta, "Atendió:", fontMeta, Element.ALIGN_LEFT);
            agregarCeldaSinBorde(tablaMeta, cajero, fontMeta, Element.ALIGN_RIGHT);
            document.add(tablaMeta);

            PdfPTable tablaItems = new PdfPTable(3);
            tablaItems.setWidthPercentage(100f);
            tablaItems.setWidths(new float[]{0.6f, 2.4f, 1.0f});
            tablaItems.setSpacingAfter(8f);

            agregarCeldaEncabezado(tablaItems, "Cant.", fontCabeceraTabla, Element.ALIGN_CENTER);
            agregarCeldaEncabezado(tablaItems, "Prenda", fontCabeceraTabla, Element.ALIGN_LEFT);
            agregarCeldaEncabezado(tablaItems, "Importe", fontCabeceraTabla, Element.ALIGN_RIGHT);

            for (ItemCarrito item : listaCarrito) {
                agregarCeldaItem(tablaItems, String.valueOf(item.getCantidad()), fontItem, Element.ALIGN_CENTER);
                agregarCeldaItem(tablaItems, item.getPrenda(), fontItem, Element.ALIGN_LEFT);
                agregarCeldaItem(tablaItems, String.format("$%.2f", item.getSubtotal()), fontItem, Element.ALIGN_RIGHT);
            }
            document.add(tablaItems);

            PdfPTable tablaTotales = new PdfPTable(2);
            tablaTotales.setWidthPercentage(100f);
            tablaTotales.setWidths(new float[]{1.8f, 1.2f});
            tablaTotales.setSpacingAfter(8f);

            agregarCeldaSinBorde(tablaTotales, "TOTAL:", fontTotalLabel, Element.ALIGN_RIGHT);
            agregarCeldaSinBorde(tablaTotales, String.format("$%.2f", total), fontTotalValor, Element.ALIGN_RIGHT);

            agregarCeldaSinBorde(tablaTotales, "PAGO CON:", fontMeta, Element.ALIGN_RIGHT);
            agregarCeldaSinBorde(tablaTotales, String.format("$%.2f", pago), fontMeta, Element.ALIGN_RIGHT);

            agregarCeldaSinBorde(tablaTotales, "CAMBIO:", fontMetaBold, Element.ALIGN_RIGHT);
            agregarCeldaSinBorde(tablaTotales, String.format("$%.2f", cambio), fontMetaBold, Element.ALIGN_RIGHT);
            document.add(tablaTotales);

            Paragraph pPie = new Paragraph("Gracias por su compra!\nConserve su ticket para cambios o aclaraciones.", fontPie);
            pPie.setAlignment(Element.ALIGN_CENTER);
            pPie.setSpacingAfter(8f);
            document.add(pPie);

            try {
                Barcode128 barcode = new Barcode128();
                barcode.setCode(String.format("TKT%06d", numTicket));
                barcode.setCodeType(Barcode128.CODE128);
                barcode.setBarHeight(28f);
                barcode.setX(0.9f);
                Image imgBarcode = barcode.createImageWithBarcode(writer.getDirectContent(), null, null);
                imgBarcode.setAlignment(Element.ALIGN_CENTER);
                document.add(imgBarcode);
            } catch (Throwable ignoredBarcode) {
            }

            document.close();
            writer.close();

            abrirArchivoSeguro(archivoPdf);
            return archivoPdf.getPath();
        } catch (Throwable ex) {
            if (document.isOpen()) {
                try {
                    document.close();
                } catch (Exception ignored) {
                }
            }
            new Alert(
                    Alert.AlertType.WARNING,
                    "No se pudo generar PDF (" + ex.getClass().getSimpleName() + ": " + ex.getMessage() + "). Se guardará en TXT."
            ).showAndWait();

            File archivoTxt = new File(baseNombre + ".txt");
            try (FileWriter fw = new FileWriter(archivoTxt)) {
                fw.write("========================================\n");
                fw.write("          TIENDA DE ROPA POS            \n");
                fw.write(direccionTienda + "\n");
                fw.write("========================================\n");
                fw.write(String.format("Ticket:  #%04d\n", numTicket));
                fw.write("Fecha:   " + fecha + "\n");
                fw.write("Atendió: " + cajero + "\n");
                fw.write("----------------------------------------\n");
                for (ItemCarrito item : listaCarrito) {
                    fw.write(String.format("%-4d %-22s $%7.2f\n",
                            item.getCantidad(),
                            item.getPrenda().length() > 22 ? item.getPrenda().substring(0, 22) : item.getPrenda(),
                            item.getSubtotal()));
                }
                fw.write("----------------------------------------\n");
                fw.write(String.format("TOTAL:                         $%7.2f\n", total));
                fw.write(String.format("PAGO CON:                      $%7.2f\n", pago));
                fw.write(String.format("CAMBIO:                        $%7.2f\n", cambio));
                fw.write(String.format("FOLIO BARRAS:               TKT%06d\n", numTicket));
                fw.write("========================================\n");
                fw.write("       GRACIAS POR SU COMPRA!          \n");
                abrirArchivoSeguro(archivoTxt);
                return archivoTxt.getPath();
            } catch (IOException ioEx) {
                actualizarBarraEstado("No se pudo generar ticket: " + ioEx.getMessage());
                return null;
            }
        }
    }

    private void agregarCeldaSinBorde(PdfPTable tabla, String texto, Font fuente, int alineacion) {
        PdfPCell celda = new PdfPCell(new Paragraph(texto, fuente));
        celda.setBorder(Rectangle.NO_BORDER);
        celda.setHorizontalAlignment(alineacion);
        celda.setPaddingTop(1.5f);
        celda.setPaddingBottom(1.5f);
        tabla.addCell(celda);
    }

    private void agregarCeldaEncabezado(PdfPTable tabla, String texto, Font fuente, int alineacion) {
        PdfPCell celda = new PdfPCell(new Paragraph(texto, fuente));
        celda.setHorizontalAlignment(alineacion);
        celda.setPadding(3f);
        celda.setBorderWidthTop(0.8f);
        celda.setBorderWidthBottom(0.8f);
        celda.setBorderWidthLeft(0f);
        celda.setBorderWidthRight(0f);
        tabla.addCell(celda);
    }

    private void agregarCeldaItem(PdfPTable tabla, String texto, Font fuente, int alineacion) {
        PdfPCell celda = new PdfPCell(new Paragraph(texto, fuente));
        celda.setHorizontalAlignment(alineacion);
        celda.setPaddingTop(2.5f);
        celda.setPaddingBottom(2.5f);
        celda.setBorder(Rectangle.NO_BORDER);
        tabla.addCell(celda);
    }

    private void abrirArchivoSeguro(File archivo) {
        if (archivo == null || !archivo.exists()) {
            return;
        }
        try {
            String os = System.getProperty("os.name", "").toLowerCase();
            if (os.contains("win")) {
                new ProcessBuilder("cmd", "/c", "start", "", archivo.getAbsolutePath())
                        .directory(archivo.getParentFile())
                        .start();
                return;
            }
            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().open(archivo);
            }
        } catch (IOException ex) {
            actualizarBarraEstado("PDF guardado en: " + archivo.getPath());
        }
    }

    @FXML
    private void btnCancelar() {
        listaCarrito.clear();
        recalcularTotal();
        txtPago.clear();
        lblCambio.setText("$0.00");
        actualizarBarraEstado("Venta cancelada");
    }

    @FXML
    private void btnNuevaVenta() {
        btnCancelar();
        limpiarEntradaSku();
    }

    // ================= F2: BUSCAR PRENDA TIPO CATÁLOGO =================

    @FXML
    private void btnBuscarPrenda() {
        inicializarBD();

        Stage ventana = new Stage();
        ventana.initModality(Modality.APPLICATION_MODAL);
        ventana.setTitle("F2: Catálogo / Buscar Prenda");

        TextField txtFiltro = new TextField();
        txtFiltro.setPromptText("Buscar por SKU, prenda, talla o color...");
        txtFiltro.setPrefWidth(320);

        ComboBox<String> cmbGenero = new ComboBox<>(
                FXCollections.observableArrayList("Todos", "Hombre", "Mujer", "Unisex")
        );
        cmbGenero.setValue("Todos");

        HBox barraFiltros = new HBox(8, txtFiltro, cmbGenero);
        barraFiltros.setAlignment(Pos.CENTER_LEFT);

        TilePane gridCatalogo = new TilePane();
        gridCatalogo.setHgap(12);
        gridCatalogo.setVgap(12);
        gridCatalogo.setPadding(new Insets(12));
        gridCatalogo.setPrefColumns(3);

        ScrollPane scrollCatalogo = new ScrollPane(gridCatalogo);
        scrollCatalogo.setFitToWidth(true);
        scrollCatalogo.setPrefViewportWidth(575);
        scrollCatalogo.setPrefViewportHeight(470);
        scrollCatalogo.setStyle("-fx-background-color: transparent; -fx-background: transparent;");

        VBox panelIzquierdo = new VBox(10, barraFiltros, scrollCatalogo);
        HBox.setHgrow(panelIzquierdo, Priority.ALWAYS);

        ImageView imgPreview = new ImageView();
        imgPreview.setFitWidth(150);
        imgPreview.setFitHeight(150);
        imgPreview.setPreserveRatio(true);

        Label lblDetallePrenda = new Label("Selecciona una prenda");
        lblDetallePrenda.setWrapText(true);
        lblDetallePrenda.setStyle("-fx-font-size: 13px;");

        final Producto[] seleccionActual = {null};
        final VBox[] tarjetaActiva = {null};

        Button btnSeleccionar = new Button("Agregar al Ticket");
        btnSeleccionar.getStyleClass().add("btn-cobrar");
        btnSeleccionar.setMaxWidth(Double.MAX_VALUE);
        btnSeleccionar.setOnAction(e -> {
            Producto sel = seleccionActual[0];
            if (sel != null) {
                txtSku.setText(sel.getSku());
                btnAgregar();
                ventana.close();
            }
        });

        BiConsumer<Producto, VBox> seleccionarTarjeta = (prod, card) -> {
            if (tarjetaActiva[0] != null) {
                tarjetaActiva[0].setStyle("-fx-background-color: #181a20; -fx-background-radius: 10; -fx-border-color: #2c303a; -fx-border-radius: 10; -fx-cursor: hand;");
            }
            tarjetaActiva[0] = card;
            card.setStyle("-fx-background-color: #1e293b; -fx-background-radius: 10; -fx-border-color: #38bdf8; -fx-border-width: 2; -fx-border-radius: 10; -fx-cursor: hand;");

            seleccionActual[0] = prod;
            imgPreview.setImage(cargarImagenSegura(prod.getImagen(), 150, 150));
            lblDetallePrenda.setText(String.format(
                    "%s\n\nSKU: %s\nColor: %s\nGénero: %s\nPrecio: $%.2f\nStock disponible: %d",
                    prod.getPrenda(), prod.getSku(), prod.getColor(), prod.getGenero(), prod.getPrecio(), prod.getStock()
            ));
            btnSeleccionar.setDisable(prod.getStock() <= 0);
        };

        Runnable cargar = () -> {
            gridCatalogo.getChildren().clear();
            seleccionActual[0] = null;
            tarjetaActiva[0] = null;
            imgPreview.setImage(null);
            lblDetallePrenda.setText("Selecciona una prenda");
            btnSeleccionar.setDisable(true);

            String filtro = "%" + txtFiltro.getText().trim() + "%";
            String generoElegido = cmbGenero.getValue();
            boolean filtrarGenero = generoElegido != null && !generoElegido.equals("Todos");

            String sql = filtrarGenero
                    ? "SELECT sku, prenda, precio, stock, imagen, COALESCE(genero, 'Unisex') AS genero, COALESCE(color, 'Multicolor') AS color FROM productos WHERE (sku LIKE ? OR prenda LIKE ? OR COALESCE(color, '') LIKE ?) AND COALESCE(genero, 'Unisex') = ? ORDER BY sku"
                    : "SELECT sku, prenda, precio, stock, imagen, COALESCE(genero, 'Unisex') AS genero, COALESCE(color, 'Multicolor') AS color FROM productos WHERE sku LIKE ? OR prenda LIKE ? OR COALESCE(color, '') LIKE ? ORDER BY sku";

            try (Connection con = conectar(); PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setString(1, filtro);
                ps.setString(2, filtro);
                ps.setString(3, filtro);
                if (filtrarGenero) {
                    ps.setString(4, generoElegido);
                }
                ResultSet rs = ps.executeQuery();
                boolean primera = true;
                while (rs.next()) {
                    Producto prod = new Producto(
                            rs.getString("sku"),
                            rs.getString("prenda"),
                            rs.getDouble("precio"),
                            rs.getInt("stock"),
                            rs.getString("imagen"),
                            rs.getString("genero"),
                            rs.getString("color")
                    );
                    VBox card = crearTarjetaProducto(prod);
                    card.setOnMouseClicked(ev -> {
                        seleccionarTarjeta.accept(prod, card);
                        if (ev.getClickCount() == 2 && prod.getStock() > 0) {
                            txtSku.setText(prod.getSku());
                            btnAgregar();
                            ventana.close();
                        }
                    });
                    gridCatalogo.getChildren().add(card);

                    if (primera) {
                        seleccionarTarjeta.accept(prod, card);
                        primera = false;
                    }
                }
            } catch (SQLException ex) {
                new Alert(Alert.AlertType.ERROR, "Error al consultar catálogo: " + ex.getMessage()).showAndWait();
            }
        };

        cargar.run();
        txtFiltro.textProperty().addListener((o, a, b) -> cargar.run());
        cmbGenero.valueProperty().addListener((o, a, b) -> cargar.run());

        VBox panelFoto = new VBox(12, new Label("Detalle de Prenda"), imgPreview, lblDetallePrenda, btnSeleccionar);
        panelFoto.setAlignment(Pos.TOP_CENTER);
        panelFoto.setPrefWidth(235);
        panelFoto.setPadding(new Insets(12));
        panelFoto.setStyle("-fx-background-color: #14161c; -fx-background-radius: 10;");

        HBox centro = new HBox(14, panelIzquierdo, panelFoto);
        VBox layout = new VBox(10, centro);
        layout.setPadding(new Insets(15));
        Scene escena = new Scene(layout, 880, 560);
        aplicarEstilos(escena);
        ventana.setScene(escena);
        ventana.showAndWait();
    }

    // ================= F3: INVENTARIO DE ROPA TIPO SHEIN (SOLO ADMIN) =================

    @FXML
    private void btnInventario() {
        if (!esRolAdmin()) {
            actualizarBarraEstado("Acceso denegado: Solo Admin mantiene el inventario");
            new Alert(Alert.AlertType.WARNING, "El rol de mostrador/cajero solo vende. El mantenimiento de inventario es exclusivo de Admin.").showAndWait();
            return;
        }

        inicializarBD();

        Stage ventana = new Stage();
        ventana.initModality(Modality.APPLICATION_MODAL);
        ventana.setTitle("F3: Mantenimiento de Inventario Tipo Catálogo (Admin)");

        TextField txtBuscarInv = new TextField();
        txtBuscarInv.setPromptText("Buscar en inventario (SKU, prenda, color)...");
        txtBuscarInv.setPrefWidth(270);

        ComboBox<String> cmbFiltroGenero = new ComboBox<>(
                FXCollections.observableArrayList("Todos", "Hombre", "Mujer", "Unisex")
        );
        cmbFiltroGenero.setValue("Todos");

        Button btnNuevaPrenda = new Button("Nueva Prenda");
        btnNuevaPrenda.getStyleClass().add("btn-buscar");

        HBox barraSuperior = new HBox(8, txtBuscarInv, cmbFiltroGenero, btnNuevaPrenda);
        barraSuperior.setAlignment(Pos.CENTER_LEFT);

        TilePane gridTarjetas = new TilePane();
        gridTarjetas.setHgap(12);
        gridTarjetas.setVgap(12);
        gridTarjetas.setPadding(new Insets(12));
        gridTarjetas.setPrefColumns(3);

        ScrollPane scrollCatalogo = new ScrollPane(gridTarjetas);
        scrollCatalogo.setFitToWidth(true);
        scrollCatalogo.setPrefViewportWidth(575);
        scrollCatalogo.setPrefViewportHeight(550);
        scrollCatalogo.setStyle("-fx-background-color: transparent; -fx-background: transparent;");

        VBox panelCatalogo = new VBox(10, barraSuperior, scrollCatalogo);
        HBox.setHgrow(panelCatalogo, Priority.ALWAYS);

        TextField fSku = new TextField(); fSku.setPromptText("SKU (ej. P-108)");
        TextField fPrenda = new TextField(); fPrenda.setPromptText("Prenda y Talla (ej. Chamarra (M))");

        ComboBox<String> fColor = new ComboBox<>(
                FXCollections.observableArrayList(
                        "Negro", "Blanco", "Azul Mezclilla", "Azul Marino",
                        "Azul Claro", "Gris", "Rojo", "Oliva",
                        "Beige", "Café", "Floral", "Multicolor"
                )
        );
        fColor.setEditable(true);
        fColor.setPromptText("Color");
        fColor.setValue("Negro");
        fColor.setMaxWidth(Double.MAX_VALUE);

        ComboBox<String> fGenero = new ComboBox<>(
                FXCollections.observableArrayList("Hombre", "Mujer", "Unisex")
        );
        fGenero.setValue("Hombre");
        fGenero.setMaxWidth(Double.MAX_VALUE);

        TextField fPrecio = new TextField(); fPrecio.setPromptText("Precio (ej. 450.00)");
        TextField fStock = new TextField(); fStock.setPromptText("Stock (ej. 10)");
        TextField fImagen = new TextField(); fImagen.setPromptText("Ruta imagen o selecciona PNG/JPG");

        fSku.setMaxWidth(Double.MAX_VALUE);
        fPrenda.setMaxWidth(Double.MAX_VALUE);
        fPrecio.setMaxWidth(Double.MAX_VALUE);
        fStock.setMaxWidth(Double.MAX_VALUE);
        fImagen.setMaxWidth(Double.MAX_VALUE);

        ImageView imgVista = new ImageView();
        imgVista.setFitWidth(145);
        imgVista.setFitHeight(145);
        imgVista.setPreserveRatio(true);

        final File[] imagenSeleccionada = {null};
        final Producto[] productoSeleccionado = {null};
        final VBox[] tarjetaActiva = {null};

        Button btnElegirImg = new Button("Elegir Imagen");
        btnElegirImg.getStyleClass().add("btn-buscar");
        btnElegirImg.setMaxWidth(Double.MAX_VALUE);
        btnElegirImg.setOnAction(e -> {
            FileChooser fc = new FileChooser();
            fc.setTitle("Seleccionar imagen de prenda");
            fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Imágenes", "*.png", "*.jpg", "*.jpeg"));
            File elegido = fc.showOpenDialog(ventana);
            if (elegido != null) {
                imagenSeleccionada[0] = elegido;
                fImagen.setText(elegido.getAbsolutePath());
                imgVista.setImage(cargarImagenSegura(elegido.getAbsolutePath(), 145, 145));
            }
        });

        Runnable limpiarFormulario = () -> {
            productoSeleccionado[0] = null;
            imagenSeleccionada[0] = null;
            if (tarjetaActiva[0] != null) {
                tarjetaActiva[0].setStyle("-fx-background-color: #181a20; -fx-background-radius: 10; -fx-border-color: #2c303a; -fx-border-radius: 10; -fx-cursor: hand;");
                tarjetaActiva[0] = null;
            }
            fSku.clear();
            fPrenda.clear();
            fColor.setValue("Negro");
            fGenero.setValue("Hombre");
            fPrecio.clear();
            fStock.clear();
            fImagen.clear();
            imgVista.setImage(null);
            fSku.requestFocus();
        };

        btnNuevaPrenda.setOnAction(e -> limpiarFormulario.run());

        BiConsumer<Producto, VBox> seleccionarTarjeta = (prod, card) -> {
            if (tarjetaActiva[0] != null) {
                tarjetaActiva[0].setStyle("-fx-background-color: #181a20; -fx-background-radius: 10; -fx-border-color: #2c303a; -fx-border-radius: 10; -fx-cursor: hand;");
            }
            tarjetaActiva[0] = card;
            card.setStyle("-fx-background-color: #1e293b; -fx-background-radius: 10; -fx-border-color: #38bdf8; -fx-border-width: 2; -fx-border-radius: 10; -fx-cursor: hand;");

            productoSeleccionado[0] = prod;
            imagenSeleccionada[0] = null;
            fSku.setText(prod.getSku());
            fPrenda.setText(prod.getPrenda());

            String colorSel = (prod.getColor() != null && !prod.getColor().isBlank())
                    ? prod.getColor().trim()
                    : "Multicolor";
            if (!fColor.getItems().contains(colorSel)) {
                fColor.getItems().add(colorSel);
            }
            fColor.setValue(colorSel);
            fGenero.setValue(prod.getGenero() != null ? prod.getGenero() : "Unisex");
            fPrecio.setText(String.valueOf(prod.getPrecio()));
            fStock.setText(String.valueOf(prod.getStock()));
            fImagen.setText(prod.getImagen());
            imgVista.setImage(cargarImagenSegura(prod.getImagen(), 145, 145));
        };

        Runnable refrescarTarjetas = () -> {
            gridTarjetas.getChildren().clear();
            String filtro = "%" + txtBuscarInv.getText().trim() + "%";
            String generoElegido = cmbFiltroGenero.getValue();
            boolean filtrarGenero = generoElegido != null && !generoElegido.equals("Todos");

            String sql = filtrarGenero
                    ? "SELECT sku, prenda, precio, stock, imagen, COALESCE(genero, 'Unisex') AS genero, COALESCE(color, 'Multicolor') AS color FROM productos WHERE (sku LIKE ? OR prenda LIKE ? OR COALESCE(color, '') LIKE ?) AND COALESCE(genero, 'Unisex') = ? ORDER BY sku"
                    : "SELECT sku, prenda, precio, stock, imagen, COALESCE(genero, 'Unisex') AS genero, COALESCE(color, 'Multicolor') AS color FROM productos WHERE sku LIKE ? OR prenda LIKE ? OR COALESCE(color, '') LIKE ? ORDER BY sku";

            try (Connection con = conectar(); PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setString(1, filtro);
                ps.setString(2, filtro);
                ps.setString(3, filtro);
                if (filtrarGenero) {
                    ps.setString(4, generoElegido);
                }
                ResultSet rs = ps.executeQuery();
                boolean primera = true;
                while (rs.next()) {
                    Producto prod = new Producto(
                            rs.getString("sku"),
                            rs.getString("prenda"),
                            rs.getDouble("precio"),
                            rs.getInt("stock"),
                            rs.getString("imagen"),
                            rs.getString("genero"),
                            rs.getString("color")
                    );
                    VBox card = crearTarjetaProducto(prod);
                    card.setOnMouseClicked(ev -> seleccionarTarjeta.accept(prod, card));
                    gridTarjetas.getChildren().add(card);

                    if (primera) {
                        seleccionarTarjeta.accept(prod, card);
                        primera = false;
                    }
                }
                if (primera) {
                    limpiarFormulario.run();
                }
            } catch (SQLException ex) {
                new Alert(Alert.AlertType.ERROR, "Error al cargar inventario: " + ex.getMessage()).showAndWait();
            }
        };

        refrescarTarjetas.run();
        txtBuscarInv.textProperty().addListener((o, a, b) -> refrescarTarjetas.run());
        cmbFiltroGenero.valueProperty().addListener((o, a, b) -> refrescarTarjetas.run());

        Button bGuardar = new Button("Guardar / Stock");
        bGuardar.getStyleClass().add("btn-cobrar");
        bGuardar.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(bGuardar, Priority.ALWAYS);
        bGuardar.setOnAction(e -> {
            String sku = fSku.getText().trim().toUpperCase();
            if (sku.isEmpty()) {
                new Alert(Alert.AlertType.WARNING, "Falta llenar el campo SKU (código de la prenda).").showAndWait();
                fSku.requestFocus();
                return;
            }

            String prenda = fPrenda.getText().trim();
            if (prenda.isEmpty()) {
                new Alert(Alert.AlertType.WARNING, "Falta llenar el campo Prenda/Talla.").showAndWait();
                fPrenda.requestFocus();
                return;
            }

            String valorColor = fColor.getValue() != null ? fColor.getValue().trim() : "";
            if (valorColor.isEmpty()) {
                new Alert(Alert.AlertType.WARNING, "Falta especificar el campo Color.").showAndWait();
                fColor.requestFocus();
                return;
            }

            String genero = fGenero.getValue() != null ? fGenero.getValue().trim() : "";
            if (genero.isEmpty()) {
                new Alert(Alert.AlertType.WARNING, "Falta seleccionar el campo Género.").showAndWait();
                fGenero.requestFocus();
                return;
            }

            String textoPrecio = fPrecio.getText().trim().replace(",", ".");
            if (textoPrecio.isEmpty()) {
                new Alert(Alert.AlertType.WARNING, "Falta llenar el campo Precio.").showAndWait();
                fPrecio.requestFocus();
                return;
            }
            double precio;
            try {
                precio = Double.parseDouble(textoPrecio);
                if (precio <= 0) {
                    new Alert(Alert.AlertType.WARNING, "El Precio debe ser mayor a 0.").showAndWait();
                    fPrecio.requestFocus();
                    return;
                }
            } catch (NumberFormatException ex) {
                new Alert(Alert.AlertType.WARNING, "El Precio no es un número válido.").showAndWait();
                fPrecio.requestFocus();
                return;
            }

            String textoStock = fStock.getText().trim();
            if (textoStock.isEmpty()) {
                new Alert(Alert.AlertType.WARNING, "Falta llenar el campo Stock.").showAndWait();
                fStock.requestFocus();
                return;
            }
            int stock;
            try {
                stock = Integer.parseInt(textoStock);
                if (stock < 0) {
                    new Alert(Alert.AlertType.WARNING, "El Stock no puede ser negativo.").showAndWait();
                    fStock.requestFocus();
                    return;
                }
            } catch (NumberFormatException ex) {
                new Alert(Alert.AlertType.WARNING, "El Stock debe ser un número entero válido.").showAndWait();
                fStock.requestFocus();
                return;
            }

            String rutaImg = fImagen.getText().trim();
            if (imagenSeleccionada[0] == null && rutaImg.isEmpty()) {
                new Alert(Alert.AlertType.WARNING, "Falta seleccionar o indicar una Imagen para la prenda.").showAndWait();
                fImagen.requestFocus();
                return;
            }
            if (imagenSeleccionada[0] != null) {
                rutaImg = guardarCopiaImagenProducto(imagenSeleccionada[0], sku);
            }

            String sql = "INSERT OR REPLACE INTO productos (sku, prenda, precio, stock, imagen, genero, color) VALUES (?, ?, ?, ?, ?, ?, ?)";
            try (Connection con = conectar(); PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setString(1, sku);
                ps.setString(2, prenda);
                ps.setDouble(3, precio);
                ps.setInt(4, stock);
                ps.setString(5, rutaImg);
                ps.setString(6, genero);
                ps.setString(7, valorColor);
                ps.executeUpdate();
                refrescarTarjetas.run();
                new Alert(Alert.AlertType.INFORMATION, "Prenda guardada correctamente (" + sku + ").").showAndWait();
            } catch (Exception ex) {
                new Alert(Alert.AlertType.ERROR, "Error al guardar en base de datos: " + ex.getMessage()).showAndWait();
            }
        });

        Button bBorrar = new Button("Eliminar Prenda");
        bBorrar.getStyleClass().add("btn-peligro");
        bBorrar.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(bBorrar, Priority.ALWAYS);
        bBorrar.setOnAction(e -> {
            String skuBorrar = productoSeleccionado[0] != null
                    ? productoSeleccionado[0].getSku()
                    : fSku.getText().trim().toUpperCase();
            if (skuBorrar != null && !skuBorrar.isBlank()) {
                try (Connection con = conectar(); PreparedStatement ps = con.prepareStatement("DELETE FROM productos WHERE sku = ?")) {
                    ps.setString(1, skuBorrar);
                    ps.executeUpdate();
                    refrescarTarjetas.run();
                } catch (SQLException ex) {
                    new Alert(Alert.AlertType.ERROR, "Error al eliminar: " + ex.getMessage()).showAndWait();
                }
            }
        });

        GridPane formCampos = new GridPane();
        formCampos.setHgap(8);
        formCampos.setVgap(8);
        ColumnConstraints colEtiqueta = new ColumnConstraints(85);
        ColumnConstraints colCampo = new ColumnConstraints();
        colCampo.setHgrow(Priority.ALWAYS);
        colCampo.setFillWidth(true);
        formCampos.getColumnConstraints().addAll(colEtiqueta, colCampo);

        formCampos.add(new Label("SKU:"), 0, 0);
        formCampos.add(fSku, 1, 0);
        formCampos.add(new Label("Prenda/Talla:"), 0, 1);
        formCampos.add(fPrenda, 1, 1);
        formCampos.add(new Label("Color:"), 0, 2);
        formCampos.add(fColor, 1, 2);
        formCampos.add(new Label("Género:"), 0, 3);
        formCampos.add(fGenero, 1, 3);
        formCampos.add(new Label("Precio:"), 0, 4);
        formCampos.add(fPrecio, 1, 4);
        formCampos.add(new Label("Stock:"), 0, 5);
        formCampos.add(fStock, 1, 5);
        formCampos.add(new Label("Imagen:"), 0, 6);
        formCampos.add(fImagen, 1, 6);

        HBox filaBotones = new HBox(8, bGuardar, bBorrar);
        filaBotones.setMaxWidth(Double.MAX_VALUE);

        VBox panelEdicion = new VBox(
                9,
                new Label("Vista Previa Seleccionada"),
                imgVista,
                btnElegirImg,
                formCampos,
                filaBotones
        );
        panelEdicion.setAlignment(Pos.TOP_CENTER);
        panelEdicion.setPrefWidth(345);
        panelEdicion.setMinWidth(345);
        panelEdicion.setPadding(new Insets(12));
        panelEdicion.setStyle("-fx-background-color: #14161c; -fx-background-radius: 10;");

        HBox layoutPrincipal = new HBox(14, panelCatalogo, panelEdicion);
        layoutPrincipal.setPadding(new Insets(14));
        Scene escena = new Scene(layoutPrincipal, 1000, 640);
        aplicarEstilos(escena);
        ventana.setScene(escena);
        ventana.showAndWait();
    }

    private VBox crearTarjetaProducto(Producto prod) {
        ImageView foto = new ImageView(cargarImagenSegura(prod.getImagen(), 115, 115));
        foto.setFitWidth(115);
        foto.setFitHeight(115);
        foto.setPreserveRatio(true);

        HBox contenedorFoto = new HBox(foto);
        contenedorFoto.setAlignment(Pos.CENTER);
        contenedorFoto.setMaxWidth(Double.MAX_VALUE);

        Label lblSku = new Label(prod.getSku() + " • " + prod.getGenero());
        lblSku.setStyle("-fx-font-size: 11px; -fx-opacity: 0.75;");

        Label lblNombre = new Label(prod.getPrenda());
        lblNombre.setWrapText(true);
        lblNombre.setStyle("-fx-font-weight: bold; -fx-font-size: 12px;");

        Label lblColorStock = new Label(prod.getColor() + " | Stock: " + prod.getStock());
        lblColorStock.setStyle("-fx-font-size: 11px; -fx-opacity: 0.85;");

        Label lblPrecio = new Label(String.format("$%.2f", prod.getPrecio()));
        lblPrecio.setStyle("-fx-font-weight: bold; -fx-font-size: 14px; -fx-text-fill: #22c55e;");

        VBox card = new VBox(4, contenedorFoto, lblSku, lblNombre, lblColorStock, lblPrecio);
        card.setPrefWidth(165);
        card.setPadding(new Insets(8));
        card.setAlignment(Pos.TOP_LEFT);
        card.setStyle("-fx-background-color: #181a20; -fx-background-radius: 10; -fx-border-color: #2c303a; -fx-border-radius: 10; -fx-cursor: hand;");
        return card;
    }

    // ================= F4: CORTE DE CAJA =================

    @FXML
    private void btnCorteCaja() {
        String sql = "SELECT COUNT(*) AS num_ventas, COALESCE(SUM(total), 0) AS total_caja FROM ventas";
        try (Connection con = conectar(); Statement st = con.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            if (rs.next()) {
                int numVentas = rs.getInt("num_ventas");
                double totalCaja = rs.getDouble("total_caja");

                Alert alerta = new Alert(Alert.AlertType.CONFIRMATION);
                alerta.setTitle("F4: Corte de Caja");
                alerta.setHeaderText("Resumen Acumulado de Ventas");
                alerta.setContentText(String.format(
                        "Tickets cobrados: %d\nTotal en caja: $%.2f\n\n¿Deseas generar el ticket PDF del corte?",
                        numVentas, totalCaja));

                ButtonType btnGenerar = new ButtonType("Generar Ticket PDF");
                ButtonType btnSoloCerrar = new ButtonType("Aceptar", ButtonBar.ButtonData.CANCEL_CLOSE);
                alerta.getButtonTypes().setAll(btnGenerar, btnSoloCerrar);

                Optional<ButtonType> respuesta = alerta.showAndWait();
                if (respuesta.isPresent() && respuesta.get() == btnGenerar) {
                    String rutaCorte = generarTicketCortePDF(numVentas, totalCaja);
                    if (rutaCorte != null) {
                        actualizarBarraEstado("Ticket de corte generado: " + rutaCorte);
                    }
                }
            }
        } catch (SQLException e) {
            actualizarBarraEstado("Error en corte: " + e.getMessage());
        }
    }

    private String generarTicketCortePDF(int numVentas, double totalCaja) {
        File carpeta = new File("tickets");
        if (!carpeta.exists()) {
            carpeta.mkdirs();
        }

        String selloTiempo = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
        String fechaLegible = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        String usuario = (SesionUsuario.getUsuarioActual() != null && !SesionUsuario.getUsuarioActual().isBlank())
                ? SesionUsuario.getUsuarioActual()
                : "Mostrador";
        String direccionTienda = "Av. Té 950, Granjas México, Iztacalco, 08400 Ciudad de México, CDMX";

        File archivoPdf = new File(carpeta, "corte_caja_" + selloTiempo + ".pdf");
        Document document = new Document(PageSize.A6, 14f, 14f, 14f, 14f);

        try {
            PdfWriter writer = PdfWriter.getInstance(document, new FileOutputStream(archivoPdf));
            document.open();

            Font fontMarca = new Font(Font.HELVETICA, 12.5f, Font.BOLD);
            Font fontDireccion = new Font(Font.HELVETICA, 7.2f, Font.NORMAL);
            Font fontSubtitulo = new Font(Font.HELVETICA, 9.5f, Font.BOLD);
            Font fontMeta = new Font(Font.HELVETICA, 8f, Font.NORMAL);
            Font fontMetaBold = new Font(Font.HELVETICA, 8.5f, Font.BOLD);
            Font fontTotal = new Font(Font.HELVETICA, 10f, Font.BOLD);
            Font fontPie = new Font(Font.HELVETICA, 8f, Font.ITALIC);

            Paragraph pMarca = new Paragraph("TIENDA DE ROPA POS", fontMarca);
            pMarca.setAlignment(Element.ALIGN_CENTER);
            pMarca.setSpacingAfter(2f);
            document.add(pMarca);

            Paragraph pDir = new Paragraph(direccionTienda, fontDireccion);
            pDir.setAlignment(Element.ALIGN_CENTER);
            pDir.setSpacingAfter(6f);
            document.add(pDir);

            Paragraph pSub = new Paragraph("CORTE DE CAJA (RESUMEN)", fontSubtitulo);
            pSub.setAlignment(Element.ALIGN_CENTER);
            pSub.setSpacingAfter(8f);
            document.add(pSub);

            PdfPTable tablaDatos = new PdfPTable(2);
            tablaDatos.setWidthPercentage(100f);
            tablaDatos.setWidths(new float[]{1.3f, 1.7f});
            tablaDatos.setSpacingAfter(8f);

            agregarCeldaSinBorde(tablaDatos, "Fecha/Hora:", fontMeta, Element.ALIGN_LEFT);
            agregarCeldaSinBorde(tablaDatos, fechaLegible, fontMeta, Element.ALIGN_RIGHT);

            agregarCeldaSinBorde(tablaDatos, "Usuario:", fontMeta, Element.ALIGN_LEFT);
            agregarCeldaSinBorde(tablaDatos, usuario, fontMeta, Element.ALIGN_RIGHT);

            agregarCeldaSinBorde(tablaDatos, "Tickets cobrados:", fontMetaBold, Element.ALIGN_LEFT);
            agregarCeldaSinBorde(tablaDatos, String.valueOf(numVentas), fontMetaBold, Element.ALIGN_RIGHT);

            agregarCeldaSinBorde(tablaDatos, "TOTAL EN CAJA:", fontTotal, Element.ALIGN_LEFT);
            agregarCeldaSinBorde(tablaDatos, String.format("$%.2f", totalCaja), fontTotal, Element.ALIGN_RIGHT);
            document.add(tablaDatos);

            Paragraph pPie = new Paragraph("Reporte de control interno - Tienda de Ropa POS", fontPie);
            pPie.setAlignment(Element.ALIGN_CENTER);
            pPie.setSpacingAfter(8f);
            document.add(pPie);

            try {
                Barcode128 barcode = new Barcode128();
                barcode.setCode("CRT" + selloTiempo.substring(2));
                barcode.setCodeType(Barcode128.CODE128);
                barcode.setBarHeight(26f);
                barcode.setX(0.85f);
                Image imgBarcode = barcode.createImageWithBarcode(writer.getDirectContent(), null, null);
                imgBarcode.setAlignment(Element.ALIGN_CENTER);
                document.add(imgBarcode);
            } catch (Throwable ignoredBarcode) {
            }

            document.close();
            writer.close();

            abrirArchivoSeguro(archivoPdf);
            return archivoPdf.getPath();
        } catch (Throwable ex) {
            if (document.isOpen()) {
                try {
                    document.close();
                } catch (Exception ignored) {
                }
            }
            new Alert(
                    Alert.AlertType.WARNING,
                    "No se pudo generar el PDF del corte (" + ex.getMessage() + "). Se guardará en TXT."
            ).showAndWait();

            File archivoTxt = new File(carpeta, "corte_caja_" + selloTiempo + ".txt");
            try (FileWriter fw = new FileWriter(archivoTxt)) {
                fw.write("========================================\n");
                fw.write("          TIENDA DE ROPA POS            \n");
                fw.write("         CORTE DE CAJA (RESUMEN)        \n");
                fw.write("========================================\n");
                fw.write("Fecha/Hora:       " + fechaLegible + "\n");
                fw.write("Usuario:          " + usuario + "\n");
                fw.write("Tickets cobrados: " + numVentas + "\n");
                fw.write(String.format("TOTAL EN CAJA:    $%.2f\n", totalCaja));
                fw.write("========================================\n");
                abrirArchivoSeguro(archivoTxt);
                return archivoTxt.getPath();
            } catch (IOException ioEx) {
                actualizarBarraEstado("Error al guardar corte: " + ioEx.getMessage());
                return null;
            }
        }
    }

    // ================= CERRAR SESIÓN =================

    @FXML
    private void btnCerrarSesion() {
        try {
            SesionUsuario.cerrar();

            FXMLLoader loader = new FXMLLoader(getClass().getResource("login.fxml"));
            Scene escenaLogin = new Scene(loader.load(), 380, 340);
            aplicarEstilos(escenaLogin);

            Stage ventanaActual = (Stage) lblInfo.getScene().getWindow();
            ventanaActual.setTitle("Tienda de Ropa POS - Inicio de Sesión");
            ventanaActual.setScene(escenaLogin);
            ventanaActual.centerOnScreen();
            ventanaActual.show();
        } catch (IOException e) {
            actualizarBarraEstado("No se pudo cerrar sesión: " + e.getMessage());
        }
    }
}
