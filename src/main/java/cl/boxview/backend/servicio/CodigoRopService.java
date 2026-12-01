package cl.boxview.backend.servicio;

import cl.boxview.backend.persistencia.entidad.CorrelativoRopEntity;
import cl.boxview.backend.persistencia.repositorio.CorrelativoRopRepository;
import cl.boxview.backend.persistencia.repositorio.ProductoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reserva códigos ROP con IDENTITY en MySQL: cada alta consume un número único,
 * incluso cuando varias solicitudes se procesen concurrentemente.
 * La serie arranca en ROP-011 (diez códigos iniciales previstos para el catálogo).
 * Si ya se importaron códigos existentes, los salta sin repetirlos.
 */
@Service
public class CodigoRopService {
    private final CorrelativoRopRepository correlativos;
    private final ProductoRepository productos;

    public CodigoRopService(CorrelativoRopRepository correlativos, ProductoRepository productos) {
        this.correlativos = correlativos;
        this.productos = productos;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public String reservar() {
        String candidato;
        do {
            Long numero = correlativos.saveAndFlush(CorrelativoRopEntity.nuevo()).getId();
            candidato = "ROP-%03d".formatted(Math.addExact(numero, 10L));
        } while (productos.existsByCodigo(candidato));
        return candidato;
    }
}
