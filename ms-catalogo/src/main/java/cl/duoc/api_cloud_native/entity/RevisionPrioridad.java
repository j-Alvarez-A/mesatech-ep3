package cl.duoc.api_cloud_native.entity;

import jakarta.persistence.*;

import java.time.Instant;

/** Resultado de la regla "cambia el nombre de una prioridad". */
@Entity
@Table(name = "revision_prioridad")
public class RevisionPrioridad {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, unique = true, length = 36)
    private String eventId;

    @Column(name = "prioridad_id", nullable = false)
    private Long prioridadId;

    @Column(name = "nombre_anterior", nullable = false, length = 50)
    private String nombreAnterior;

    @Column(name = "nombre_nuevo", nullable = false, length = 50)
    private String nombreNuevo;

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

    protected RevisionPrioridad() { }

    public RevisionPrioridad(String eventId, Long prioridadId, String nombreAnterior, String nombreNuevo,
                             String resultado, Instant fechaEvento, Integer kafkaParticion, Long kafkaOffset) {
        this.eventId = eventId;
        this.prioridadId = prioridadId;
        this.nombreAnterior = nombreAnterior;
        this.nombreNuevo = nombreNuevo;
        this.resultado = resultado;
        this.fechaEvento = fechaEvento;
        this.fechaRegistro = Instant.now();
        this.kafkaParticion = kafkaParticion;
        this.kafkaOffset = kafkaOffset;
    }

    public Long getId() { return id; }
    public String getEventId() { return eventId; }
    public Long getPrioridadId() { return prioridadId; }
    public String getNombreAnterior() { return nombreAnterior; }
    public String getNombreNuevo() { return nombreNuevo; }
    public String getResultado() { return resultado; }
    public Instant getFechaEvento() { return fechaEvento; }
    public Instant getFechaRegistro() { return fechaRegistro; }
    public Integer getKafkaParticion() { return kafkaParticion; }
    public Long getKafkaOffset() { return kafkaOffset; }
}
