package cl.duoc.api_cloud_native.service;

import cl.duoc.api_cloud_native.dto.EstadoCambiadoEvent;
import cl.duoc.api_cloud_native.entity.HistorialEstado;
import cl.duoc.api_cloud_native.kafka.RegistroKafka;
import cl.duoc.api_cloud_native.repository.HistorialEstadoRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.util.Set;

/**
 * Regla "una solicitud cambia de estado":
 *   pasa a RESUELTA o CERRADA -> SALIO_DE_ATENCION
 *   cualquier otro cambio     -> EN_SEGUIMIENTO
 * Se guarda el estado anterior y el nuevo.
 */
@Service
public class HistorialEstadoService {

    public static final String SALIO_DE_ATENCION = "SALIO_DE_ATENCION";
    public static final String EN_SEGUIMIENTO = "EN_SEGUIMIENTO";
    private static final Set<String> ESTADOS_DE_SALIDA = Set.of("RESUELTA", "CERRADA");

    private static final Logger log = LoggerFactory.getLogger(HistorialEstadoService.class);

    private final HistorialEstadoRepository repository;

    public HistorialEstadoService(HistorialEstadoRepository repository) {
        this.repository = repository;
    }

    public static String decidirResultado(String estadoNuevo) {
        return ESTADOS_DE_SALIDA.contains(estadoNuevo) ? SALIO_DE_ATENCION : EN_SEGUIMIENTO;
    }

    public void registrar(EstadoCambiadoEvent evento, int particion, long offset) {
        if (repository.existsByEventId(evento.eventId())) {
            duplicado(evento.eventId());
            return;
        }
        String resultado = decidirResultado(evento.estadoNuevo());
        try {
            repository.save(new HistorialEstado(evento.eventId(), evento.solicitudId(), evento.estadoAnterior(),
                    evento.estadoNuevo(), resultado, evento.fechaEvento(), particion, offset));
        } catch (DataIntegrityViolationException e) {
            duplicado(evento.eventId());
            return;
        }
        RegistroKafka.resultado("GUARDADO_" + resultado);
        log.info("[HISTORIAL] solicitudId={} {} -> {} = {} (guardado en RDS Solicitudes)",
                evento.solicitudId(), evento.estadoAnterior(), evento.estadoNuevo(), resultado);
    }

    private void duplicado(String eventId) {
        RegistroKafka.resultado("DUPLICADO_IGNORADO");
        log.info("[DUPLICADO] eventId={} ya procesado: no se vuelve a escribir", eventId);
    }
}
