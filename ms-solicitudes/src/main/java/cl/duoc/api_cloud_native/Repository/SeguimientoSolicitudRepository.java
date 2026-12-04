package cl.duoc.api_cloud_native.repository;

import cl.duoc.api_cloud_native.entity.SeguimientoSolicitud;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SeguimientoSolicitudRepository extends JpaRepository<SeguimientoSolicitud, Long> {
    boolean existsByEventId(String eventId);
    List<SeguimientoSolicitud> findBySolicitudIdOrderByIdAsc(Long solicitudId);
}
