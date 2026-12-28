package in.kadapa.logbook;

import org.springframework.transaction.annotation.Transactional;
import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import java.util.LinkedHashMap;
import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

@Controller
public class ShopController {

    enum Period {
        TODAY, WEEK, MONTH, OVERALL
    }

    private final MenuRepository menu;
    private final SaleRepository sales;
    private final CheckoutService checkout;
    private final MenuCategoryRepository menuCategories;

    ShopController(MenuRepository menu, SaleRepository sales,
                   CheckoutService checkout, MenuCategoryRepository menuCategories) {
        this.menu = menu;
        this.sales = sales;
        this.checkout = checkout;
        this.menuCategories = menuCategories;
    }

    @GetMapping("/login")
    String login() {
        return "login";
    }

    @GetMapping("/")
    String counter(Model model) {
        Map<String, List<MenuItem>> groups = new LinkedHashMap<>();

        for (String category : categoryNames()) {
            groups.put(category, new ArrayList<>());
        }

        for (MenuItem item : menu.findByAvailableTrueOrderById()) {
            String category = item.getCategory();

            if (category == null || !groups.containsKey(category)) {
                category = "Uncategorized";
            }

            groups.computeIfAbsent(category, key -> new ArrayList<>()).add(item);
        }

        groups.entrySet().removeIf(entry -> entry.getValue().isEmpty());
        model.addAttribute("groups", groups);

        return "counter";
    }

    @PostMapping("/sales")
    @ResponseBody
    ResponseEntity<?> record(@RequestBody CheckoutService.Order order) {
        try {
            return ResponseEntity.ok(checkout.record(order));
        } catch (IllegalArgumentException error) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", error.getMessage()));
        } catch (DataIntegrityViolationException race) {
            // A concurrent submission can win the unique-token insert.
            Sale winner = sales.findByToken(order.token().toString())
                    .orElseThrow(() -> race);
            return ResponseEntity.ok(checkout.receiptFor(winner));
        }
    }

    private static final Comparator<MenuCategory> CATEGORY_ORDER =
            Comparator.comparing(
                            MenuCategory::getDisplayOrder,
                            Comparator.nullsLast(Comparator.naturalOrder())
                    )
                    .thenComparing(category -> !"Shawarma".equalsIgnoreCase(category.getName()))
                    .thenComparing(MenuCategory::getName, String.CASE_INSENSITIVE_ORDER);

    private List<String> categoryNames() {
        return menuCategories.findAllByOrderByNameAsc()
                .stream()
                .sorted(CATEGORY_ORDER)
                .map(MenuCategory::getName)
                .toList();
    }

    private boolean validMenuPrice(BigDecimal price) {
        return price != null
                && price.signum() > 0
                && price.scale() <= 2
                && price.compareTo(new BigDecimal("99999999.99")) <= 0;
    }

    @GetMapping("/menu")
    String menu(Model model) {
        List<String> categories = categoryNames();
        Map<String, List<MenuItem>> groups = new LinkedHashMap<>();

        for (String category : categories) {
            groups.put(category, new ArrayList<>());
        }

        for (MenuItem item : menu.findAllByOrderById()) {
            String group = item.category;
            if (group == null || !groups.containsKey(group)) {
                group = "Uncategorized";
            }
            groups.computeIfAbsent(group, key -> new ArrayList<>()).add(item);
        }

        model.addAttribute("categories", categories);
        model.addAttribute("groups", groups);
        return "menu";
    }

    @PostMapping("/menu/categories")
    String createCategory(@RequestParam String name, RedirectAttributes flash) {
        String category = name.strip();

        if (category.isBlank() || category.length() > 60) {
            flash.addFlashAttribute("message", "Enter a category name of 1–60 characters.");
            return "redirect:/menu";
        }

        if (category.equalsIgnoreCase("Uncategorized")
                || categoryNames().stream().anyMatch(category::equalsIgnoreCase)) {
            flash.addFlashAttribute("message", "That category already exists.");
            return "redirect:/menu";
        }

        try {
            menuCategories.saveAndFlush(new MenuCategory(category));
            flash.addFlashAttribute("message", category + " category created.");
        } catch (DataIntegrityViolationException error) {
            flash.addFlashAttribute("message", "That category could not be created. Check for a duplicate.");
        }

        return "redirect:/menu";
    }
    @PostMapping("/menu/categories/move")
    @Transactional
    public String moveCategory(
            @RequestParam String name,
            @RequestParam String direction,
            RedirectAttributes flash) {

        if (!"up".equals(direction) && !"down".equals(direction)) {
            flash.addFlashAttribute("message", "Choose Up or Down.");
            return "redirect:/menu";
        }

        List<MenuCategory> categories = menuCategories.findAllForReordering();
        categories.sort(CATEGORY_ORDER);

        int current = -1;
        for (int i = 0; i < categories.size(); i++) {
            if (categories.get(i).getName().equals(name)) {
                current = i;
                break;
            }
        }

        if (current == -1) {
            flash.addFlashAttribute("message", "This category no longer exists.");
            return "redirect:/menu";
        }

        int next = "up".equals(direction) ? current - 1 : current + 1;

        if (next >= 0 && next < categories.size()) {
            java.util.Collections.swap(categories, current, next);

            for (int i = 0; i < categories.size(); i++) {
                categories.get(i).setDisplayOrder(i + 1);
            }

            flash.addFlashAttribute("message", name + " moved " + direction + ".");
        }

        return "redirect:/menu";
    }
    @PostMapping("/menu/categories/delete")
    @Transactional
    public String deleteCategory(@RequestParam String name, RedirectAttributes flash) {
        Optional<MenuCategory> category = menuCategories.findByName(name);

        if (category.isEmpty()) {
            flash.addFlashAttribute("message", "This category has already been removed.");
            return "redirect:/menu";
        }

        String categoryName = category.get().getName();
        int movedItems = menu.clearCategory(categoryName);
        menuCategories.delete(category.get());

        String message = categoryName + " category deleted.";
        if (movedItems > 0) {
            message += " Moved " + movedItems
                    + (movedItems == 1 ? " item" : " items")
                    + " to Uncategorized.";
        }

        flash.addFlashAttribute("message", message);
        return "redirect:/menu";
    }

    @PostMapping("/menu/items")
    String createItem(
            @RequestParam String name,
            @RequestParam String category,
            @RequestParam BigDecimal price,
            @RequestParam(defaultValue = "false") boolean available,
            RedirectAttributes flash) {

        String itemName = name.strip();

        if (itemName.isBlank() || itemName.length() > 100) {
            flash.addFlashAttribute("message", "Enter an item name of 1–100 characters.");
        } else if (!validMenuPrice(price)) {
            flash.addFlashAttribute("message", "Enter a positive price with up to two decimal places.");
        } else if (!categoryNames().contains(category)) {
            flash.addFlashAttribute("message", "Choose an existing category.");
        } else {
            MenuItem item = new MenuItem();
            item.name = itemName;
            item.category = category;
            item.price = price;
            item.available = available;
            menu.save(item);
            flash.addFlashAttribute("message", itemName + " added.");
        }

        return "redirect:/menu";
    }

    @PostMapping("/menu/items/{id}")
    String updateItem(
            @PathVariable long id,
            @RequestParam String category,
            @RequestParam BigDecimal price,
            @RequestParam(defaultValue = "false") boolean available,
            RedirectAttributes flash) {

        var existing = menu.findById(id);

        if (existing.isEmpty()) {
            flash.addFlashAttribute("message", "This item has already been removed.");
        } else if (!validMenuPrice(price)) {
            flash.addFlashAttribute("message", "Enter a positive price with up to two decimal places.");
        } else if (!category.isEmpty() && !categoryNames().contains(category)) {
            flash.addFlashAttribute("message", "Choose an existing category.");
        } else {
            MenuItem item = existing.get();
            item.category = category.isEmpty() ? null : category;
            item.price = price;
            item.available = available;
            menu.save(item);
            flash.addFlashAttribute("message", item.name + " updated.");
        }

        return "redirect:/menu";
    }

    @PostMapping("/menu/items/{id}/delete")
    String deleteMenuItem(@PathVariable long id, RedirectAttributes flash) {
        var existing = menu.findById(id);

        if (existing.isPresent()) {
            MenuItem item = existing.get();
            menu.delete(item);
            flash.addFlashAttribute("message", item.name + " deleted from the menu.");
        } else {
            flash.addFlashAttribute("message", "This item has already been removed.");
        }

        return "redirect:/menu";
    }

    public record ReportTotals(int count, BigDecimal cash, BigDecimal upi) {

        ReportTotals() {
            this(0, BigDecimal.ZERO, BigDecimal.ZERO);
        }

        ReportTotals add(Sale sale) {
            if ("UPI".equals(sale.payment)) {
                return new ReportTotals(count + 1, cash, upi.add(sale.total));
            }
            return new ReportTotals(count + 1, cash.add(sale.total), upi);
        }

        public BigDecimal total() {
            return cash.add(upi);
        }
    }

    public record MonthReport(YearMonth month, ReportTotals totals) {}

    @GetMapping("/reports")
    String reports(
            @RequestParam(defaultValue = "TODAY") Period period,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false)
            @DateTimeFormat(pattern = "yyyy-MM") YearMonth month,
            Model model) {

        LocalDate today = LocalDate.now(CheckoutService.SHOP_ZONE);
        YearMonth currentMonth = YearMonth.from(today);

        boolean overview = period == Period.OVERALL && month == null;
        boolean archive = period == Period.OVERALL && month != null;

        if (archive && month.isAfter(currentMonth)) {
            return "redirect:/reports?period=OVERALL";
        }

        LocalDate start = switch (period) {
            case TODAY -> today;
            case WEEK -> today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            case MONTH -> currentMonth.atDay(1);
            case OVERALL -> archive ? month.atDay(1) : today;
        };

        // The end date is exclusive.
        LocalDate end = switch (period) {
            case TODAY -> start.plusDays(1);
            case WEEK -> start.plusWeeks(1);
            case MONTH, OVERALL -> start.plusMonths(1);
        };

        boolean showDates = period == Period.WEEK || period == Period.MONTH || archive;
        LocalDate selectedDate = null;

        if (showDates && date != null && !date.isBefore(start)
                && date.isBefore(end) && !date.isAfter(today)) {
            selectedDate = date;
        }

        List<Sale> rows = new ArrayList<>();
        List<MonthReport> months = new ArrayList<>();
        Map<Long, Integer> dailyOrderNumbers = new HashMap<>();
        ReportTotals totals = new ReportTotals();

        if (overview) {
            var byMonth = new TreeMap<YearMonth, ReportTotals>(Comparator.reverseOrder());

            for (Sale sale : sales.findAll()) {
                YearMonth saleMonth = YearMonth.from(sale.soldAt);
                ReportTotals monthly = byMonth.getOrDefault(saleMonth, new ReportTotals());

                if (!sale.voided) {
                    monthly = monthly.add(sale);
                    totals = totals.add(sale);
                }

                // A month containing only voided orders can still be opened.
                byMonth.put(saleMonth, monthly);
            }

            byMonth.forEach((key, value) -> months.add(new MonthReport(key, value)));
        } else {
            LocalDate queryStart = selectedDate == null ? start : selectedDate;
            LocalDate queryEnd = selectedDate == null ? end : selectedDate.plusDays(1);

            rows = sales.findBySoldAtGreaterThanEqualAndSoldAtLessThanOrderBySoldAtDescIdDesc(
                    queryStart.atStartOfDay(),
                    queryEnd.atStartOfDay()
            );

            // The query returns newest first. Walk backwards to number the
            // earliest order of each shop date as Order 1.
            Map<LocalDate, Integer> countByDay = new HashMap<>();

            for (int i = rows.size() - 1; i >= 0; i--) {
                Sale sale = rows.get(i);
                LocalDate saleDate = sale.soldAt.toLocalDate();

                int dailyNumber = countByDay.getOrDefault(saleDate, 0) + 1;
                countByDay.put(saleDate, dailyNumber);
                dailyOrderNumbers.put(sale.id, dailyNumber);

                if (!sale.voided) {
                    totals = totals.add(sale);
                }
            }
        }

        model.addAllAttributes(Map.of(
                "rows", rows,
                "dailyOrderNumbers", dailyOrderNumbers,
                "count", totals.count(),
                "cash", totals.cash(),
                "upi", totals.upi(),
                "total", totals.total(),
                "period", period.name()
        ));

        model.addAttribute("today", today);
        model.addAttribute("overview", overview);
        model.addAttribute("months", months);
        model.addAttribute("activeMonths",
                months.stream().filter(entry -> entry.totals().count() > 0).count());

        model.addAttribute("showDates", showDates);
        model.addAttribute("dates", showDates ? start.datesUntil(end).toList() : List.of());
        model.addAttribute("selectedDate", selectedDate);
        model.addAttribute("archiveMonth", archive ? month.toString() : null);
        model.addAttribute("periodStart", start);
        model.addAttribute("periodLast", end.minusDays(1));

        return "reports";
    }

    @PostMapping("/sales/{id}/delete")
    String deleteSale(
            @PathVariable long id,
            @RequestParam Period period,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false)
            @DateTimeFormat(pattern = "yyyy-MM") YearMonth month,
            RedirectAttributes flash) {

        var sale = sales.findById(id);

        if (sale.isPresent()) {
            sales.delete(sale.get());
            flash.addFlashAttribute("message", "Sale deleted.");
        } else {
            flash.addFlashAttribute("message", "Sale was already removed.");
        }

        flash.addAttribute("period", period.name());

        if (date != null) {
            flash.addAttribute("date", date.toString());
        }

        if (period == Period.OVERALL && month != null) {
            flash.addAttribute("month", month.toString());
        }

        return "redirect:/reports";
    }
}
