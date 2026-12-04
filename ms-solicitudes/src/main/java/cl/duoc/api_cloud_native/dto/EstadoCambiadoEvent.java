package cl.duoc.api_cloud_native.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.*;

import java.time.Instant;

/**
 * Contrato del topico mesatech.solicitud.estado  (key = solicitudId).
 * Permite identificar el estado anterior y el nuevo de la solicitud.
 */
public record EstadoCambiadoEvent(

        @NotBlank(message = "es obligatorio")
        @Pattern(regexp = "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$",
                message = "debe ser un UUID")
        String eventId,

        @NotBlank(message = "es obligatorio")
        @Pattern(regexp = "^SOLICITUD_ESTADO_CAMBIADO$", message = "debe ser SOLICITUD_ESTADO_CAMBIADO")
        String tipoEvento,

        @NotNull(message = "es obligatorio")
        @Positive(message = "debe ser mayor que 0")
        Long solicitudId,

        @NotNull(message = "es obligatoria")
        Instant fechaEvento,

        @NotBlank(message = "es obligatorio")
        @Pattern(regexp = "^(CREADA|EN_PROCESO|RESUELTA|CERRADA)$",
                message = "debe ser CREADA, EN_PROCESO, RESUELTA o CERRADA")
        String estadoAnterior,

        @NotBlank(message = "es obligatorio")
        @Pattern(regexp = "^(CREADA|EN_PROCESO|RESUELTA|CERRADA)$",
                message = "debe ser CREADA, EN_PROCESO, RESUELTA o CERRADA")
        String estadoNuevo
) {
    public static final String TIPO = "SOLICITUD_ESTADO_CAMBIADO";

    /** Un cambio de estado real: el nuevo debe ser distinto del anterior. */
    @JsonIgnore
    @AssertTrue(message = "estadoNuevo debe ser distinto de estadoAnterior")
    public boolean isCambioReal() {
        return estadoAnterior == null || !estadoAnterior.equals(estadoNuevo);
    }
}
