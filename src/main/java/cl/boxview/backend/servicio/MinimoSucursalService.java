package cl.boxview.backend.servicio;
import cl.boxview.backend.persistencia.entidad.MinimoSucursalEntity;
import cl.boxview.backend.persistencia.repositorio.MinimoSucursalRepository;
import cl.boxview.backend.persistencia.repositorio.ProductoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.Objects;
@Service
public class MinimoSucursalService {
    public record Minimo(Long productoId,int minimo) {}
    private final MinimoSucursalRepository repo;
    private final ProductoRepository productos;
    public MinimoSucursalService(MinimoSucursalRepository repo,ProductoRepository productos){this.repo=repo;this.productos=productos;}
    private void autorizar(Long sid, ActorAutorizado a,boolean escritura) {
        if(a==null || sid==null || sid<=0 || (escritura && a.rol()!=RolOperativo.ADMIN_SUCURSAL) || (a.rol()!=RolOperativo.GERENCIA && !Objects.equals(a.sucursalId(),sid)))
            throw new PermisoDenegadoException("No tienes permiso sobre esta sucursal");
    }
    @Transactional(readOnly=true) public List<Minimo> listar(Long sid,ActorAutorizado a){
        autorizar(sid,a,false);return repo.findBySucursalId(sid).stream().map(m->new Minimo(m.getProductoId(),m.getMinimo())).toList();
    }
    @Transactional public void guardar(Long sid,Long pid,Integer valor,ActorAutorizado a){
        autorizar(sid,a,true);
        if(valor==null || valor<0 || valor>100000) throw new ReglaNegocioException("Mínimo fuera de rango");
        var p=productos.findById(pid).orElseThrow(()->new RecursoNoEncontradoException("Producto no encontrado"));
        if(!p.isActivo() || p.isPendienteCatalogo()) throw new ReglaNegocioException("Producto no disponible");
        var m=repo.findBySucursalIdAndProductoId(sid,pid).orElseGet(()->new MinimoSucursalEntity(sid,pid,valor));
        m.setMinimo(valor);repo.saveAndFlush(m);
    }
    @Transactional public void restaurar(Long sid,Long pid,ActorAutorizado a){autorizar(sid,a,true);repo.findBySucursalIdAndProductoId(sid,pid).ifPresent(repo::delete);}
}
