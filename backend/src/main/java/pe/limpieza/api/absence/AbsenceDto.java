package pe.limpieza.api.absence;

import java.time.LocalDate;

public record AbsenceDto(Long id, Long workerId, String workerName, LocalDate date, String reason) {

    public static AbsenceDto from(Absence a) {
        return new AbsenceDto(a.getId(), a.getWorker().getId(), a.getWorker().getFullName(), a.getDate(),
                a.getReason());
    }
}
