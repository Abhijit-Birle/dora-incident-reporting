package io.doraauditor.incident_svc.rules;

import io.doraauditor.incident_svc.dto.IncidentRequest;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * RTS (EU 2024/1772) Article 4 &amp; Article 9(4): Geographical spread.
 * <p>
 * Triggered when the incident has or is assessed to have an impact in 2 or more EU Member States.
 * </p>
 */
@Component
@Order(4)
public class GeographicSpreadCriterion implements RegulatoryCriterion {

    /** RTS Art. 9(4): 2 EU Member States. */
    public static final int GEOGRAPHIC_SPREAD_THRESHOLD = 2;

    /**
     * {@inheritDoc}
     */
    @Override
    public String criterionCode() {
        return "CROSS_BORDER_GEOGRAPHIC_SPREAD";
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String description() {
        return "Incident impacts 2 or more EU Member States (RTS Art. 4 / Art. 9(4))";
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean isTriggered(IncidentRequest request) {
        return request.geographicSpreadCount() != null
                && request.geographicSpreadCount() >= GEOGRAPHIC_SPREAD_THRESHOLD;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<String> missingFields(IncidentRequest request) {
        return request.geographicSpreadCount() == null ? List.of("geographicSpreadCount") : List.of();
    }
}
