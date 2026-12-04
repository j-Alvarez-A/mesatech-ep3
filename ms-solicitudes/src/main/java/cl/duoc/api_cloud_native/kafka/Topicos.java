package cl.duoc.api_cloud_native.kafka;

/**
 * Topicos y grupos de consumidores de la EP3.
 * Cada topico de negocio tiene exactamente 3 particiones (creados en la EC2 D).
 */
public final class Topicos {

    private Topicos() { }

    // Topicos de negocio (un hecho = un topico)
    public static final String SOLICITUD_CREADA = "mesatech.solicitud.creada";
    public static final String SOLICITUD_ESTADO = "mesatech.solicitud.estado";
    public static final String PRIORIDAD_NOMBRE = "mesatech.prioridad.nombre";

    // Topico auxiliar: destino de los eventos rechazados (3 particiones)
    public static final String RECHAZADOS = "mesatech.eventos.rechazados";

    // Grupos de consumidores: uno por topico para medir el lag por separado
    public static final String GRUPO_SEGUIMIENTO = "grupo-seguimiento";
    public static final String GRUPO_HISTORIAL = "grupo-historial";
    public static final String GRUPO_REVISION_PRIORIDAD = "grupo-revision-prioridad";

    public static final int PARTICIONES = 3;
}
