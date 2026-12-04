package cl.duoc.api_cloud_native.kafka;

import org.slf4j.MDC;

import java.util.List;

/**
 * Contexto de cada log de Kafka (MDC). Con logging.structured.format.file=ecs
 * cada clave aparece como campo del JSON del archivo de operacion:
 * grupo, topico, particion, offset, key, eventId, resultado, campo, motivo.
 * No se registran tokens, contrasenas ni datos personales.
 */
public final class RegistroKafka {

    public static final String GRUPO = "grupo";
    public static final String TOPICO = "topico";
    public static final String PARTICION = "particion";
    public static final String OFFSET = "offset";
    public static final String KEY = "key";
    public static final String EVENT_ID = "eventId";
    public static final String RESULTADO = "resultado";
    public static final String CAMPO = "campo";
    public static final String MOTIVO = "motivo";

    private static final List<String> CLAVES =
            List.of(GRUPO, TOPICO, PARTICION, OFFSET, KEY, EVENT_ID, RESULTADO, CAMPO, MOTIVO);

    private RegistroKafka() { }

    public static void contexto(String grupo, String topico, Integer particion, Long offset,
                                String key, String eventId) {
        poner(GRUPO, grupo);
        poner(TOPICO, topico);
        poner(PARTICION, particion);
        poner(OFFSET, offset);
        poner(KEY, key);
        poner(EVENT_ID, eventId);
    }

    public static void resultado(String resultado) {
        poner(RESULTADO, resultado);
    }

    public static void rechazo(String campo, String motivo) {
        poner(CAMPO, campo);
        poner(MOTIVO, motivo);
    }

    public static void limpiar() {
        CLAVES.forEach(MDC::remove);
    }

    private static void poner(String clave, Object valor) {
        if (valor != null) {
            MDC.put(clave, String.valueOf(valor));
        }
    }
}
