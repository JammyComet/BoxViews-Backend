package cl.boxview.backend.modelo;

/** Estados equivalentes a los utilizados por BoxView Android (Room). */
public enum EstadoSolicitud {
    PENDIENTE_ADMIN,
    EN_GERENCIA,
    APROBADA,
    RECHAZADA,
    ENTREGA_PROGRAMADA,
    RECIBIDA,
    CON_DIFERENCIA
}
