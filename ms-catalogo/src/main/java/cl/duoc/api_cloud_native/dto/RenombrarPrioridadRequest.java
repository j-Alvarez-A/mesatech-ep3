package cl.duoc.api_cloud_native.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Body de PUT /v1/catalogo/{id}/nombre */
public record RenombrarPrioridadRequest(
        @NotBlank(message = "es obligatorio")
        @Size(max = 50, message = "admite hasta 50 caracteres")
        @Pattern(regexp = "^\\s*[\\p{L}][\\p{L} ]*$", message = "solo admite letras y espacios")
        String nombre
) { }
