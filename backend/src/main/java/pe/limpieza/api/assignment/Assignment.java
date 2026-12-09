package pe.limpieza.api.assignment;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import pe.limpieza.api.user.User;
import pe.limpieza.api.zone.Zone;

@Entity
@Table(name = "assignments")
public class Assignment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private LocalDate date;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "zone_id", nullable = false)
    private Zone zone;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "worker_id")
    private User worker;

    @Column(nullable = false)
    private int position;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private AssignmentStatus status = AssignmentStatus.PENDING;

    @Column(name = "done_at")
    private OffsetDateTime doneAt;

    @Column(length = 300)
    private String note;

    @Column(name = "photo_url", length = 500)
    private String photoUrl;

    /** La foto se borró por antigüedad (PhotoCleanupJob). */
    @Column(name = "photo_expired", nullable = false)
    private boolean photoExpired;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "checklist_done", nullable = false, columnDefinition = "jsonb")
    private List<Long> checklistDone = new ArrayList<>();

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    public Long getId() { return id; }
    public LocalDate getDate() { return date; }
    public void setDate(LocalDate date) { this.date = date; }
    public Zone getZone() { return zone; }
    public void setZone(Zone zone) { this.zone = zone; }
    public User getWorker() { return worker; }
    public void setWorker(User worker) { this.worker = worker; }
    public int getPosition() { return position; }
    public void setPosition(int position) { this.position = position; }
    public AssignmentStatus getStatus() { return status; }
    public void setStatus(AssignmentStatus status) { this.status = status; }
    public OffsetDateTime getDoneAt() { return doneAt; }
    public void setDoneAt(OffsetDateTime doneAt) { this.doneAt = doneAt; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
    public String getPhotoUrl() { return photoUrl; }
    public void setPhotoUrl(String photoUrl) { this.photoUrl = photoUrl; }
    public boolean isPhotoExpired() { return photoExpired; }
    public void setPhotoExpired(boolean photoExpired) { this.photoExpired = photoExpired; }
    public List<Long> getChecklistDone() { return checklistDone; }
    public void setChecklistDone(List<Long> checklistDone) { this.checklistDone = checklistDone; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(OffsetDateTime updatedAt) { this.updatedAt = updatedAt; }
}
