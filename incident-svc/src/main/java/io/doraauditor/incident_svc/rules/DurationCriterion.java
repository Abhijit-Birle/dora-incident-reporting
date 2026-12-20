package io.doraauditor.incident_svc.rules;

import io.doraauditor.incident_svc.dto.IncidentRequest;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * RTS (EU 2024/1772) Article 3 &amp; Article 9(3): Duration and service downtime.
 * <p>
 * Counts as a single materiality threshold under Article 8(1)(b) when either condition is met:
 * <ul>
 *   <li>Art. 9(3)(a): total incident duration exceeds 24 hours (1,440 minutes)</li>
 *   <li>Art. 9(3)(b): service downtime exceeds 2 hours (120 minutes) for critical or important functions</li>
 * </ul>
 * </p>
 */
@Component
@Order(3)
public class DurationCriterion implements RegulatoryCriterion {

    /** RTS Art. 9(3)(a): 1,440 minutes (24 hours) total incident duration. */
    public static final long INCIDENT_DURATION_MINUTES_THRESHOLD = 1_440L;

    /** RTS Art. 9(3)(b): 120 minutes (2 hours) service downtime. */
    public static final long DOWNTIME_MINUTES_THRESHOLD = 120L;

    /**
     * {@inheritDoc}
     */
    @Override
    public String criterionCode() {
        return "DURATION_OR_DOWNTIME_EXCEEDED";
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String description() {
        return "Incident duration exceeds 24 hours or service downtime exceeds 2 hours (RTS Art. 3 / Art. 9(3))";
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean isTriggered(IncidentRequest request) {
        return !triggeredCodes(request).isEmpty();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<String> triggeredCodes(IncidentRequest request) {
        List<String> codes = new ArrayList<>();
        if (request.durationMinutes() != null && request.durationMinutes() > INCIDENT_DURATION_MINUTES_THRESHOLD) {
            codes.add("DURATION_EXCEEDS_24_HOURS");
        }
        if (request.serviceDowntimeMinutes() != null && request.serviceDowntimeMinutes() > DOWNTIME_MINUTES_THRESHOLD) {
            codes.add("DOWNTIME_EXCEEDS_2_HOURS");
        }
        return codes;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<String> missingFields(IncidentRequest request) {
        if (isTriggered(request)) {
            return List.of();
        }
        List<String> missing = new ArrayList<>();
        if (request.durationMinutes() == null) {
            missing.add("durationMinutes");
        }
        if (request.serviceDowntimeMinutes() == null) {
            missing.add("serviceDowntimeMinutes");
        }
        return missing;
    }
}
