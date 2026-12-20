package io.doraauditor.incident_svc.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Incoming incident alert intake payload containing monitoring telemetry, operational scope,
 * and RTS (EU 2024/1772) quantitative and qualitative regulatory metrics.
 * <p>
 * Nullable regulatory fields represent <em>unknown</em> data (not {@code false} or {@code 0}).
 * When a critical service is affected and the incident is not already definitively major,
 * missing metrics cause {@link io.doraauditor.incident_svc.rules.RtsClassificationEngine} to
 * flag {@code requiresHumanReview = true} instead of silently clearing the incident.
 * </p>
 *
 * @param source                                originating monitoring system (e.g. "DATADOG", "PAGERDUTY")
 * @param sourceEventId                         external unique event ID in the originating platform
 * @param detectedAt                            timestamp when the technical failure first manifested
 * @param awarenessAt                           timestamp when the financial entity became aware (starts RTS 2025/301 Art. 5 24h clock)
 * @param title                                 short summary of the incident
 * @param description                           detailed operational breakdown or incident log excerpt
 * @param serviceId                             impacted service or infrastructure component identifier
 * @param severityHint                          originating severity rating (e.g. "P1", "CRITICAL")
 * @param rawLogsRef                            pointer to raw diagnostic logs (e.g. S3 URI or APM trace link)
 * @param isCriticalService                     RTS Art. 6: whether the affected component supports a critical service (gatekeeper under Art. 8(1))
 * @param affectedClientsCount                  RTS Art. 1 / Art. 9(1)(b): absolute count of impacted clients (threshold &gt; 100,000)
 * @param affectedClientsPercentage             RTS Art. 1 / Art. 9(1)(a): percentage of active client base impacted (threshold &gt; 10%)
 * @param affectedFinancialCounterpartsPercentage RTS Art. 1 / Art. 9(1)(c): percentage of financial counterparts impacted (threshold &gt; 30%)
 * @param affectedTransactionsPercentage        RTS Art. 1 / Art. 9(1)(d): percentage of daily average transaction count impacted (threshold &gt; 10%)
 * @param affectedTransactionsValuePercentage   RTS Art. 1 / Art. 9(1)(e): percentage of daily average transaction value impacted (threshold &gt; 10%)
 * @param durationMinutes                       RTS Art. 3 / Art. 9(3)(a): total incident duration in minutes (threshold &gt; 1,440 min / 24h)
 * @param serviceDowntimeMinutes                RTS Art. 3 / Art. 9(3)(b): service downtime for critical/important functions in minutes (threshold &gt; 120 min / 2h)
 * @param economicImpactAmount                  RTS Art. 7 / Art. 9(6): direct and indirect costs and losses in EUR only (threshold &gt; &euro;100,000; excludes transaction volume)
 * @param dataIntegrityImpacted                 RTS Art. 5 / Art. 9(5)(a): adverse impact on data availability, authenticity, integrity, or confidentiality
 * @param maliciousUnauthorizedAccess           RTS Art. 5 / Art. 9(5)(b): successful, malicious, and unauthorised access that may result in data losses (standalone trigger under Art. 8(1)(a))
 * @param reputationalImpact                    RTS Art. 2 / Art. 9(2): media coverage, repetitive complaints, regulatory non-compliance, or material client loss
 * @param geographicSpreadCount                 RTS Art. 4 / Art. 9(4): count of impacted EU Member States (threshold &ge; 2)
 */
public record IncidentRequest(
        // -------------------------------------------------------------
        // 1. Source System & Tracking Metadata
        // -------------------------------------------------------------
        @NotBlank(message = "Source is required (e.g., DATADOG, PAGERDUTY)")
        @Size(max = 64)
        String source,

        @NotBlank(message = "Source event ID is required")
        @Size(max = 128)
        String sourceEventId,

        @NotNull(message = "Detected timestamp is required")
        Instant detectedAt,

        @NotNull(message = "Awareness timestamp is required (starts the DORA 24h statutory clock)")
        Instant awarenessAt,

        // -------------------------------------------------------------
        // 2. Incident Description & Scope
        // -------------------------------------------------------------
        @NotBlank(message = "Title is required")
        @Size(max = 256)
        String title,

        String description,

        @NotBlank(message = "Service ID is required")
        @Size(max = 128)
        String serviceId,

        @Size(max = 16)
        String severityHint, // e.g. "P1", "CRITICAL", "HIGH"

        @Size(max = 512)
        String rawLogsRef,   // e.g. S3 URI or Datadog trace link

        // -------------------------------------------------------------
        // 3. RTS (EU 2024/1772) Regulatory Classification Metrics
        // -------------------------------------------------------------
        @NotNull(message = "Critical service flag is required")
        Boolean isCriticalService, // RTS Art. 6

        @PositiveOrZero(message = "Affected clients count cannot be negative")
        Long affectedClientsCount, // RTS Art. 9(1)(b): > 100,000 clients

        @PositiveOrZero(message = "Affected clients percentage cannot be negative")
        Double affectedClientsPercentage, // RTS Art. 9(1)(a): > 10%

        @PositiveOrZero(message = "Affected financial counterparts percentage cannot be negative")
        Double affectedFinancialCounterpartsPercentage, // RTS Art. 9(1)(c): > 30%

        @PositiveOrZero(message = "Affected transactions percentage cannot be negative")
        Double affectedTransactionsPercentage, // RTS Art. 9(1)(d): > 10% of daily avg count

        @PositiveOrZero(message = "Affected transactions value percentage cannot be negative")
        Double affectedTransactionsValuePercentage, // RTS Art. 9(1)(e): > 10% of daily avg value

        @PositiveOrZero(message = "Duration in minutes cannot be negative")
        Long durationMinutes, // RTS Art. 9(3)(a): > 24 hours (1,440 min)

        @PositiveOrZero(message = "Service downtime in minutes cannot be negative")
        Long serviceDowntimeMinutes, // RTS Art. 9(3)(b): > 2 hours (120 min)

        @PositiveOrZero(message = "Economic impact amount cannot be negative")
        BigDecimal economicImpactAmount, // RTS Art. 9(6): costs & losses > €100,000

        Boolean dataIntegrityImpacted, // RTS Art. 9(5)(a)

        Boolean maliciousUnauthorizedAccess, // RTS Art. 9(5)(b)

        Boolean reputationalImpact, // RTS Art. 2 / Art. 9(2)

        @PositiveOrZero(message = "Geographic spread cannot be negative")
        Integer geographicSpreadCount // RTS Art. 4 / Art. 9(4): >= 2 EU Member States
) {
    /**
     * Compact constructor defaulting {@code awarenessAt} to {@code detectedAt} when omitted.
     * Regulatory classification metrics are intentionally NOT defaulted so {@code null} preserves
     * "unknown" semantics for human-review flagging.
     */
    public IncidentRequest {
        if (awarenessAt == null && detectedAt != null) {
            awarenessAt = detectedAt;
        }
    }
}
