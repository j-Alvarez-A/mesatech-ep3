package cl.duoc.api_cloud_native.entity;

import jakarta.persistence.*;
import lombok.Getter;

import java.time.Instant;

/** Resultado de la regla "se crea una solicitud": atencion PREFERENTE o NORMAL. */
@Getter
@Entity
@Table(name = "seguimiento_solicitud")
public class SeguimientoSolicitud {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, unique = true, length = 36)
    private String eventId;

    @Column(name = "solicitud_id", nullable = false)
    private Long solicitudId;

    @Column(nullable = false, length = 50)
    private String prioridad;

    @Column(name = "tipo_atencion", nullable = false, length = 20)
    private String tipoAtencion;

    @Column(name = "fecha_evento", nullable = false)
    private Instant fechaEvento;

    @Column(name = "fecha_registro", nullable = false)
    private Instant fechaRegistro;

    @Column(name = "kafka_particion", nullable = false)
    private Integer kafkaParticion;

    @Column(name = "kafka_offset", nullable = false)
    private Long kafkaOffset;

    protected SeguimientoSolicitud() { }

    public SeguimientoSolicitud(String eventId, Long solicitudId, String prioridad, String tipoAtencion,
                                Instant fechaEvento, Integer kafkaParticion, Long kafkaOffset) {
        this.eventId = eventId;
        this.solicitudId = solicitudId;
        this.prioridad = prioridad;
        this.tipoAtencion = tipoAtencion;
        this.fechaEvento = fechaEvento;
        this.fechaRegistro = Instant.now();
        this.kafkaParticion = kafkaParticion;
        this.kafkaOffset = kafkaOffset;
    }

}
