package io.doraauditor.incident_svc.rules;

import io.doraauditor.incident_svc.dto.IncidentRequest;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * RTS (EU 2024/1772) Article 1 &amp; Article 9(1): Clients, financial counterparts, and transactions affected.
 * <p>
 * Counts as a single materiality threshold under Article 8(1)(b) when any of the following are breached:
 * <ul>
 *   <li>Art. 9(1)(a): affected clients &gt; 10% of clients using the affected service</li>
 *   <li>Art. 9(1)(b): affected clients &gt; 100,000</li>
 *   <li>Art. 9(1)(c): affected financial counterparts &gt; 30% of counterparts related to the affected service</li>
 *   <li>Art. 9(1)(d): affected transactions &gt; 10% of daily average transaction count</li>
 *   <li>Art. 9(1)(e): value of affected transactions &gt; 10% of daily average transaction value</li>
 * </ul>
 * </p>
 */
@Component
@Order(1)
public class AffectedClientsCriterion implements RegulatoryCriterion {

    /** RTS Art. 9(1)(b): 100,000 affected clients. */
    public static final long ABSOLUTE_CLIENT_THRESHOLD = 100_000L;

    /** RTS Art. 9(1)(a): 10.0% of clients using the affected service. */
    public static final double PERCENTAGE_CLIENT_THRESHOLD = 10.0;

    /** RTS Art. 9(1)(c): 30.0% of financial counterparts related to the affected service. */
    public static final double COUNTERPART_PERCENTAGE_THRESHOLD = 30.0;

    /** RTS Art. 9(1)(d): 10.0% of daily average number of transactions. */
    public static final double TRANSACTIONS_COUNT_PERCENTAGE_THRESHOLD = 10.0;

    /** RTS Art. 9(1)(e): 10.0% of daily average value of transactions. */
    public static final double TRANSACTIONS_VALUE_PERCENTAGE_THRESHOLD = 10.0;

    /**
     * {@inheritDoc}
     */
    @Override
    public String criterionCode() {
        return "CLIENTS_COUNTERPARTS_TRANSACTIONS_EXCEEDED";
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String description() {
        return "Affected clients (>100k or >10%), financial counterparts (>30%), or transactions (>10% daily avg count/value) breached (RTS Art. 1 / Art. 9(1))";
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
        boolean clientsExceeded = (request.affectedClientsCount() != null
                && request.affectedClientsCount() > ABSOLUTE_CLIENT_THRESHOLD)
                || (request.affectedClientsPercentage() != null
                && request.affectedClientsPercentage() > PERCENTAGE_CLIENT_THRESHOLD);
        if (clientsExceeded) {
            codes.add("CLIENTS_AFFECTED_THRESHOLD_EXCEEDED");
        }
        if (request.affectedFinancialCounterpartsPercentage() != null
                && request.affectedFinancialCounterpartsPercentage() > COUNTERPART_PERCENTAGE_THRESHOLD) {
            codes.add("FINANCIAL_COUNTERPARTS_THRESHOLD_EXCEEDED");
        }
        if (request.affectedTransactionsPercentage() != null
                && request.affectedTransactionsPercentage() > TRANSACTIONS_COUNT_PERCENTAGE_THRESHOLD) {
            codes.add("TRANSACTIONS_COUNT_THRESHOLD_EXCEEDED");
        }
        if (request.affectedTransactionsValuePercentage() != null
                && request.affectedTransactionsValuePercentage() > TRANSACTIONS_VALUE_PERCENTAGE_THRESHOLD) {
            codes.add("TRANSACTIONS_VALUE_THRESHOLD_EXCEEDED");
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
        if (request.affectedClientsCount() == null) {
            missing.add("affectedClientsCount");
        }
        if (request.affectedClientsPercentage() == null) {
            missing.add("affectedClientsPercentage");
        }
        if (request.affectedFinancialCounterpartsPercentage() == null) {
            missing.add("affectedFinancialCounterpartsPercentage");
        }
        if (request.affectedTransactionsPercentage() == null) {
            missing.add("affectedTransactionsPercentage");
        }
        if (request.affectedTransactionsValuePercentage() == null) {
            missing.add("affectedTransactionsValuePercentage");
        }
        return missing;
    }
}
