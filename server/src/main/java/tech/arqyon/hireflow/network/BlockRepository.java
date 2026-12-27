package tech.arqyon.hireflow.network;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BlockRepository extends JpaRepository<Block, Block.Id> {

    boolean existsByIdBlockerIdAndIdBlockedId(UUID blockerId, UUID blockedId);

    List<Block> findByIdBlockerIdOrderByCreatedAtDesc(UUID blockerId);

    /** True when either side has blocked the other. */
    @Query("""
        select count(b) > 0 from Block b
        where (b.id.blockerId = :a and b.id.blockedId = :b)
           or (b.id.blockerId = :b and b.id.blockedId = :a)
        """)
    boolean existsBetween(@Param("a") UUID a, @Param("b") UUID b);
}
