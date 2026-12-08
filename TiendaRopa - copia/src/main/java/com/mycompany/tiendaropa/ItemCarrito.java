package com.mycompany.tiendaropa;

public class ItemCarrito {
    private String sku;
    private String prenda;
    private double precio;
    private int cantidad;
    private double subtotal;

    public ItemCarrito(String sku, String prenda, double precio, int cantidad) {
        this.sku = sku;
        this.prenda = prenda;
        this.precio = precio;
        this.cantidad = cantidad;
        this.subtotal = precio * cantidad; // Se calcula solo al crear el renglón
    }

    public String getSku() { return sku; }
    public void setSku(String sku) { this.sku = sku; }

    public String getPrenda() { return prenda; }
    public void setPrenda(String prenda) { this.prenda = prenda; }

    public double getPrecio() { return precio; }
    public void setPrecio(double precio) { this.precio = precio; }

    public int getCantidad() { return cantidad; }
    public void setCantidad(int cantidad) { 
        this.cantidad = cantidad; 
        this.subtotal = this.precio * cantidad; // Actualiza subtotal si editas cantidad
    }

    public double getSubtotal() { return subtotal; }
    public void setSubtotal(double subtotal) { this.subtotal = subtotal; }
}