package io.doraauditor.incident_svc.rules;

import java.util.List;

/**
 * Output model encapsulating the outcome of a deterministic RTS (EU 2024/1772) Article 8(1) evaluation.
 *
 * @param isMajor             whether the incident meets the statutory threshold for a MAJOR ICT incident
 * @param reason              human-readable regulatory rationale citing the triggered criteria and legal basis
 * @param criteriaMet         machine-readable criterion codes triggered during evaluation
 * @param requiresHumanReview {@code true} when unknown ({@code null}) metrics prevent a definitive non-major result
 * @param missingFields       names of regulatory input fields that were {@code null} during evaluation
 */
public record ClassificationResult(
        boolean isMajor,
        String reason,
        List<String> criteriaMet,
        boolean requiresHumanReview,
        List<String> missingFields
) {}
