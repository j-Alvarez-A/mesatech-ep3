package cl.duoc.api_cloud_native.listener;

import cl.duoc.api_cloud_native.dto.EstadoCambiadoEvent;
import cl.duoc.api_cloud_native.dto.SolicitudCreadaEvent;
import cl.duoc.api_cloud_native.kafka.DatosInvalidosException;
import cl.duoc.api_cloud_native.kafka.RegistroKafka;
import cl.duoc.api_cloud_native.kafka.Topicos;
import cl.duoc.api_cloud_native.service.HistorialEstadoService;
import cl.duoc.api_cloud_native.service.SeguimientoService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

/**
 * Consumidores Kafka de ms-solicitudes.
 * El DTO llega tipado y validado (@Valid) ANTES de aplicar la regla del service.
 * Concurrencia configurable: 3 hilos = 3 particiones leidas en paralelo.
 */
@Component
public class SolicitudEventosListener {

    private static final Logger log = LoggerFactory.getLogger(SolicitudEventosListener.class);

    private final SeguimientoService seguimientoService;
    private final HistorialEstadoService historialService;

    /** Demora artificial por evento (solo para reproducir el incidente de lag). 0 = sin demora. */
    @Value("${app.kafka.demora-ms.estado:0}")
    private long demoraEstadoMs;

    public SolicitudEventosListener(SeguimientoService seguimientoService,
                                    HistorialEstadoService historialService) {
        this.seguimientoService = seguimientoService;
        this.historialService = historialService;
    }

    @KafkaListener(id = "listener-solicitud-creada",
            topics = Topicos.SOLICITUD_CREADA,
            groupId = Topicos.GRUPO_SEGUIMIENTO,
            concurrency = "${app.kafka.concurrency.creada:3}")
    public void onSolicitudCreada(@Payload @Valid SolicitudCreadaEvent evento,
                                  @Header(KafkaHeaders.RECEIVED_PARTITION) int particion,
                                  @Header(KafkaHeaders.OFFSET) long offset,
                                  @Header(name = KafkaHeaders.RECEIVED_KEY, required = false) String key) {
        RegistroKafka.contexto(Topicos.GRUPO_SEGUIMIENTO, Topicos.SOLICITUD_CREADA, particion, offset, key,
                evento.eventId());
        try {
            log.info("[RECIBIDO] topico={} particion={} offset={} key={}",
                    Topicos.SOLICITUD_CREADA, particion, offset, key);
            verificarKey(key, evento.solicitudId());
            seguimientoService.registrar(evento, particion, offset);
        } finally {
            RegistroKafka.limpiar();
        }
    }

    @KafkaListener(id = "listener-solicitud-estado",
            topics = Topicos.SOLICITUD_ESTADO,
            groupId = Topicos.GRUPO_HISTORIAL,
            concurrency = "${app.kafka.concurrency.estado:3}")
    public void onEstadoCambiado(@Payload @Valid EstadoCambiadoEvent evento,
                                 @Header(KafkaHeaders.RECEIVED_PARTITION) int particion,
                                 @Header(KafkaHeaders.OFFSET) long offset,
                                 @Header(name = KafkaHeaders.RECEIVED_KEY, required = false) String key)
            throws InterruptedException {
        RegistroKafka.contexto(Topicos.GRUPO_HISTORIAL, Topicos.SOLICITUD_ESTADO, particion, offset, key,
                evento.eventId());
        try {
            log.info("[RECIBIDO] topico={} particion={} offset={} key={}",
                    Topicos.SOLICITUD_ESTADO, particion, offset, key);
            verificarKey(key, evento.solicitudId());
            if (demoraEstadoMs > 0) {
                Thread.sleep(demoraEstadoMs);   // simula un procesamiento lento (incidente de lag)
            }
            historialService.registrar(evento, particion, offset);
        } finally {
            RegistroKafka.limpiar();
        }
    }

    /** La key debe ser el id de la entidad: asi todos sus eventos van a la misma particion. */
    private void verificarKey(String key, Long solicitudId) {
        if (key == null || !key.equals(String.valueOf(solicitudId))) {
            throw new DatosInvalidosException("key",
                    "la key '" + key + "' no corresponde a solicitudId " + solicitudId);
        }
    }
}
