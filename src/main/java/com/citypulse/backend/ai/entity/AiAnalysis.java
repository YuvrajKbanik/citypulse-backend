package com.citypulse.backend.ai.entity;

import com.citypulse.backend.ai.dto.AiDebugPrediction;
import com.citypulse.backend.incident.entity.Incident;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "ai_analyses")
public class AiAnalysis {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "incident_id", nullable = false, unique = true)
    private Incident incident;

    @Column(name = "model_version", length = 100)
    private String modelVersion;

    @Column(name = "predicted_category", length = 50)
    private String predictedCategory;

    @Column(precision = 5, scale = 4)
    private BigDecimal confidence;

    @Column(precision = 4, scale = 2)
    private BigDecimal severity;

    @Column(name = "severity_label", length = 20)
    private String severityLabel;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "detected_features")
    private List<String> detectedFeatures;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "debug_data")
    private List<AiDebugPrediction> debugData;

    @Enumerated(EnumType.STRING)
    @Column(name = "analysis_status", nullable = false, length = 20)
    private AnalysisStatus analysisStatus;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    protected void onCreate() { createdAt = Instant.now(); }

    public AiAnalysis() {}

    // Getters and Setters
    public UUID getId() { return id; }
    public Incident getIncident() { return incident; }
    public void setIncident(Incident incident) { this.incident = incident; }
    public String getModelVersion() { return modelVersion; }
    public void setModelVersion(String modelVersion) { this.modelVersion = modelVersion; }
    public String getPredictedCategory() { return predictedCategory; }
    public void setPredictedCategory(String predictedCategory) { this.predictedCategory = predictedCategory; }
    public BigDecimal getConfidence() { return confidence; }
    public void setConfidence(BigDecimal confidence) { this.confidence = confidence; }
    public BigDecimal getSeverity() { return severity; }
    public void setSeverity(BigDecimal severity) { this.severity = severity; }
    public String getSeverityLabel() { return severityLabel; }
    public void setSeverityLabel(String severityLabel) { this.severityLabel = severityLabel; }
    public List<String> getDetectedFeatures() { return detectedFeatures; }
    public void setDetectedFeatures(List<String> detectedFeatures) { this.detectedFeatures = detectedFeatures; }
    public List<AiDebugPrediction> getDebugData() { return debugData; }
    public void setDebugData(List<AiDebugPrediction> debugData) { this.debugData = debugData; }
    public AnalysisStatus getAnalysisStatus() { return analysisStatus; }
    public void setAnalysisStatus(AnalysisStatus analysisStatus) { this.analysisStatus = analysisStatus; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public Instant getCreatedAt() { return createdAt; }
}
