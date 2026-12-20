package io.doraauditor.incident_svc.rules;

import io.doraauditor.incident_svc.dto.IncidentRequest;

import java.util.List;

/**
 * Specification contract for evaluating individual regulatory criteria under Commission Delegated
 * Regulation (EU) 2024/1772 (RTS on major incident classification criteria and materiality thresholds).
 * <p>
 * Implements the Specification / Composite design pattern, allowing each regulatory article to encapsulate
 * its legal thresholds, units of measure, and missing-data checks independently.
 * </p>
 */
public interface RegulatoryCriterion {

    /**
     * Returns the unique machine-readable criterion code identifying this rule in audit trails and reports.
     *
     * @return uppercase criterion code string (e.g. {@code "CRITICAL_SERVICE_AFFECTED"})
     */
    String criterionCode();

    /**
     * Returns the regulatory description and statutory citation of this threshold condition.
     *
     * @return human-readable description citing the relevant RTS article
     */
    String description();

    /**
     * Evaluates whether the incoming incident intake request satisfies or exceeds this regulatory threshold.
     *
     * @param request the incident intake request containing telemetry and operational metrics
     * @return {@code true} if the criterion is satisfied or breached, {@code false} otherwise
     */
    boolean isTriggered(IncidentRequest request);

    /**
     * Returns the specific criterion code(s) triggered by the request for audit reporting.
     * Defaults to {@link #criterionCode()} when {@link #isTriggered(IncidentRequest)} is {@code true}.
     *
     * @param request the incident intake request
     * @return list of triggered audit codes (may be empty)
     */
    default List<String> triggeredCodes(IncidentRequest request) {
        return isTriggered(request) ? List.of(criterionCode()) : List.of();
    }

    /**
     * Returns {@code true} if this criterion satisfies the standalone major-incident trigger
     * under RTS (EU 2024/1772) Article 8(1)(a) (specifically Article 9(5)(b) malicious unauthorised access
     * that may result in data losses).
     *
     * @param request the incident intake request
     * @return {@code true} if the incident is standalone major once critical services are affected
     */
    default boolean isStandaloneMajorTrigger(IncidentRequest request) {
        return false;
    }

    /**
     * Returns the names of regulatory input fields required by this criterion that are {@code null} (unknown).
     *
     * @param request the incident intake request
     * @return list of missing field names (empty when all inputs are supplied)
     */
    default List<String> missingFields(IncidentRequest request) {
        return List.of();
    }

    /**
     * Indicates whether this criterion qualifies as one of the materiality thresholds
     * under RTS (EU 2024/1772) Article 9(1)–(6).
     * <p>
     * Under Article 8(1), an incident affecting critical services (Article 6) is major if either
     * Article 9(5)(b) is met OR at least two materiality thresholds under Article 9(1)–(6) are met.
     * Non-materiality gatekeeper criteria (such as {@link CriticalServiceCriterion}) return {@code false}.
     * </p>
     *
     * @return {@code true} if this rule counts toward the 2+ materiality threshold count, {@code false} if gatekeeper
     */
    default boolean isMaterialityThreshold() {
        return true;
    }
}
