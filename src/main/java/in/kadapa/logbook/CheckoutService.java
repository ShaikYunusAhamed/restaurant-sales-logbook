package in.kadapa.logbook;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

@Service
public class CheckoutService {
    static final ZoneId SHOP_ZONE = ZoneId.of("Asia/Kolkata");
    public record OrderLine(long id, int quantity, BigDecimal price) {}
    public record Order(UUID token, String payment, List<OrderLine> lines) {}
    public record Receipt(long id, long dailyOrderNumber, BigDecimal total, String payment) {}

    public Receipt receiptFor(Sale sale) {
        LocalDateTime dayStart = sale.soldAt.toLocalDate().atStartOfDay();
        long dailyNumber = sales.dailyOrderNumber(sale.id, dayStart);

        return new Receipt(sale.id, dailyNumber, sale.total, sale.payment);
    }

    private final MenuRepository menu;
    private final SaleRepository sales;
    CheckoutService(MenuRepository menu, SaleRepository sales) {
        this.menu = menu;
        this.sales = sales;
    }

    @Transactional
    public Receipt record(Order order) {
        if (order.token() == null) throw new IllegalArgumentException("Missing sale reference.");
        String token = order.token().toString();
        var previous = sales.findByToken(token);
        if (previous.isPresent()) return receiptFor(previous.get());
        if (!"Cash".equals(order.payment()) && !"UPI".equals(order.payment()))
            throw new IllegalArgumentException("Choose Cash or UPI.");
        if (order.lines() == null || order.lines().isEmpty())
            throw new IllegalArgumentException("Add an item first.");

        Sale sale = new Sale();
        sale.token = token;
        sale.payment = order.payment();
        sale.soldAt = LocalDateTime.now(SHOP_ZONE);
        Set<Long> seen = new HashSet<>();
        for (OrderLine line : order.lines()) {
            if (line == null || line.quantity() < 1 || line.quantity() > 999 || !seen.add(line.id()))
                throw new IllegalArgumentException("Check the item quantities (1–999).");
            MenuItem item = menu.findById(line.id()).orElseThrow(() -> new IllegalArgumentException("Item missing."));
            if (!item.available || line.price() == null || item.price.compareTo(line.price()) != 0)
                throw new IllegalArgumentException("Menu changed. Remove the affected item, refresh and select it again.");
            sale.lines.add(new SaleLine(item, line.quantity()));
            sale.total = sale.total.add(item.price.multiply(BigDecimal.valueOf(line.quantity())));
        }
        return receiptFor(sales.saveAndFlush(sale));
    }
}
