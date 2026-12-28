package in.kadapa.logbook;

import org.springframework.data.jpa.repository.*;
import java.time.LocalDateTime;
import java.util.*;

interface SaleRepository extends JpaRepository<Sale, Long> {
    Optional<Sale> findByToken(String token);
    @EntityGraph(attributePaths="lines")
    List<Sale> findBySoldAtGreaterThanEqualAndSoldAtLessThanOrderBySoldAtDescIdDesc(
            LocalDateTime start, LocalDateTime end);

    @org.springframework.data.jpa.repository.Query("""
        select count(s)
        from Sale s, Sale target
        where target.id = :saleId
          and s.soldAt >= :dayStart
          and (s.soldAt < target.soldAt
               or (s.soldAt = target.soldAt and s.id <= target.id))
        """)
    long dailyOrderNumber(
            @org.springframework.data.repository.query.Param("saleId") long saleId,
            @org.springframework.data.repository.query.Param("dayStart")
            java.time.LocalDateTime dayStart);
}
