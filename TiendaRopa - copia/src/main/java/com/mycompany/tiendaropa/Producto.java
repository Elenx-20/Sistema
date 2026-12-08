package com.mycompany.tiendaropa;

public class Producto {
    private String sku;
    private String prenda;
    private double precio;
    private int stock;
    private String imagen;
    private String genero;
    private String color;

    public Producto(String sku, String prenda, double precio, int stock) {
        this(sku, prenda, precio, stock, resolverRutaImagenPorSku(sku), "Unisex", "Multicolor");
    }

    public Producto(String sku, String prenda, double precio, int stock, String imagen) {
        this(sku, prenda, precio, stock, imagen, "Unisex", "Multicolor");
    }

    public Producto(String sku, String prenda, double precio, int stock, String imagen, String genero) {
        this(sku, prenda, precio, stock, imagen, genero, "Multicolor");
    }

    public Producto(String sku, String prenda, double precio, int stock, String imagen, String genero, String color) {
        this.sku = sku;
        this.prenda = prenda;
        this.precio = precio;
        this.stock = stock;
        this.imagen = (imagen == null || imagen.isBlank())
                ? resolverRutaImagenPorSku(sku)
                : imagen;
        this.genero = (genero == null || genero.isBlank())
                ? "Unisex"
                : genero.trim();
        this.color = (color == null || color.isBlank())
                ? "Multicolor"
                : color.trim();
    }

    public static String resolverRutaImagenPorSku(String sku) {
        if (sku == null || sku.isBlank()) {
            return "/com/mycompany/tiendaropa/img/default.png";
        }
        return "/com/mycompany/tiendaropa/img/" + sku.trim().toLowerCase() + ".png";
    }

    public String getSku() { return sku; }
    public void setSku(String sku) { this.sku = sku; }

    public String getPrenda() { return prenda; }
    public void setPrenda(String prenda) { this.prenda = prenda; }

    public double getPrecio() { return precio; }
    public void setPrecio(double precio) { this.precio = precio; }

    public int getStock() { return stock; }
    public void setStock(int stock) { this.stock = stock; }

    public String getImagen() { return imagen; }
    public void setImagen(String imagen) { this.imagen = imagen; }

    public String getGenero() { return genero; }
    public void setGenero(String genero) {
        this.genero = (genero == null || genero.isBlank()) ? "Unisex" : genero.trim();
    }

    public String getColor() { return color; }
    public void setColor(String color) {
        this.color = (color == null || color.isBlank()) ? "Multicolor" : color.trim();
    }
}
