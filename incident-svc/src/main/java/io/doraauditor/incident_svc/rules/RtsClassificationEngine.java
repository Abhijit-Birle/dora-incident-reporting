package io.doraauditor.incident_svc.rules;

import io.doraauditor.incident_svc.dto.IncidentRequest;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Composite evaluator implementing the major incident classification formula under
 * Commission Delegated Regulation (EU) 2024/1772 (RTS) Article 8(1).
 * <p>
 * An ICT-related incident is classified as MAJOR if and only if:
 * <ol>
 *   <li>Critical services are affected (Art. 6 gatekeeper), AND</li>
 *   <li>Either:
 *     <ul>
 *       <li>Art. 8(1)(a): Art. 9(5)(b) is met (successful, malicious, and unauthorised access that may result in data losses), OR</li>
 *       <li>Art. 8(1)(b): at least 2 materiality thresholds under Art. 9(1)–(6) are met (including Art. 9(5)(a) data losses as one threshold).</li>
 *     </ul>
 *   </li>
 * </ol>
 * When critical services are affected (or unknown) and the incident is not already definitively MAJOR,
 * any missing ({@code null}) regulatory metric sets {@code requiresHumanReview = true} instead of
 * silently treating missing data as non-major.
 * </p>
 */
@Component
public class RtsClassificationEngine {

    private final List<RegulatoryCriterion> criteria;

    /**
     * Constructs an {@code RtsClassificationEngine} with the ordered list of regulatory criteria beans.
     *
     * @param criteria list of Spring-managed {@link RegulatoryCriterion} component implementations
     */
    public RtsClassificationEngine(List<RegulatoryCriterion> criteria) {
        this.criteria = criteria;
    }

    /**
     * Evaluates an incoming incident request against all registered RTS criteria using the Article 8(1) formula.
     *
     * @param request the incident intake request containing telemetry, impact figures, and criticality flags
     * @return {@link ClassificationResult} with classification decision, rationale, triggered codes, and human-review status
     */
    public ClassificationResult evaluate(IncidentRequest request) {
        List<String> criteriaMet = new ArrayList<>();
        List<String> missingFields = new ArrayList<>();
        int materialityCount = 0;
        boolean criticalServiceAffected = false;
        boolean standaloneMajorTrigger = false;

        for (RegulatoryCriterion criterion : criteria) {
            missingFields.addAll(criterion.missingFields(request));

            List<String> codes = criterion.triggeredCodes(request);
            if (!codes.isEmpty()) {
                criteriaMet.addAll(codes);
            }

            if (criterion instanceof CriticalServiceCriterion) {
                criticalServiceAffected = criterion.isTriggered(request);
            } else {
                if (criterion.isStandaloneMajorTrigger(request)) {
                    standaloneMajorTrigger = true;
                }
                if (criterion.isMaterialityThreshold() && criterion.isTriggered(request)) {
                    materialityCount++;
                }
            }
        }

        if (request.isCriticalService() == null) {
            return new ClassificationResult(
                    false,
                    "REQUIRES HUMAN REVIEW: Critical service flag (RTS Art. 6) is missing; cannot determine major classification.",
                    criteriaMet,
                    true,
                    missingFields
            );
        }

        if (!criticalServiceAffected) {
            return new ClassificationResult(
                    false,
                    "Classified as NON-MAJOR under RTS Art. 8(1): Affected service is not designated as a critical service (Art. 6).",
                    criteriaMet,
                    false,
                    missingFields
            );
        }

        if (standaloneMajorTrigger) {
            return new ClassificationResult(
                    true,
                    "Classified as MAJOR under DORA RTS Art. 8(1)(a) & Art. 9(5)(b): Critical service affected with successful, malicious, and unauthorised access that may result in data losses.",
                    criteriaMet,
                    false,
                    missingFields
            );
        }

        if (materialityCount >= 2) {
            return new ClassificationResult(
                    true,
                    String.format("Classified as MAJOR under DORA RTS Art. 8(1)(b): Critical service affected with %d materiality thresholds met.", materialityCount),
                    criteriaMet,
                    false,
                    missingFields
            );
        }

        if (!missingFields.isEmpty()) {
            return new ClassificationResult(
                    false,
                    String.format(
                            "REQUIRES HUMAN REVIEW: Critical service affected, %d of required 2 materiality thresholds confirmed, and regulatory data is missing for %s.",
                            materialityCount,
                            missingFields
                    ),
                    criteriaMet,
                    true,
                    missingFields
            );
        }

        return new ClassificationResult(
                false,
                String.format("Classified as NON-MAJOR under RTS Art. 8(1): Critical service affected but only %d of required 2 materiality thresholds met.", materialityCount),
                criteriaMet,
                false,
                List.of()
        );
    }
}
