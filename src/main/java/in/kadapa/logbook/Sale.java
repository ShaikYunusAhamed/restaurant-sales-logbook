package in.kadapa.logbook;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Entity
public class Sale {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;
    String token;
    LocalDateTime soldAt; // Shop wall time, always Asia/Kolkata.
    String payment;
    BigDecimal total = BigDecimal.ZERO;
    boolean voided;
    @ElementCollection
    @CollectionTable(name="sale_line", joinColumns=@JoinColumn(name="sale_id"))
    @OrderColumn(name="line_no")
    List<SaleLine> lines = new ArrayList<>();

    public Long getId() { return id; }
    public LocalDateTime getSoldAt() { return soldAt; }
    public String getPayment() { return payment; }
    public BigDecimal getTotal() { return total; }
    public boolean isVoided() { return voided; }
    public List<SaleLine> getLines() { return lines; }
}
