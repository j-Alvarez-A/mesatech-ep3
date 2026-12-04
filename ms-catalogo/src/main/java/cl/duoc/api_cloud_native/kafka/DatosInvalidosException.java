package cl.duoc.api_cloud_native.kafka;

/**
 * Dato que infringe el contrato y que la anotacion no puede expresar
 * (por ejemplo, una key que no corresponde a la entidad del evento).
 * No se reintenta: va directo al topico de rechazados.
 */
public class DatosInvalidosException extends RuntimeException {

    private final String campo;

    public DatosInvalidosException(String campo, String motivo) {
        super(motivo);
        this.campo = campo;
    }

    public String getCampo() {
        return campo;
    }
}
