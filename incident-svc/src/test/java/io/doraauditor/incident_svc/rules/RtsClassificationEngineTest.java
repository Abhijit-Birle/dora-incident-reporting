package io.doraauditor.incident_svc.rules;

import io.doraauditor.incident_svc.dto.IncidentRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RtsClassificationEngineTest {

    private RtsClassificationEngine engine;

    @BeforeEach
    void setUp() {
        List<RegulatoryCriterion> criteria = List.of(
                new AffectedClientsCriterion(),
                new ReputationalImpactCriterion(),
                new DurationCriterion(),
                new GeographicSpreadCriterion(),
                new DataIntegrityCriterion(),
                new CriticalServiceCriterion(),
                new EconomicImpactCriterion()
        );
        engine = new RtsClassificationEngine(criteria);
    }

    private IncidentRequest createRequest(
            Boolean isCritical,
            Long clients,
            Double clientPct,
            Double counterpartPct,
            Double txnCountPct,
            Double txnValuePct,
            Long durationMinutes,
            Long serviceDowntimeMinutes,
            BigDecimal economicImpact,
            Boolean dataLoss,
            Boolean maliciousAccess,
            Boolean reputationalImpact,
            Integer geoSpread
    ) {
        Instant now = Instant.now();
        return new IncidentRequest(
                "DATADOG",
                "evt-101",
                now,
                now,
                "Payment Latency Spike",
                "Detailed anomaly log",
                "payment-api",
                "CRITICAL",
                "s3://logs/payment-101.log",
                isCritical,
                clients,
                clientPct,
                counterpartPct,
                txnCountPct,
                txnValuePct,
                durationMinutes,
                serviceDowntimeMinutes,
                economicImpact,
                dataLoss,
                maliciousAccess,
                reputationalImpact,
                geoSpread
        );
    }

    @Test
    @DisplayName("Should classify as NON-MAJOR when service is not critical even with high client impact")
    void shouldClassifyNonMajor_WhenServiceNotCritical() {
        IncidentRequest request = createRequest(
                false, 500_000L, 25.0, 50.0, 20.0, 20.0,
                1500L, 300L, new BigDecimal("500000.00"), false, true, true, 3
        );

        ClassificationResult result = engine.evaluate(request);

        assertThat(result.isMajor()).isFalse();
        assertThat(result.requiresHumanReview()).isFalse();
        assertThat(result.reason()).contains("not designated as a critical service");
    }

    @Test
    @DisplayName("Should classify as MAJOR when critical service and malicious unauthorised access (Art. 9(5)(b))")
    void shouldClassifyMajor_WhenMaliciousUnauthorizedAccess() {
        IncidentRequest request = createRequest(
                true, 100L, 0.1, 0.0, 0.0, 0.0,
                15L, 0L, BigDecimal.ZERO, false, true, false, 1
        );

        ClassificationResult result = engine.evaluate(request);

        assertThat(result.isMajor()).isTrue();
        assertThat(result.requiresHumanReview()).isFalse();
        assertThat(result.criteriaMet()).contains("CRITICAL_SERVICE_AFFECTED", "MALICIOUS_UNAUTHORIZED_ACCESS");
        assertThat(result.reason()).contains("Art. 8(1)(a)").contains("Art. 9(5)(b)");
    }

    @Test
    @DisplayName("Should classify as NON-MAJOR when data loss (Art. 9(5)(a)) is the only threshold met without malicious access")
    void shouldClassifyNonMajor_WhenDataIntegrityImpactedAlone() {
        IncidentRequest request = createRequest(
                true, 100L, 0.1, 0.0, 0.0, 0.0,
                15L, 0L, BigDecimal.ZERO, true, false, false, 1
        );

        ClassificationResult result = engine.evaluate(request);

        assertThat(result.isMajor()).isFalse();
        assertThat(result.requiresHumanReview()).isFalse();
        assertThat(result.criteriaMet()).contains("CRITICAL_SERVICE_AFFECTED", "DATA_LOSS_ADVERSE_IMPACT");
        assertThat(result.reason()).contains("only 1 of required 2");
    }

    @Test
    @DisplayName("Should classify as MAJOR when data loss (Art. 9(5)(a)) combines with one other threshold")
    void shouldClassifyMajor_WhenDataIntegrityCombinesWithOneOtherThreshold() {
        IncidentRequest request = createRequest(
                true, 100L, 0.1, 0.0, 0.0, 0.0,
                15L, 0L, BigDecimal.ZERO, true, false, true, 1
        );

        ClassificationResult result = engine.evaluate(request);

        assertThat(result.isMajor()).isTrue();
        assertThat(result.criteriaMet()).contains(
                "CRITICAL_SERVICE_AFFECTED", "DATA_LOSS_ADVERSE_IMPACT", "REPUTATIONAL_IMPACT_REPORTED"
        );
    }

    @Test
    @DisplayName("Should classify as MAJOR when critical service meets 2 materiality thresholds (clients + downtime > 2h)")
    void shouldClassifyMajor_WhenTwoMaterialityThresholdsMet() {
        IncidentRequest request = createRequest(
                true, 150_000L, 5.0, 0.0, 0.0, 0.0,
                150L, 150L, BigDecimal.ZERO, false, false, false, 1
        );

        ClassificationResult result = engine.evaluate(request);

        assertThat(result.isMajor()).isTrue();
        assertThat(result.criteriaMet()).contains(
                "CRITICAL_SERVICE_AFFECTED",
                "CLIENTS_AFFECTED_THRESHOLD_EXCEEDED",
                "DOWNTIME_EXCEEDS_2_HOURS"
        );
        assertThat(result.reason()).contains("2 materiality thresholds met");
    }

    @Test
    @DisplayName("Should not trigger duration threshold when total incident duration is 150 min (<= 24h) and downtime is 0")
    void shouldNotTriggerDurationThreshold_WhenTotalDurationUnder24Hours() {
        IncidentRequest request = createRequest(
                true, 150_000L, 5.0, 0.0, 0.0, 0.0,
                150L, 0L, BigDecimal.ZERO, false, false, false, 1
        );

        ClassificationResult result = engine.evaluate(request);

        assertThat(result.isMajor()).isFalse();
        assertThat(result.requiresHumanReview()).isFalse();
        assertThat(result.criteriaMet()).doesNotContain("DURATION_EXCEEDS_24_HOURS", "DOWNTIME_EXCEEDS_2_HOURS");
    }

    @Test
    @DisplayName("Should trigger duration threshold when total incident duration exceeds 24h even if downtime <= 2h")
    void shouldClassifyMajor_WhenDurationExceeds24HoursAndEconomicExceeds100k() {
        IncidentRequest request = createRequest(
                true, 1_000L, 1.0, 0.0, 0.0, 0.0,
                1_441L, 30L, new BigDecimal("100000.01"), false, false, false, 1
        );

        ClassificationResult result = engine.evaluate(request);

        assertThat(result.isMajor()).isTrue();
        assertThat(result.criteriaMet()).contains(
                "CRITICAL_SERVICE_AFFECTED",
                "DURATION_EXCEEDS_24_HOURS",
                "ECONOMIC_IMPACT_EXCEEDS_100K"
        );
    }

    @Test
    @DisplayName("Should count multiple Art. 9(1) sub-thresholds (counterparts + transactions) as only 1 materiality threshold")
    void shouldCountArt9Paragraph1SubThresholdsAsSingleCriterion() {
        IncidentRequest request = createRequest(
                true, 100L, 0.1, 35.0, 15.0, 12.0,
                30L, 0L, BigDecimal.ZERO, false, false, false, 1
        );

        ClassificationResult result = engine.evaluate(request);

        assertThat(result.isMajor()).isFalse();
        assertThat(result.criteriaMet()).contains(
                "FINANCIAL_COUNTERPARTS_THRESHOLD_EXCEEDED",
                "TRANSACTIONS_COUNT_THRESHOLD_EXCEEDED",
                "TRANSACTIONS_VALUE_THRESHOLD_EXCEEDED"
        );
        assertThat(result.reason()).contains("only 1 of required 2");
    }

    @Test
    @DisplayName("Should classify as NON-MAJOR when critical service meets only 1 materiality threshold")
    void shouldClassifyNonMajor_WhenOnlyOneMaterialityThresholdMet() {
        IncidentRequest request = createRequest(
                true, 150_000L, 2.0, 0.0, 0.0, 0.0,
                30L, 0L, new BigDecimal("5000.00"), false, false, false, 1
        );

        ClassificationResult result = engine.evaluate(request);

        assertThat(result.isMajor()).isFalse();
        assertThat(result.requiresHumanReview()).isFalse();
        assertThat(result.reason()).contains("only 1 of required 2 materiality thresholds met");
    }

    @Test
    @DisplayName("Should classify as MAJOR when economic impact > 100k EUR and geographic spread >= 2 Member States")
    void shouldClassifyMajor_WhenEconomicAndGeographicThresholdsMet() {
        IncidentRequest request = createRequest(
                true, 10_000L, 1.0, 0.0, 0.0, 0.0,
                45L, 0L, new BigDecimal("250000.00"), false, false, false, 3
        );

        ClassificationResult result = engine.evaluate(request);

        assertThat(result.isMajor()).isTrue();
        assertThat(result.criteriaMet()).contains(
                "CRITICAL_SERVICE_AFFECTED",
                "ECONOMIC_IMPACT_EXCEEDS_100K",
                "CROSS_BORDER_GEOGRAPHIC_SPREAD"
        );
    }

    @Test
    @DisplayName("Should flag requiresHumanReview when critical service is affected and regulatory metrics are missing")
    void shouldFlagHumanReview_WhenCriticalServiceAndMetricsMissing() {
        IncidentRequest request = createRequest(
                true, null, null, null, null, null,
                30L, 0L, BigDecimal.ZERO, null, null, false, 1
        );

        ClassificationResult result = engine.evaluate(request);

        assertThat(result.isMajor()).isFalse();
        assertThat(result.requiresHumanReview()).isTrue();
        assertThat(result.missingFields()).contains(
                "affectedClientsCount",
                "affectedClientsPercentage",
                "affectedFinancialCounterpartsPercentage",
                "affectedTransactionsPercentage",
                "affectedTransactionsValuePercentage",
                "dataIntegrityImpacted",
                "maliciousUnauthorizedAccess"
        );
        assertThat(result.reason()).contains("REQUIRES HUMAN REVIEW");
    }

    @Test
    @DisplayName("Should not require human review when 2 thresholds are already confirmed despite missing fields")
    void shouldNotRequireHumanReview_WhenAlreadyDefinitivelyMajor() {
        IncidentRequest request = createRequest(
                true, null, null, null, null, null,
                1500L, null, new BigDecimal("250000.00"), null, null, false, 1
        );

        ClassificationResult result = engine.evaluate(request);

        assertThat(result.isMajor()).isTrue();
        assertThat(result.requiresHumanReview()).isFalse();
    }
}
