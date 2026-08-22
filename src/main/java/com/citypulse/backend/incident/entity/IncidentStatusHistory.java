package com.citypulse.backend.incident.entity;

import com.citypulse.backend.auth.entity.User;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "incident_status_history")
public class IncidentStatusHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "incident_id", nullable = false)
    private Incident incident;

    @Enumerated(EnumType.STRING)
    @Column(name = "old_status", length = 30)
    private IncidentStatus oldStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "new_status", nullable = false, length = 30)
    private IncidentStatus newStatus;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "changed_by")
    private User changedBy;

    @Column(columnDefinition = "TEXT")
    private String remarks;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    protected void onCreate() { createdAt = Instant.now(); }

    // Constructors
    public IncidentStatusHistory() {}

    public IncidentStatusHistory(Incident incident, IncidentStatus oldStatus, IncidentStatus newStatus,
                                  User changedBy, String remarks) {
        this.incident = incident;
        this.oldStatus = oldStatus;
        this.newStatus = newStatus;
        this.changedBy = changedBy;
        this.remarks = remarks;
    }

    // Getters
    public UUID getId() { return id; }
    public Incident getIncident() { return incident; }
    public IncidentStatus getOldStatus() { return oldStatus; }
    public IncidentStatus getNewStatus() { return newStatus; }
    public User getChangedBy() { return changedBy; }
    public String getRemarks() { return remarks; }
    public Instant getCreatedAt() { return createdAt; }
}
