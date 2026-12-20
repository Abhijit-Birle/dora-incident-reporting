package io.doraauditor.incident_svc.rules;

import io.doraauditor.incident_svc.dto.IncidentRequest;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * RTS (EU 2024/1772) Article 6: Criticality of the services affected.
 * <p>
 * Mandatory gatekeeper under Article 8(1): an incident cannot be classified as MAJOR unless
 * it affects critical services (critical or important functions).
 * </p>
 */
@Component
@Order(6)
public class CriticalServiceCriterion implements RegulatoryCriterion {

    /**
     * {@inheritDoc}
     */
    @Override
    public String criterionCode() {
        return "CRITICAL_SERVICE_AFFECTED";
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String description() {
        return "Critical services / critical or important function impacted (RTS Art. 6 gatekeeper)";
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean isTriggered(IncidentRequest request) {
        return Boolean.TRUE.equals(request.isCriticalService());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<String> missingFields(IncidentRequest request) {
        return request.isCriticalService() == null ? List.of("isCriticalService") : List.of();
    }

    /**
     * Returns {@code false} because critical service criticality acts as the Article 8(1) prerequisite
     * gatekeeper, not as a materiality threshold under Article 9(1)–(6).
     *
     * @return {@code false}
     */
    @Override
    public boolean isMaterialityThreshold() {
        return false;
    }
}
