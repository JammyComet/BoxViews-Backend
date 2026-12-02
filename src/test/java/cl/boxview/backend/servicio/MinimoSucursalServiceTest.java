package cl.boxview.backend.servicio;

import cl.boxview.backend.persistencia.entidad.MinimoSucursalEntity;
import cl.boxview.backend.persistencia.entidad.ProductoEntity;
import cl.boxview.backend.persistencia.repositorio.MinimoSucursalRepository;
import cl.boxview.backend.persistencia.repositorio.ProductoRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import java.util.List;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Prueba unitaria de la capa de servicio; los repositorios se simulan con Mockito. */
class MinimoSucursalServiceTest {
    private final MinimoSucursalRepository minimos = mock(MinimoSucursalRepository.class);
    private final ProductoRepository productos = mock(ProductoRepository.class);
    private final MinimoSucursalService service = new MinimoSucursalService(minimos, productos);
    private final ActorAutorizado admin = new ActorAutorizado(1L,1L,RolOperativo.ADMIN_SUCURSAL);
    private final ActorAutorizado otro = new ActorAutorizado(2L,2L,RolOperativo.ADMIN_SUCURSAL);
    private final ActorAutorizado operador = new ActorAutorizado(3L,1L,RolOperativo.OPERADOR_BODEGA);
    private final ActorAutorizado gerencia = new ActorAutorizado(4L,null,RolOperativo.GERENCIA);
    private ProductoEntity disponible() {
        var p = new ProductoEntity("ROP-001","Polera","Vestuario",5,1L);
        p.setPendienteCatalogo(false);
        return p;
    }
    @Test void creaMinimoDeSucursal() {
        when(productos.findById(9L)).thenReturn(Optional.of(disponible()));
        when(minimos.findBySucursalIdAndProductoId(1L,9L)).thenReturn(Optional.empty());
        service.guardar(1L,9L,8,admin);
        var captor = ArgumentCaptor.forClass(MinimoSucursalEntity.class);
        verify(minimos).saveAndFlush(captor.capture());
        assertEquals(9L,captor.getValue().getProductoId());
        assertEquals(8,captor.getValue().getMinimo());
    }
    @Test void actualizaMinimoExistente() {
        var m = new MinimoSucursalEntity(1L,9L,3);
        when(productos.findById(9L)).thenReturn(Optional.of(disponible()));
        when(minimos.findBySucursalIdAndProductoId(1L,9L)).thenReturn(Optional.of(m));
        service.guardar(1L,9L,0,admin);
        assertEquals(0,m.getMinimo());
        verify(minimos).saveAndFlush(same(m));
    }
    @Test void noPermiteEscribirEnOtraSucursalNiComoOperador() {
        assertThrows(PermisoDenegadoException.class, () -> service.guardar(1L,9L,8,otro));
        assertThrows(PermisoDenegadoException.class, () -> service.guardar(1L,9L,8,operador));
        assertThrows(PermisoDenegadoException.class, () -> service.guardar(1L,9L,8,gerencia));
        assertThrows(PermisoDenegadoException.class, () -> service.restaurar(1L,9L,null));
        verifyNoInteractions(minimos,productos);
    }
    @Test void rechazaMinimosFueraDeRangoAntesDePersistir() {
        for (Integer valor : new Integer[]{null,-1,100001}) {
            assertThrows(ReglaNegocioException.class, () -> service.guardar(1L,9L,valor,admin));
        }
        verifyNoInteractions(minimos,productos);
    }
    @Test void productoInexistenteNoModificaMinimos() {
        when(productos.findById(9L)).thenReturn(Optional.empty());
        assertThrows(RecursoNoEncontradoException.class, () -> service.guardar(1L,9L,8,admin));
        verifyNoInteractions(minimos);
    }
    @Test void productosInactivosYPendientesNoAdmitenMinimo() {
        var p = disponible(); p.setActivo(false);
        when(productos.findById(9L)).thenReturn(Optional.of(p));
        assertThrows(ReglaNegocioException.class, () -> service.guardar(1L,9L,8,admin));
        p.setActivo(true); p.setPendienteCatalogo(true);
        assertThrows(ReglaNegocioException.class, () -> service.guardar(1L,9L,8,admin));
        verifyNoInteractions(minimos);
    }
    @Test void lecturaDeGerenciaYOperadorRespetaSucursal() {
        when(minimos.findBySucursalId(1L)).thenReturn(List.of(new MinimoSucursalEntity(1L,9L,8)));
        assertEquals(List.of(new MinimoSucursalService.Minimo(9L,8)),service.listar(1L,gerencia));
        assertEquals(8,service.listar(1L,operador).getFirst().minimo());
        assertThrows(PermisoDenegadoException.class, () -> service.listar(2L,operador));
        assertThrows(PermisoDenegadoException.class, () -> service.listar(0L,admin));
        verify(minimos,times(2)).findBySucursalId(1L);
    }
    @Test void restaurarEliminaSoloMinimoEspecifico() {
        var m = new MinimoSucursalEntity(1L,9L,8);
        when(minimos.findBySucursalIdAndProductoId(1L,9L)).thenReturn(Optional.of(m));
        when(minimos.findBySucursalIdAndProductoId(1L,10L)).thenReturn(Optional.empty());
        service.restaurar(1L,9L,admin);
        service.restaurar(1L,10L,admin);
        verify(minimos).delete(m);
        verifyNoMoreInteractions(productos);
    }
}
