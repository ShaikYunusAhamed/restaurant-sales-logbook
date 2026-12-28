package in.kadapa.logbook;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface MenuRepository extends JpaRepository<MenuItem, Long> {
    List<MenuItem> findAllByOrderById();
    List<MenuItem> findByAvailableTrueOrderById();
    @Modifying
    @Query("update MenuItem item set item.category = null where item.category = :category")
    int clearCategory(@Param("category") String category);
}
