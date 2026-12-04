package cl.duoc.api_cloud_native.kafka;

import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.TopicPartition;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.KafkaListenerConfigurer;
import org.springframework.kafka.config.KafkaListenerEndpointRegistrar;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.ConsumerRecordRecoverer;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.KafkaUtils;
import org.springframework.kafka.support.converter.RecordMessageConverter;
import org.springframework.messaging.converter.MessageConversionException;
import org.springframework.messaging.handler.annotation.support.MethodArgumentNotValidException;
import org.springframework.validation.FieldError;
import org.springframework.validation.beanvalidation.SpringValidatorAdapter;
import org.springframework.util.backoff.FixedBackOff;
import tools.jackson.databind.json.JsonMapper;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Configuracion Kafka comun:
 *  - Validacion del payload (@Valid) en los @KafkaListener.
 *  - Conversion JSON -> DTO tipado.
 *  - Manejo de errores:
 *      * datos invalidos (contrato, JSON, key)  -> sin reintento -> mesatech.eventos.rechazados
 *      * fallo transitorio (ej. RDS no responde) -> 2 reintentos cada 1 s -> mesatech.eventos.rechazados
 *    En ambos casos se registra campo y motivo, y el offset avanza (el siguiente evento se procesa).
 */
@Configuration
public class KafkaConfig implements KafkaListenerConfigurer {

    private static final Logger log = LoggerFactory.getLogger(KafkaConfig.class);
    private static final Pattern EVENT_ID = Pattern.compile("\"eventId\"\\s*:\\s*\"([^\"]{1,64})\"");

    private final jakarta.validation.Validator validator;

    public KafkaConfig(jakarta.validation.Validator validator) {
        this.validator = validator;
    }

    /* ---------- Validacion del DTO en el listener ---------- */

    @Override
    public void configureKafkaListeners(KafkaListenerEndpointRegistrar registrar) {
        registrar.setValidator(new SpringValidatorAdapter(validator));
    }

    /* ---------- Topicos (idempotente: si ya existen no se modifican) ---------- */

    @Bean
    public NewTopic topicoSolicitudCreada() {
        return TopicBuilder.name(Topicos.SOLICITUD_CREADA).partitions(Topicos.PARTICIONES).replicas(1).build();
    }

    @Bean
    public NewTopic topicoSolicitudEstado() {
        return TopicBuilder.name(Topicos.SOLICITUD_ESTADO).partitions(Topicos.PARTICIONES).replicas(1).build();
    }

    @Bean
    public NewTopic topicoPrioridadNombre() {
        return TopicBuilder.name(Topicos.PRIORIDAD_NOMBRE).partitions(Topicos.PARTICIONES).replicas(1).build();
    }

    @Bean
    public NewTopic topicoRechazados() {
        return TopicBuilder.name(Topicos.RECHAZADOS).partitions(Topicos.PARTICIONES).replicas(1).build();
    }

    /* ---------- JSON -> DTO ---------- */

    @Bean
    public RecordMessageConverter jsonRecordMessageConverter(JsonMapper mapper) {
        return new JsonRecordMessageConverter(mapper);
    }

    /* ---------- Errores: reintento acotado + destino de rechazos ---------- */

    @Bean
    public DefaultErrorHandler kafkaErrorHandler(KafkaTemplate<String, String> kafkaTemplate) {
        DeadLetterPublishingRecoverer haciaRechazados = new DeadLetterPublishingRecoverer(kafkaTemplate,
                (registro, ex) -> new TopicPartition(Topicos.RECHAZADOS, registro.partition()));

        ConsumerRecordRecoverer recuperador = (registro, ex) -> {
            registrarRechazo(registro, ex);
            haciaRechazados.accept(registro, ex);
        };

        // 2 reintentos con 1 s de espera (3 intentos en total) solo para fallos transitorios
        DefaultErrorHandler handler = new DefaultErrorHandler(recuperador, new FixedBackOff(1000L, 2L));
        handler.addNotRetryableExceptions(DatosInvalidosException.class);
        handler.setRetryListeners((registro, ex, intento) -> {
            contexto(registro);
            String[] campoMotivo = campoYMotivo(ex);
            boolean reintentable = "-".equals(campoMotivo[0]);   // dato invalido = no reintentable
            RegistroKafka.resultado("INTENTO_FALLIDO_" + intento);
            RegistroKafka.rechazo(campoMotivo[0], campoMotivo[1]);
            log.warn("[INTENTO FALLIDO] intento={} topico={} particion={} offset={} {} motivo={}",
                    intento, registro.topic(), registro.partition(), registro.offset(),
                    reintentable ? "(se reintentara en 1 s, maximo 3 intentos)" : "(dato invalido: no se reintenta)",
                    campoMotivo[1]);
            RegistroKafka.limpiar();
        });
        return handler;
    }

    private void registrarRechazo(ConsumerRecord<?, ?> registro, Exception ex) {
        contexto(registro);
        String[] campoMotivo = campoYMotivo(ex);
        boolean contrato = !"-".equals(campoMotivo[0]);
        RegistroKafka.resultado(contrato ? "RECHAZADO" : "FALLO_REINTENTOS_AGOTADOS");
        RegistroKafka.rechazo(campoMotivo[0], campoMotivo[1]);
        log.warn("[RECHAZADO] topico={} particion={} offset={} key={} campo={} motivo={} destino={}",
                registro.topic(), registro.partition(), registro.offset(), registro.key(),
                campoMotivo[0], campoMotivo[1], Topicos.RECHAZADOS);
        RegistroKafka.limpiar();
    }

    private void contexto(ConsumerRecord<?, ?> registro) {
        String eventId = null;
        if (registro.value() instanceof String json) {
            Matcher m = EVENT_ID.matcher(json);
            if (m.find()) {
                eventId = m.group(1);
            }
        }
        RegistroKafka.contexto(KafkaUtils.getConsumerGroupId(), registro.topic(), registro.partition(),
                registro.offset(), registro.key() == null ? null : String.valueOf(registro.key()), eventId);
    }

    /** Busca en la cadena de causas el campo y el motivo del rechazo. */
    static String[] campoYMotivo(Throwable ex) {
        for (Throwable t = ex; t != null; t = t.getCause()) {
            if (t instanceof MethodArgumentNotValidException manv
                    && manv.getBindingResult() != null && manv.getBindingResult().hasErrors()) {
                String campos = manv.getBindingResult().getFieldErrors().stream()
                        .map(FieldError::getField).distinct().collect(Collectors.joining(","));
                String motivos = manv.getBindingResult().getAllErrors().stream()
                        .map(e -> (e instanceof FieldError fe ? fe.getField() + ": " : "")
                                + e.getDefaultMessage()
                                + (e instanceof FieldError fe2 ? " (valor=" + fe2.getRejectedValue() + ")" : ""))
                        .collect(Collectors.joining("; "));
                return new String[]{campos.isEmpty() ? "payload" : campos, motivos};
            }
            if (t instanceof DatosInvalidosException d) {
                return new String[]{d.getCampo(), d.getMessage()};
            }
            if (t instanceof MessageConversionException) {
                return new String[]{"payload", t.getMessage()};
            }
        }
        return new String[]{"-", raiz(ex).getClass().getSimpleName() + ": " + raiz(ex).getMessage()};
    }

    private static Throwable raiz(Throwable ex) {
        Throwable t = ex;
        while (t.getCause() != null && t.getCause() != t) {
            t = t.getCause();
        }
        return t;
    }
}
