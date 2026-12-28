package in.kadapa.logbook;

import jakarta.persistence.*;

@Entity
@Table(name = "menu_category")
public class MenuCategory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 60)
    private String name;

    protected MenuCategory() {
    }

    MenuCategory(String name) {
        this.name = name;
    }
    @Column(name = "display_order")
    private Integer displayOrder;

    public Integer getDisplayOrder() {
        return displayOrder;
    }

    void setDisplayOrder(int displayOrder) {
        this.displayOrder = displayOrder;
    }

    public String getName() {
        return name;
    }
}