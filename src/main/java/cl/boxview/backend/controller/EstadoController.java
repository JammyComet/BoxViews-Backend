package cl.boxview.backend.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Verifica que el servicio HTTP responde.
 * No requiere Service ni base de datos.
 */
@RestController
@RequestMapping("/api/estado")
public class EstadoController {
    @GetMapping
    public Map<String, String> estado() {
        return Map.of(
                "aplicacion", "BoxView Backend",
                "estado", "OK"
        );
    }
}
