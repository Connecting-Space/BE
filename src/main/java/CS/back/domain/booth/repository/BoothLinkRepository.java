package CS.back.domain.booth.repository;

import CS.back.domain.booth.entity.BoothLink;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BoothLinkRepository extends JpaRepository<BoothLink, Long> {

    @Query("""
        select bl.booth.id, bl.label, bl.url
        from BoothLink bl
        where bl.booth.id in :boothIds
    """)
    List<Object[]> findLinksByBoothIds(@Param("boothIds") List<Long> boothIds);
}