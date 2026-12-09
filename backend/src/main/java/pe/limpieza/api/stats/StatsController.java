package pe.limpieza.api.stats;

import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class StatsController {

    private final StatsService service;
    private final DashboardService dashboard;

    public StatsController(StatsService service, DashboardService dashboard) {
        this.service = service;
        this.dashboard = dashboard;
    }

    @GetMapping("/api/admin/stats")
    public List<StatsRow> stats(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate weekStart) {
        return service.week(weekStart);
    }

    @GetMapping("/api/admin/stats/dashboard")
    public DashboardDto dashboard(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                  @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return dashboard.get(from, to);
    }
}
