package tech.arqyon.hireflow.network;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ConnectionRepository
        extends JpaRepository<Connection, UUID> {

    /** The single row for a pair, in whichever direction it was sent. */
    @Query("""
        select c from Connection c
        where (c.requesterId = :a and c.addresseeId = :b)
           or (c.requesterId = :b and c.addresseeId = :a)
        """)
    Optional<Connection> findPair(@Param("a") UUID a, @Param("b") UUID b);

    @Query("""
        select c from Connection c
        where c.status = 'accepted'
          and (c.requesterId = :me or c.addresseeId = :me)
        order by c.respondedAt desc, c.createdAt desc
        """)
    Page<Connection> findAccepted(@Param("me") UUID me, Pageable pageable);

    Page<Connection> findByAddresseeIdAndStatusOrderByCreatedAtDesc(
        UUID addresseeId, String status, Pageable pageable);

    Page<Connection> findByRequesterIdAndStatusOrderByCreatedAtDesc(
        UUID requesterId, String status, Pageable pageable);

    long countByRequesterIdAndCreatedAtAfter(UUID requesterId, Instant after);
}
