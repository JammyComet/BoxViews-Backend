package cl.boxview.backend.modelo;

/**
 * Modelo de producto. El código ROP y el QR son identificadores distintos.
 * pendienteCatalogo=true significa que todavía no puede venderse ni tener stock confirmado.
 * Los saldos físicos se almacenarán por sucursal/ubicación, no en este modelo.
 *
 * En este paso es un modelo Java, NO una entidad JPA persistida.
 */
public record Producto(
        Long id,
        String codigo,
        String nombre,
        String categoria,
        int minimo,
        String qrVinculado,
        boolean pendienteCatalogo,
        Long sucursalRegistroId
) {}
