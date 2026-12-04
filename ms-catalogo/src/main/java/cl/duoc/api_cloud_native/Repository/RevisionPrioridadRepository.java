package cl.duoc.api_cloud_native.Repository;

import cl.duoc.api_cloud_native.entity.RevisionPrioridad;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RevisionPrioridadRepository extends JpaRepository<RevisionPrioridad, Long> {
    boolean existsByEventId(String eventId);
    List<RevisionPrioridad> findByPrioridadIdOrderByIdAsc(Long prioridadId);
}
