package cl.duoc.api_cloud_native.listener;

import cl.duoc.api_cloud_native.dto.PrioridadRenombradaEvent;
import cl.duoc.api_cloud_native.kafka.DatosInvalidosException;
import cl.duoc.api_cloud_native.kafka.RegistroKafka;
import cl.duoc.api_cloud_native.kafka.Topicos;
import cl.duoc.api_cloud_native.service.RevisionPrioridadService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

/** Consumidor Kafka de ms-catalogo: revision de cambios de nombre de prioridad. */
@Component
public class PrioridadEventosListener {

    private static final Logger log = LoggerFactory.getLogger(PrioridadEventosListener.class);

    private final RevisionPrioridadService service;

    public PrioridadEventosListener(RevisionPrioridadService service) {
        this.service = service;
    }

    @KafkaListener(id = "listener-prioridad-nombre",
            topics = Topicos.PRIORIDAD_NOMBRE,
            groupId = Topicos.GRUPO_REVISION_PRIORIDAD,
            concurrency = "${app.kafka.concurrency.prioridad:3}")
    public void onPrioridadRenombrada(@Payload @Valid PrioridadRenombradaEvent evento,
                                      @Header(KafkaHeaders.RECEIVED_PARTITION) int particion,
                                      @Header(KafkaHeaders.OFFSET) long offset,
                                      @Header(name = KafkaHeaders.RECEIVED_KEY, required = false) String key) {
        RegistroKafka.contexto(Topicos.GRUPO_REVISION_PRIORIDAD, Topicos.PRIORIDAD_NOMBRE, particion, offset, key,
                evento.eventId());
        try {
            log.info("[RECIBIDO] topico={} particion={} offset={} key={}",
                    Topicos.PRIORIDAD_NOMBRE, particion, offset, key);
            if (key == null || !key.equals(String.valueOf(evento.prioridadId()))) {
                throw new DatosInvalidosException("key",
                        "la key '" + key + "' no corresponde a prioridadId " + evento.prioridadId());
            }
            service.registrar(evento, particion, offset);
        } finally {
            RegistroKafka.limpiar();
        }
    }
}
