package CS.back.domain.event.repository;

import CS.back.domain.event.entity.EventRole;
import CS.back.domain.event.entity.EventRoleId;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EventRoleRepository extends JpaRepository<EventRole, EventRoleId> {
}

