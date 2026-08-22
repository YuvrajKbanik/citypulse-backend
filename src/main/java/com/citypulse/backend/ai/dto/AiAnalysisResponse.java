package com.citypulse.backend.ai.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public class AiAnalysisResponse {

    private String category;
    private Double confidence;
    private Double severity;

    @JsonProperty("severity_label")
    private String severityLabel;

    @JsonProperty("detected_features")
    private List<String> detectedFeatures;

    @JsonProperty("model_version")
    private String modelVersion;

    @JsonProperty("debug_all")
    private List<AiDebugPrediction> debugAll;

    // Getters and Setters
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public Double getConfidence() { return confidence; }
    public void setConfidence(Double confidence) { this.confidence = confidence; }
    public Double getSeverity() { return severity; }
    public void setSeverity(Double severity) { this.severity = severity; }
    public String getSeverityLabel() { return severityLabel; }
    public void setSeverityLabel(String severityLabel) { this.severityLabel = severityLabel; }
    public List<String> getDetectedFeatures() { return detectedFeatures; }
    public void setDetectedFeatures(List<String> detectedFeatures) { this.detectedFeatures = detectedFeatures; }
    public String getModelVersion() { return modelVersion; }
    public void setModelVersion(String modelVersion) { this.modelVersion = modelVersion; }
    public List<AiDebugPrediction> getDebugAll() { return debugAll; }
    public void setDebugAll(List<AiDebugPrediction> debugAll) { this.debugAll = debugAll; }
}
