package in.kadapa.logbook;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface MenuCategoryRepository extends JpaRepository<MenuCategory, Long> {

    List<MenuCategory> findAllByOrderByNameAsc();
    java.util.Optional<MenuCategory> findByName(String name);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from MenuCategory c order by c.id")
    List<MenuCategory> findAllForReordering();
}