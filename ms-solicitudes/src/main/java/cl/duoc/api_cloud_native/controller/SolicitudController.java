package cl.duoc.api_cloud_native.controller;

import cl.duoc.api_cloud_native.dto.EstadoCambiadoEvent;
import cl.duoc.api_cloud_native.dto.SolicitudCreadaEvent;
import cl.duoc.api_cloud_native.entity.CategoriaLocal;
import cl.duoc.api_cloud_native.entity.Solicitud;
import cl.duoc.api_cloud_native.kafka.EventoPublisher;
import cl.duoc.api_cloud_native.kafka.Topicos;
import cl.duoc.api_cloud_native.repository.CategoriaLocalRepository;
import cl.duoc.api_cloud_native.repository.HistorialEstadoRepository;
import cl.duoc.api_cloud_native.repository.SeguimientoSolicitudRepository;
import cl.duoc.api_cloud_native.repository.SolicitudRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.*;

@RestController
@RequestMapping("/v1/solicitudes")
public class SolicitudController {

    /** Transiciones de estado permitidas (EP1: RESUELTA solo desde EN_PROCESO; EP3: CERRADA). */
    private static final Map<String, Set<String>> TRANSICIONES = Map.of(
            "CREADA", Set.of("EN_PROCESO", "CERRADA"),
            "EN_PROCESO", Set.of("RESUELTA", "CERRADA"),
            "RESUELTA", Set.of("CERRADA", "EN_PROCESO"),   // EN_PROCESO = reabrir
            "CERRADA", Set.of()
    );

    private final SolicitudRepository solicitudRepository;
    private final CategoriaLocalRepository categoriaLocalRepository;
    private final SeguimientoSolicitudRepository seguimientoRepository;
    private final HistorialEstadoRepository historialRepository;
    private final EventoPublisher publisher;

    public SolicitudController(SolicitudRepository solicitudRepository,
                               CategoriaLocalRepository categoriaLocalRepository,
                               SeguimientoSolicitudRepository seguimientoRepository,
                               HistorialEstadoRepository historialRepository,
                               EventoPublisher publisher) {
        this.solicitudRepository = solicitudRepository;
        this.categoriaLocalRepository = categoriaLocalRepository;
        this.seguimientoRepository = seguimientoRepository;
        this.historialRepository = historialRepository;
        this.publisher = publisher;
    }

    // 1. Crear solicitud (POST /v1/solicitudes)
    //    EP2: la categoria debe existir en la COPIA LOCAL (categoria_local) de RDS Solicitudes.
    //    EP3: al guardar se publica SOLICITUD_CREADA en mesatech.solicitud.creada (key = id).
    @PostMapping
    public ResponseEntity<?> crearSolicitud(@RequestBody Solicitud solicitud) {
        Optional<CategoriaLocal> categoria = Optional.empty();

        if (solicitud.getCategoriaId() != null) {
            categoria = categoriaLocalRepository.findById(solicitud.getCategoriaId());
        } else if (solicitud.getCategoria() != null && !solicitud.getCategoria().isBlank()) {
            // compatibilidad EP1: si solo llega el nombre, se busca por nombre en la copia local
            categoria = categoriaLocalRepository.findFirstByNombreIgnoreCase(solicitud.getCategoria().trim());
        }

        if (categoria.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of(
                    "error", "La categoria no esta disponible en Solicitudes. "
                            + "Si se acaba de crear, espere unos segundos a que se procese el evento."));
        }
        if (solicitud.getPrioridad() == null || solicitud.getPrioridad().isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Debe indicar la prioridad"));
        }

        solicitud.setId(null);
        solicitud.setEstado(null); // siempre parte en CREADA (@PrePersist)
        solicitud.setCategoriaId(categoria.get().getCategoriaId());
        solicitud.setCategoria(categoria.get().getNombre());
        solicitud.setPrioridad(solicitud.getPrioridad().trim());

        Solicitud nueva = solicitudRepository.save(solicitud);

        // Operacion de negocio exitosa -> evento (despues de confirmar la fila en RDS)
        SolicitudCreadaEvent evento = new SolicitudCreadaEvent(
                UUID.randomUUID().toString(), SolicitudCreadaEvent.TIPO, nueva.getId(),
                Instant.now(), nueva.getPrioridad(), nueva.getCategoriaId());
        publisher.publicar(Topicos.SOLICITUD_CREADA, String.valueOf(nueva.getId()), evento.eventId(), evento);

        return ResponseEntity.status(HttpStatus.CREATED).body(nueva);
    }

    // 2. Listar todas las solicitudes (GET /v1/solicitudes)
    @GetMapping
    public List<Solicitud> listarTodas() {
        return solicitudRepository.findAll();
    }

    // 3. Listar solicitudes del usuario autenticado (GET /v1/solicitudes/mias?usuario=correo)
    @GetMapping("/mias")
    public List<Solicitud> listarPorUsuario(@RequestParam String usuario) {
        return solicitudRepository.findByUsuarioSolicitante(usuario);
    }

    // 4. Cambiar estado (PUT /v1/solicitudes/{id}/estado)
    //    EP3: al guardar se publica SOLICITUD_ESTADO_CAMBIADO en mesatech.solicitud.estado (key = id).
    @PutMapping("/{id}/estado")
    public ResponseEntity<?> actualizarEstado(@PathVariable Long id, @RequestBody Map<String, String> body) {
        Optional<Solicitud> optSolicitud = solicitudRepository.findById(id);

        if (optSolicitud.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "Solicitud no encontrada"));
        }

        String nuevoEstado = body.get("estado");
        if (nuevoEstado == null || nuevoEstado.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Debe indicar el nuevo estado"));
        }
        nuevoEstado = nuevoEstado.trim().toUpperCase();
        if (!TRANSICIONES.containsKey(nuevoEstado)) {
            return ResponseEntity.badRequest().body(Map.of(
                    "error", "Estado desconocido. Use CREADA, EN_PROCESO, RESUELTA o CERRADA"));
        }

        Solicitud solicitud = optSolicitud.get();
        String estadoAnterior = solicitud.getEstado();

        // Regla de negocio EP1: no puede pasar a RESUELTA si antes no esta EN_PROCESO
        if ("RESUELTA".equals(nuevoEstado) && !"EN_PROCESO".equals(estadoAnterior)) {
            return ResponseEntity.badRequest().body(Map.of("error",
                    "Regla de negocio violada: Para marcar como RESUELTA, debe estar previamente EN_PROCESO"));
        }
        if (!TRANSICIONES.getOrDefault(estadoAnterior, Set.of()).contains(nuevoEstado)) {
            return ResponseEntity.badRequest().body(Map.of("error",
                    "Transicion no permitida: " + estadoAnterior + " -> " + nuevoEstado));
        }

        solicitud.setEstado(nuevoEstado);
        solicitudRepository.save(solicitud);

        EstadoCambiadoEvent evento = new EstadoCambiadoEvent(
                UUID.randomUUID().toString(), EstadoCambiadoEvent.TIPO, solicitud.getId(),
                Instant.now(), estadoAnterior, nuevoEstado);
        publisher.publicar(Topicos.SOLICITUD_ESTADO, String.valueOf(solicitud.getId()), evento.eventId(), evento);

        return ResponseEntity.ok(solicitud);
    }

    // 5. Evidencia EP3: resultados de seguimiento e historial de una solicitud (GET /v1/solicitudes/{id}/seguimiento)
    @GetMapping("/{id}/seguimiento")
    public ResponseEntity<?> seguimiento(@PathVariable Long id) {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("solicitudId", id);
        r.put("atencion", seguimientoRepository.findBySolicitudIdOrderByIdAsc(id));
        r.put("historialEstados", historialRepository.findBySolicitudIdOrderByIdAsc(id));
        return ResponseEntity.ok(r);
    }
}
