package cl.duoc.api_cloud_native.service;

import cl.duoc.api_cloud_native.dto.SolicitudCreadaEvent;
import cl.duoc.api_cloud_native.entity.SeguimientoSolicitud;
import cl.duoc.api_cloud_native.kafka.RegistroKafka;
import cl.duoc.api_cloud_native.repository.SeguimientoSolicitudRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

/**
 * Regla "se crea una solicitud":
 *   prioridad ALTA          -> atencion PREFERENTE
 *   cualquier otra valida   -> atencion NORMAL
 */
@Service
public class SeguimientoService {

    public static final String PREFERENTE = "PREFERENTE";
    public static final String NORMAL = "NORMAL";

    private static final Logger log = LoggerFactory.getLogger(SeguimientoService.class);

    private final SeguimientoSolicitudRepository repository;

    public SeguimientoService(SeguimientoSolicitudRepository repository) {
        this.repository = repository;
    }

    public static String decidirAtencion(String prioridad) {
        return "ALTA".equalsIgnoreCase(prioridad.trim()) ? PREFERENTE : NORMAL;
    }

    public void registrar(SolicitudCreadaEvent evento, int particion, long offset) {
        if (repository.existsByEventId(evento.eventId())) {
            duplicado(evento.eventId());
            return;
        }
        String atencion = decidirAtencion(evento.prioridad());
        try {
            // save sin transaccion externa: al volver, la fila ya esta confirmada en RDS
            repository.save(new SeguimientoSolicitud(evento.eventId(), evento.solicitudId(),
                    evento.prioridad().trim(), atencion, evento.fechaEvento(), particion, offset));
        } catch (DataIntegrityViolationException e) {
            duplicado(evento.eventId());
            return;
        }
        RegistroKafka.resultado("GUARDADO_" + atencion);
        log.info("[SEGUIMIENTO] solicitudId={} prioridad={} -> atencion {} (guardado en RDS Solicitudes)",
                evento.solicitudId(), evento.prioridad(), atencion);
    }

    private void duplicado(String eventId) {
        RegistroKafka.resultado("DUPLICADO_IGNORADO");
        log.info("[DUPLICADO] eventId={} ya procesado: no se vuelve a escribir", eventId);
    }
}
