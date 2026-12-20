package io.doraauditor.incident_svc.rules;

import io.doraauditor.incident_svc.dto.IncidentRequest;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * RTS (EU 2024/1772) Article 5 &amp; Article 9(5): Data losses.
 * <p>
 * Distinguishes the two distinct legal pathways under Article 8(1):
 * <ul>
 *   <li><b>Art. 9(5)(a)</b> ({@code dataIntegrityImpacted}): impact on availability, authenticity,
 *       integrity, or confidentiality of data with adverse impact on business objectives or
 *       regulatory compliance. Counts as <b>one</b> materiality threshold toward the 2+ rule in Art. 8(1)(b).</li>
 *   <li><b>Art. 9(5)(b)</b> ({@code maliciousUnauthorizedAccess}): successful, malicious, and
 *       unauthorised access to network and information systems that may result in data losses.
 *       Acts as a <b>standalone</b> major-incident trigger under Art. 8(1)(a) when critical services
 *       (Art. 6) are affected.</li>
 * </ul>
 * </p>
 */
@Component
@Order(5)
public class DataIntegrityCriterion implements RegulatoryCriterion {

    /**
     * {@inheritDoc}
     */
    @Override
    public String criterionCode() {
        return "DATA_LOSS_ADVERSE_IMPACT";
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String description() {
        return "Data loss adversely impacting business/regulatory obligations (RTS Art. 5 / Art. 9(5)(a)) or malicious unauthorised access (Art. 9(5)(b))";
    }

    /**
     * Evaluates Article 9(5)(a) only (counts as one materiality threshold under Article 8(1)(b)).
     * Article 9(5)(b) is evaluated via {@link #isStandaloneMajorTrigger(IncidentRequest)}.
     *
     * @param request the incident intake request
     * @return {@code true} if {@link IncidentRequest#dataIntegrityImpacted()} is {@code Boolean.TRUE}
     */
    @Override
    public boolean isTriggered(IncidentRequest request) {
        return Boolean.TRUE.equals(request.dataIntegrityImpacted());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean isStandaloneMajorTrigger(IncidentRequest request) {
        return Boolean.TRUE.equals(request.maliciousUnauthorizedAccess());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<String> triggeredCodes(IncidentRequest request) {
        List<String> codes = new ArrayList<>();
        if (Boolean.TRUE.equals(request.dataIntegrityImpacted())) {
            codes.add("DATA_LOSS_ADVERSE_IMPACT");
        }
        if (Boolean.TRUE.equals(request.maliciousUnauthorizedAccess())) {
            codes.add("MALICIOUS_UNAUTHORIZED_ACCESS");
        }
        return codes;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<String> missingFields(IncidentRequest request) {
        List<String> missing = new ArrayList<>();
        if (request.dataIntegrityImpacted() == null) {
            missing.add("dataIntegrityImpacted");
        }
        if (request.maliciousUnauthorizedAccess() == null) {
            missing.add("maliciousUnauthorizedAccess");
        }
        return missing;
    }
}
