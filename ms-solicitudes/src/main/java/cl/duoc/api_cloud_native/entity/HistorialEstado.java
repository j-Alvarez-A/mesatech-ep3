package cl.duoc.api_cloud_native.entity;

import jakarta.persistence.*;
import lombok.Getter;

import java.time.Instant;

/** Historial de cambios de estado: SALIO_DE_ATENCION o EN_SEGUIMIENTO. */
@Getter
@Entity
@Table(name = "historial_estado_solicitud")
public class HistorialEstado {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, unique = true, length = 36)
    private String eventId;

    @Column(name = "solicitud_id", nullable = false)
    private Long solicitudId;

    @Column(name = "estado_anterior", nullable = false, length = 20)
    private String estadoAnterior;

    @Column(name = "estado_nuevo", nullable = false, length = 20)
    private String estadoNuevo;

    @Column(nullable = false, length = 20)
    private String resultado;

    @Column(name = "fecha_evento", nullable = false)
    private Instant fechaEvento;

    @Column(name = "fecha_registro", nullable = false)
    private Instant fechaRegistro;

    @Column(name = "kafka_particion", nullable = false)
    private Integer kafkaParticion;

    @Column(name = "kafka_offset", nullable = false)
    private Long kafkaOffset;

    protected HistorialEstado() { }

    public HistorialEstado(String eventId, Long solicitudId, String estadoAnterior, String estadoNuevo,
                           String resultado, Instant fechaEvento, Integer kafkaParticion, Long kafkaOffset) {
        this.eventId = eventId;
        this.solicitudId = solicitudId;
        this.estadoAnterior = estadoAnterior;
        this.estadoNuevo = estadoNuevo;
        this.resultado = resultado;
        this.fechaEvento = fechaEvento;
        this.fechaRegistro = Instant.now();
        this.kafkaParticion = kafkaParticion;
        this.kafkaOffset = kafkaOffset;
    }

}
