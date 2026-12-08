package com.mycompany.tiendaropa;

public class SesionUsuario {

    private static String usuarioActual;
    private static String rolActual;

    public static void iniciar(String usuario, String rol) {
        usuarioActual = usuario;
        rolActual = rol;
    }

    public static void cerrar() {
        usuarioActual = null;
        rolActual = null;
    }

    public static String getUsuarioActual() {
        return usuarioActual;
    }

    public static String getRolActual() {
        return rolActual;
    }

    public static boolean esAdmin() {
        return "Admin".equalsIgnoreCase(rolActual);
    }

    public static boolean esCajero() {
        return "Cajero".equalsIgnoreCase(rolActual);
    }

    public static boolean esAlmacen() {
        return "Almacen".equalsIgnoreCase(rolActual);
    }
}
