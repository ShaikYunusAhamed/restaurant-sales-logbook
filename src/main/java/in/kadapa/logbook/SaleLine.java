package in.kadapa.logbook;

import jakarta.persistence.Embeddable;
import java.math.BigDecimal;

@Embeddable
public class SaleLine {
    private String name;
    private BigDecimal price;
    private int quantity;

    protected SaleLine() {}
    SaleLine(MenuItem item, int quantity) {
        this.name = item.name;
        this.price = item.price;
        this.quantity = quantity;
    }

    public String getName() { return name; }
    public BigDecimal getPrice() { return price; }
    public int getQuantity() { return quantity; }
}
