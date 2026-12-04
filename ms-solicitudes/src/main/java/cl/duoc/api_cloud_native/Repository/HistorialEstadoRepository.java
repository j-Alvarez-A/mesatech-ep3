package cl.duoc.api_cloud_native.repository;

import cl.duoc.api_cloud_native.entity.HistorialEstado;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface HistorialEstadoRepository extends JpaRepository<HistorialEstado, Long> {
    boolean existsByEventId(String eventId);
    List<HistorialEstado> findBySolicitudIdOrderByIdAsc(Long solicitudId);
}
