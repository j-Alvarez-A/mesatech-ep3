package cl.duoc.api_cloud_native.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.*;

import java.time.Instant;

/**
 * Contrato del topico mesatech.prioridad.nombre  (key = prioridadId).
 * Lleva el nombre anterior y el nuevo para decidir si es revision o correccion de formato.
 */
public record PrioridadRenombradaEvent(

        @NotBlank(message = "es obligatorio")
        @Pattern(regexp = "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$",
                message = "debe ser un UUID")
        String eventId,

        @NotBlank(message = "es obligatorio")
        @Pattern(regexp = "^PRIORIDAD_RENOMBRADA$", message = "debe ser PRIORIDAD_RENOMBRADA")
        String tipoEvento,

        @NotNull(message = "es obligatorio")
        @Positive(message = "debe ser mayor que 0")
        Long prioridadId,

        @NotNull(message = "es obligatoria")
        Instant fechaEvento,

        @NotBlank(message = "es obligatorio")
        @Size(max = 50, message = "admite hasta 50 caracteres")
        String nombreAnterior,

        @NotBlank(message = "es obligatorio")
        @Size(max = 50, message = "admite hasta 50 caracteres")
        @Pattern(regexp = "^\\s*[\\p{L}][\\p{L} ]*$", message = "solo admite letras y espacios")
        String nombreNuevo
) {
    public static final String TIPO = "PRIORIDAD_RENOMBRADA";

    @JsonIgnore
    @AssertTrue(message = "nombreNuevo debe ser distinto de nombreAnterior")
    public boolean isNombreDistinto() {
        return nombreAnterior == null || !nombreAnterior.equals(nombreNuevo);
    }
}
