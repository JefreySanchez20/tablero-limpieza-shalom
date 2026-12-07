package pe.limpieza.api.board;

import java.time.LocalDate;
import java.util.List;
import pe.limpieza.api.absence.AbsenceDto;
import pe.limpieza.api.assignment.AssignmentDto;

public record BoardDto(LocalDate weekStart, List<Day> days, List<AbsenceDto> absences) {

    public record Day(LocalDate date, List<AssignmentDto> assignments) {
    }
}
