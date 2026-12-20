package io.doraauditor.incident_svc.rules;

import io.doraauditor.incident_svc.dto.IncidentRequest;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * RTS (EU 2024/1772) Article 2 &amp; Article 9(2): Reputational impact.
 * <p>
 * Triggered when any condition in Article 2(a)–(d) is fulfilled: media coverage, repetitive
 * complaints from clients/counterparts, inability to meet regulatory requirements, or material
 * loss of clients or financial counterparts.
 * </p>
 */
@Component
@Order(2)
public class ReputationalImpactCriterion implements RegulatoryCriterion {

    /**
     * {@inheritDoc}
     */
    @Override
    public String criterionCode() {
        return "REPUTATIONAL_IMPACT_REPORTED";
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String description() {
        return "Reputational impact condition met under RTS Art. 2(a)-(d) / Art. 9(2)";
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean isTriggered(IncidentRequest request) {
        return Boolean.TRUE.equals(request.reputationalImpact());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<String> missingFields(IncidentRequest request) {
        return request.reputationalImpact() == null ? List.of("reputationalImpact") : List.of();
    }
}
