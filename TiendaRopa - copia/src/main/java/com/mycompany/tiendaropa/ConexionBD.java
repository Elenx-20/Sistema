package com.mycompany.tiendaropa;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

public class ConexionBD {

    public static final String URL_BD = "jdbc:sqlite:tienda_ropa.db";

    public static Connection conectar() throws SQLException {
        return DriverManager.getConnection(URL_BD);
    }

    public static void inicializarUsuarios() {
        String crearTabla = "CREATE TABLE IF NOT EXISTS usuarios ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "usuario TEXT NOT NULL UNIQUE, "
                + "nip TEXT NOT NULL, "
                + "rol TEXT DEFAULT 'Cajero'"
                + ")";

        String insertarAdmin = "INSERT OR IGNORE INTO usuarios (usuario, nip, rol) "
                + "VALUES ('admin', '1234', 'Admin')";

        String insertarCajero = "INSERT OR IGNORE INTO usuarios (usuario, nip, rol) "
                + "VALUES ('cajero1', '5678', 'Cajero')";
        
        String insertarAlmacen = "INSERT OR IGNORE INTO usuarios (usuario, nip, rol) "
                + "VALUES ('almacen1', '4321', 'Almacen')";
        

        try (Connection conn = conectar();
             Statement stmt = conn.createStatement()) {
            stmt.execute(crearTabla);
            stmt.execute(insertarAdmin);
            stmt.execute(insertarCajero);
            stmt.execute(insertarAlmacen);
        } catch (SQLException e) {
            System.err.println("Error al inicializar tabla usuarios: " + e.getMessage());
        }
    }
}
