package cl.duoc.api_cloud_native.kafka;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.util.concurrent.TimeUnit;

/**
 * Productor comun. Publica el DTO como JSON con la key de la entidad
 * (misma key => misma particion => orden garantizado por entidad).
 * Espera la confirmacion del broker (acks=all) y registra ENVIO_CONFIRMADO o ENVIO_FALLIDO.
 * Reintento acotado del productor: delivery.timeout.ms=10000 (application.properties).
 */
@Component
public class EventoPublisher {

    private static final Logger log = LoggerFactory.getLogger(EventoPublisher.class);
    private static final long ESPERA_CONFIRMACION_SEG = 12;

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final JsonMapper mapper;

    public EventoPublisher(KafkaTemplate<String, String> kafkaTemplate, JsonMapper mapper) {
        this.kafkaTemplate = kafkaTemplate;
        this.mapper = mapper;
    }

    /** @return true si el broker confirmo la escritura */
    public boolean publicar(String topico, String key, String eventId, Object evento) {
        RegistroKafka.contexto(null, topico, null, null, key, eventId);
        try {
            String json = mapper.writeValueAsString(evento);
            SendResult<String, String> r = kafkaTemplate.send(topico, key, json)
                    .get(ESPERA_CONFIRMACION_SEG, TimeUnit.SECONDS);
            RegistroKafka.contexto(null, null, r.getRecordMetadata().partition(),
                    r.getRecordMetadata().offset(), null, null);
            RegistroKafka.resultado("ENVIO_CONFIRMADO");
            log.info("[KAFKA ENVIADO] topico={} particion={} offset={} key={} eventId={}",
                    topico, r.getRecordMetadata().partition(), r.getRecordMetadata().offset(), key, eventId);
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return fallo(topico, key, eventId, e);
        } catch (Exception e) {
            return fallo(topico, key, eventId, e);
        } finally {
            RegistroKafka.limpiar();
        }
    }

    private boolean fallo(String topico, String key, String eventId, Exception e) {
        Throwable causa = e.getCause() != null ? e.getCause() : e;
        RegistroKafka.resultado("ENVIO_FALLIDO");
        RegistroKafka.rechazo("-", causa.getClass().getSimpleName() + ": " + causa.getMessage());
        log.error("[KAFKA FALLO] topico={} key={} eventId={} motivo={}",
                topico, key, eventId, causa.getMessage());
        return false;
    }
}
