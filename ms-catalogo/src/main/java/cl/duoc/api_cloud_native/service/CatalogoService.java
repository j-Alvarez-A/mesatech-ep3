package cl.duoc.api_cloud_native.service;

import cl.duoc.api_cloud_native.Repository.ItemCatalogoRepository;
import cl.duoc.api_cloud_native.dto.CategoriaCreadaEvent;
import cl.duoc.api_cloud_native.dto.ItemCatalogoRequest;
import cl.duoc.api_cloud_native.dto.PrioridadRenombradaEvent;
import cl.duoc.api_cloud_native.entity.ItemCatalogo;
import cl.duoc.api_cloud_native.kafka.EventoPublisher;
import cl.duoc.api_cloud_native.kafka.Topicos;
import cl.duoc.api_cloud_native.publisher.CategoriaPublisher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.UUID;

/**
 * Coordina: 1) guardar en RDS Catalogo  2) publicar el evento (solo CATEGORIA).
 * Son operaciones SEPARADAS: si la publicacion falla, la fila ya quedo guardada.
 * No hay transaccion distribuida ni outbox (fuera de alcance de la EP2).
 */
@Service
public class CatalogoService {

    private static final Logger log = LoggerFactory.getLogger(CatalogoService.class);

    private final ItemCatalogoRepository repository;
    private final CategoriaPublisher publisher;
    private final EventoPublisher eventoPublisher;

    public CatalogoService(ItemCatalogoRepository repository, CategoriaPublisher publisher,
                           EventoPublisher eventoPublisher) {
        this.repository = repository;
        this.publisher = publisher;
        this.eventoPublisher = eventoPublisher;
    }

    /** Paso 1: persistir. Se confirma (commit) antes de publicar. */
    public ItemCatalogo guardar(ItemCatalogoRequest request) {
        ItemCatalogo item = new ItemCatalogo(request.nombre().trim(), request.tipo().toUpperCase());
        ItemCatalogo guardado = repository.save(item);
        log.info("[RDS CATALOGO] guardado | id={} nombre={} tipo={}",
                guardado.getId(), guardado.getNombre(), guardado.getTipo());
        return guardado;
    }

    /** Paso 2: publicar el evento de una categoria ya guardada. Lanza AmqpException si falla. */
    public CategoriaCreadaEvent publicarCategoriaCreada(ItemCatalogo categoria) {
        CategoriaCreadaEvent evento = new CategoriaCreadaEvent(
                UUID.randomUUID().toString(),
                CategoriaCreadaEvent.TIPO_CATEGORIA_CREADA,
                Instant.now().toString(),
                categoria.getId(),
                categoria.getNombre()
        );
        publisher.publicar(evento);
        return evento;
    }

    /**
     * EP3: renombra una PRIORIDAD (operacion del servicio propietario) y publica
     * PRIORIDAD_RENOMBRADA en mesatech.prioridad.nombre con key = prioridadId.
     * @return el evento publicado y si el broker lo confirmo
     */
    public Resultado renombrarPrioridad(Long id, String nombreSolicitado) {
        ItemCatalogo item = repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Item no encontrado"));
        if (!"PRIORIDAD".equals(item.getTipo())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Solo se puede renombrar una PRIORIDAD");
        }
        String nuevo = nombreSolicitado.trim();
        String anterior = item.getNombre();
        if (anterior.equals(nuevo)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El nombre nuevo es igual al actual");
        }

        item.setNombre(nuevo);
        repository.saveAndFlush(item);   // DataIntegrityViolationException -> 409 si ya existe ese nombre
        log.info("[RDS CATALOGO] prioridad renombrada | id={} '{}' -> '{}'", id, anterior, nuevo);

        PrioridadRenombradaEvent evento = new PrioridadRenombradaEvent(
                UUID.randomUUID().toString(), PrioridadRenombradaEvent.TIPO, id, Instant.now(), anterior, nuevo);
        boolean confirmado = eventoPublisher.publicar(Topicos.PRIORIDAD_NOMBRE, String.valueOf(id),
                evento.eventId(), evento);
        return new Resultado(evento, confirmado);
    }

    public record Resultado(PrioridadRenombradaEvent evento, boolean publicado) { }
}
