package pe.limpieza.api.assignment;

import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import pe.limpieza.api.auth.AuthUser;
import pe.limpieza.api.board.BoardDto;
import pe.limpieza.api.board.BoardService;
import pe.limpieza.api.photo.PhotoService;

@RestController
@RequestMapping("/api/me")
public class MeController {

    private final AssignmentService service;
    private final BoardService boardService;
    private final PhotoService photoService;

    public MeController(AssignmentService service, BoardService boardService, PhotoService photoService) {
        this.service = service;
        this.boardService = boardService;
        this.photoService = photoService;
    }

    @PostMapping(path = "/assignments/{id}/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public AssignmentDto photo(@AuthenticationPrincipal AuthUser me, @PathVariable Long id,
                               @RequestParam("file") MultipartFile file) {
        return photoService.upload(me.id(), id, file);
    }

    @GetMapping("/today")
    public List<AssignmentDto> today(@AuthenticationPrincipal AuthUser me) {
        return service.today(me.id());
    }

    /** Sin {@code weekStart}: la semana actual (Lima). */
    @GetMapping("/week")
    public BoardDto week(@AuthenticationPrincipal AuthUser me,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                         LocalDate weekStart) {
        return boardService.workerWeek(me.id(), weekStart);
    }

    @PatchMapping("/assignments/{id}")
    public AssignmentDto patch(@AuthenticationPrincipal AuthUser me, @PathVariable Long id,
                               @Valid @RequestBody AssignmentRequests.WorkerPatch req) {
        return service.workerPatch(me.id(), id, req);
    }
}
