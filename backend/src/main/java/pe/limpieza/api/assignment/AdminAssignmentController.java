package pe.limpieza.api.assignment;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/assignments")
public class AdminAssignmentController {

    private final AssignmentService service;

    public AdminAssignmentController(AssignmentService service) {
        this.service = service;
    }

    @PostMapping
    public AssignmentDto create(@Valid @RequestBody AssignmentRequests.Create req) {
        return service.create(req);
    }

    @PatchMapping("/{id}")
    public AssignmentDto patch(@PathVariable Long id, @Valid @RequestBody AssignmentRequests.AdminPatch req) {
        return service.adminPatch(id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}
