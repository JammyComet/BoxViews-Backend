package cl.boxview.backend.dto;

/** Editable catalog fields. Code ROP, QR, stock, branch and status are NOT editable here. */
public record EditarProductoRequest(String nombre, String categoria, Integer minimo) { }
