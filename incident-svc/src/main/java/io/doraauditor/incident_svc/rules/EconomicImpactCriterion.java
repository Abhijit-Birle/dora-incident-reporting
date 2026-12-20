package io.doraauditor.incident_svc.rules;

import io.doraauditor.incident_svc.dto.IncidentRequest;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

/**
 * RTS (EU 2024/1772) Article 7 &amp; Article 9(6): Economic impact.
 * <p>
 * Triggered when gross direct and indirect <b>costs and losses</b> incurred by the financial entity
 * exceed or are likely to exceed EUR 100,000. Transaction volume is <em>excluded</em> from this
 * threshold (transaction impact is evaluated separately under Article 1 / Article 9(1)(d)–(e)).
 * </p>
 */
@Component
@Order(7)
public class EconomicImpactCriterion implements RegulatoryCriterion {

    /** RTS Art. 9(6): EUR 100,000.00 in costs and losses. */
    public static final BigDecimal ECONOMIC_THRESHOLD_EUR = new BigDecimal("100000.00");

    /**
     * {@inheritDoc}
     */
    @Override
    public String criterionCode() {
        return "ECONOMIC_IMPACT_EXCEEDS_100K";
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String description() {
        return "Direct and indirect costs and losses exceed €100,000 (RTS Art. 7 / Art. 9(6))";
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean isTriggered(IncidentRequest request) {
        return request.economicImpactAmount() != null
                && request.economicImpactAmount().compareTo(ECONOMIC_THRESHOLD_EUR) > 0;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<String> missingFields(IncidentRequest request) {
        return request.economicImpactAmount() == null ? List.of("economicImpactAmount") : List.of();
    }
}
