package cl.duoc.api_cloud_native.dto;

import jakarta.validation.constraints.*;

import java.time.Instant;

/**
 * Contrato del topico mesatech.solicitud.creada  (key = solicitudId).
 * Identifica el evento (eventId), la entidad (solicitudId), el momento (fechaEvento)
 * y el dato para decidir (prioridad). No lleva datos personales (correo del solicitante).
 */
public record SolicitudCreadaEvent(

        @NotBlank(message = "es obligatorio")
        @Pattern(regexp = "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$",
                message = "debe ser un UUID")
        String eventId,

        @NotBlank(message = "es obligatorio")
        @Pattern(regexp = "^SOLICITUD_CREADA$", message = "debe ser SOLICITUD_CREADA")
        String tipoEvento,

        @NotNull(message = "es obligatorio")
        @Positive(message = "debe ser mayor que 0")
        Long solicitudId,

        @NotNull(message = "es obligatoria")
        Instant fechaEvento,

        @NotBlank(message = "es obligatoria")
        @Size(max = 50, message = "admite hasta 50 caracteres")
        @Pattern(regexp = "^[\\p{L}][\\p{L} ]*$", message = "solo admite letras y espacios")
        String prioridad,

        @Positive(message = "debe ser mayor que 0")
        Long categoriaId
) {
    public static final String TIPO = "SOLICITUD_CREADA";
}
