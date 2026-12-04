package cl.duoc.api_cloud_native.kafka;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.support.KafkaNull;
import org.springframework.kafka.support.converter.MessagingMessageConverter;
import org.springframework.messaging.converter.MessageConversionException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.lang.reflect.Type;

/**
 * Convierte el valor (String JSON) del registro al DTO tipado que declara el listener.
 * Si el JSON no se puede convertir al contrato se lanza MessageConversionException,
 * que el DefaultErrorHandler NO reintenta: el evento va a mesatech.eventos.rechazados.
 */
public class JsonRecordMessageConverter extends MessagingMessageConverter {

    private final JsonMapper mapper;

    public JsonRecordMessageConverter(JsonMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    protected Object extractAndConvertValue(ConsumerRecord<?, ?> record, Type type) {
        Object valor = record.value();
        if (valor == null) {
            return KafkaNull.INSTANCE;
        }
        if (type == null || String.class.equals(type) || !(valor instanceof String json)) {
            return valor;
        }
        try {
            return mapper.readValue(json, mapper.getTypeFactory().constructType(type));
        } catch (JacksonException e) {
            throw new MessageConversionException(
                    "JSON no convertible a " + type.getTypeName() + ": " + e.getOriginalMessage(), e);
        }
    }
}
