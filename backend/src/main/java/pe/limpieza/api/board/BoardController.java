package pe.limpieza.api.board;

import jakarta.validation.Valid;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/board")
public class BoardController {

    private final BoardService service;

    public BoardController(BoardService service) {
        this.service = service;
    }

    @GetMapping
    public BoardDto get(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate weekStart) {
        return service.getBoard(weekStart);
    }

    @PostMapping("/generate")
    public BoardDto generate(@Valid @RequestBody BoardRequests.Generate req) {
        return service.generate(req.weekStart(), Boolean.TRUE.equals(req.overwrite()));
    }

    @PostMapping("/duplicate")
    public BoardDto duplicate(@Valid @RequestBody BoardRequests.Duplicate req) {
        return service.duplicate(req.fromWeekStart(), req.toWeekStart());
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void clear(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate weekStart) {
        service.clear(weekStart);
    }
}
