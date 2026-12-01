package cl.boxview.backend.seguridad;

/**
 * Archivo de compatibilidad de la transición desde el paso 6.
 * Ya NO es un bean Spring ni acepta cabeceras X-Demo-*.
 * Se mantiene para neutralizar la antigua clase al copiar el ZIP sobre el proyecto anterior.
 */
@Deprecated(forRemoval = true)
public final class ActorLocalDemoResolver {
    private ActorLocalDemoResolver() { }
}
