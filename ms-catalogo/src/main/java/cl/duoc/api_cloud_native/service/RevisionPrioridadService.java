package cl.duoc.api_cloud_native.service;

import cl.duoc.api_cloud_native.Repository.RevisionPrioridadRepository;
import cl.duoc.api_cloud_native.dto.PrioridadRenombradaEvent;
import cl.duoc.api_cloud_native.entity.RevisionPrioridad;
import cl.duoc.api_cloud_native.kafka.RegistroKafka;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.util.Locale;

/**
 * Regla "cambia el nombre de una prioridad":
 *   difiere solo en mayusculas o espacios -> CORRECCION_FORMATO   (ej. "ALTA" -> "Alta", "MEDIA" -> "ME DIA")
 *   cualquier otra diferencia             -> REQUIERE_REVISION    (ej. "BAJA" -> "Urgente")
 */
@Service
public class RevisionPrioridadService {

    public static final String CORRECCION_FORMATO = "CORRECCION_FORMATO";
    public static final String REQUIERE_REVISION = "REQUIERE_REVISION";

    private static final Logger log = LoggerFactory.getLogger(RevisionPrioridadService.class);

    private final RevisionPrioridadRepository repository;

    public RevisionPrioridadService(RevisionPrioridadRepository repository) {
        this.repository = repository;
    }

    /** Quita todos los espacios y pasa a minusculas: lo que queda es el "contenido" del nombre. */
    static String normalizar(String nombre) {
        return nombre.replaceAll("\\s+", "").toLowerCase(Locale.ROOT);
    }

    public static String decidir(String anterior, String nuevo) {
        return normalizar(anterior).equals(normalizar(nuevo)) ? CORRECCION_FORMATO : REQUIERE_REVISION;
    }

    public void registrar(PrioridadRenombradaEvent evento, int particion, long offset) {
        if (repository.existsByEventId(evento.eventId())) {
            duplicado(evento.eventId());
            return;
        }
        String resultado = decidir(evento.nombreAnterior(), evento.nombreNuevo());
        try {
            repository.save(new RevisionPrioridad(evento.eventId(), evento.prioridadId(), evento.nombreAnterior(),
                    evento.nombreNuevo(), resultado, evento.fechaEvento(), particion, offset));
        } catch (DataIntegrityViolationException e) {
            duplicado(evento.eventId());
            return;
        }
        RegistroKafka.resultado("GUARDADO_" + resultado);
        log.info("[REVISION PRIORIDAD] prioridadId={} '{}' -> '{}' = {} (guardado en RDS Catalogo)",
                evento.prioridadId(), evento.nombreAnterior(), evento.nombreNuevo(), resultado);
    }

    private void duplicado(String eventId) {
        RegistroKafka.resultado("DUPLICADO_IGNORADO");
        log.info("[DUPLICADO] eventId={} ya procesado: no se vuelve a escribir", eventId);
    }
}
