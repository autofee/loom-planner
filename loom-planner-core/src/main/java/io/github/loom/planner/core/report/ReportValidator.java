package io.github.loom.planner.core.report;

import io.github.loom.planner.sdk.model.context.ContextEntry;
import io.github.loom.planner.sdk.model.context.ContextLedger;
import io.github.loom.planner.sdk.model.report.Claim;
import io.github.loom.planner.sdk.model.report.ClaimKind;
import io.github.loom.planner.sdk.model.report.Evidence;
import io.github.loom.planner.sdk.model.report.EvidenceLedger;
import io.github.loom.planner.sdk.model.report.ReportContract;
import io.github.loom.planner.sdk.model.report.ReportValidation;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ReportValidator {

    public static final String FLAG_UNSUPPORTED = "UNSUPPORTED";
    public static final String FLAG_WEAK_SUPPORT = "WEAK_SUPPORT";
    public static final String FLAG_STRONG_ASSERTION = "STRONG_ASSERTION";
    public static final String FLAG_STRENGTH_MISMATCH = "STRENGTH_MISMATCH";
    public static final String FLAG_CONFLICTED = "CONFLICTED";

    private static final Pattern CLAIM_SPLIT = Pattern.compile("[。！？!?；;\\n]+");
    private static final Pattern TOKEN = Pattern.compile("[\\u4e00-\\u9fffA-Za-z0-9._%+\\-]+");
    private static final Pattern CHINESE = Pattern.compile("[\\u4e00-\\u9fff]+");
    private static final Pattern HEDGE = Pattern.compile("可能|大概|似乎|初步|预计|推测|估计|倾向于|大概率");
    private static final Pattern UNKNOWN = Pattern.compile("未知|无法确认|缺少|暂缺|不确定|未能验证");
    private static final Pattern ASSUMPTION = Pattern.compile("假设|假定|如果|前提是");
    private static final Pattern STRONG = Pattern.compile("一定|必然|确定|确认|已|成功|完成|显著|达到|明确");

    private static final float MIN_SUPPORT_SCORE = 0.12F;
    private static final float WEAK_SUPPORT_SCORE = 0.25F;
    private static final int MAX_EVIDENCE_PER_CLAIM = 3;

    public ReportValidation validate(Object output, ReportContract contract, EvidenceLedger ledger) {
        return validate(output, contract, ledger, null);
    }

    public ReportValidation validate(
            Object output,
            ReportContract contract,
            EvidenceLedger ledger,
            ContextLedger contextLedger
    ) {
        List<Evidence> evidence = new ArrayList<>();
        if (ledger != null) {
            evidence.addAll(ledger.all());
        }
        evidence.addAll(contextEvidence(contextLedger));
        return validateEvidence(output, contract, evidence);
    }

    private List<Evidence> contextEvidence(ContextLedger contextLedger) {
        List<Evidence> result = new ArrayList<>();
        if (contextLedger == null) {
            return result;
        }
        for (ContextEntry entry : contextLedger.all()) {
            if (entry.layer() == io.github.loom.planner.sdk.model.context.ContextLayer.RESOURCE
                    && !entry.evidenceIds().isEmpty()) {
                continue;
            }
            Set<String> tags = new LinkedHashSet<>(entry.tags());
            tags.add(entry.layer().name().toLowerCase(Locale.ROOT));
            tags.add(entry.key());
            result.add(new Evidence(
                    "context." + entry.id(),
                    entry.source(),
                    "CONTEXT_" + entry.layer().name(),
                    entry.content(),
                    tags,
                    entry.confidence(),
                    Set.of()
            ));
        }
        return result;
    }

    private ReportValidation validateEvidence(
            Object output,
            ReportContract contract,
            List<Evidence> evidence
    ) {
        ReportContract safeContract = contract == null ? ReportContract.defaults() : contract;
        String reportText = outputText(output);

        List<Claim> claims = extractClaims(reportText);
        List<Claim> validatedClaims = new ArrayList<>();
        int unsupportedClaims = 0;

        for (int i = 0; i < claims.size(); i++) {
            Claim claim = claims.get(i);
            List<ScoredEvidence> matches = rankEvidence(claim.text(), evidence);
            List<String> evidenceIds = new ArrayList<>();
            Set<String> flags = new LinkedHashSet<>();
            float supportScore = 0.0F;

            for (ScoredEvidence match : matches) {
                if (match.score() < MIN_SUPPORT_SCORE) {
                    continue;
                }
                evidenceIds.add(match.evidence().id());
                supportScore = Math.max(supportScore, match.score());
                if (hasConflict(match.evidence(), evidence)) {
                    flags.add(FLAG_CONFLICTED);
                }
                if (evidenceIds.size() >= MAX_EVIDENCE_PER_CLAIM) {
                    break;
                }
            }

            if (evidenceIds.isEmpty()) {
                unsupportedClaims++;
                flags.add(FLAG_UNSUPPORTED);
            } else if (supportScore < WEAK_SUPPORT_SCORE) {
                flags.add(FLAG_WEAK_SUPPORT);
            }

            if (claim.kind() == ClaimKind.FACT && STRONG.matcher(claim.text()).find()) {
                flags.add(FLAG_STRONG_ASSERTION);
                if (evidenceIds.isEmpty() || supportScore < WEAK_SUPPORT_SCORE) {
                    flags.add(FLAG_STRENGTH_MISMATCH);
                }
            }

            float confidence = Math.max(0.05F, Math.min(1.0F, supportScore));
            validatedClaims.add(Claim.of(
                    claim.id(),
                    claim.text(),
                    claim.kind(),
                    confidence,
                    evidenceIds,
                    flags
            ));
        }

        int claimCount = validatedClaims.size();
        float supportRatio = claimCount == 0
                ? 0.0F
                : (float) (claimCount - unsupportedClaims) / claimCount;
        float coverage = coverage(reportText, evidence, safeContract);
        float consistency = consistency(evidence);
        float evidenceScore = safeContract.minEvidenceCount() == 0
                ? 1.0F
                : Math.min(1.0F, (float) evidence.size() / safeContract.minEvidenceCount());
        float score = 0.40F * supportRatio
                + 0.25F * coverage
                + 0.20F * consistency
                + 0.15F * evidenceScore;

        boolean passed = claimCount > 0
                && supportRatio >= safeContract.minSupportRatio()
                && coverage >= safeContract.minCoverage()
                && consistency >= safeContract.minConsistency()
                && evidence.size() >= safeContract.minEvidenceCount()
                && validatedClaims.stream().noneMatch(claim -> claim.flags().contains(FLAG_STRENGTH_MISMATCH));

        List<String> issues = issues(
                claimCount,
                evidence.size(),
                supportRatio,
                coverage,
                consistency,
                safeContract,
                validatedClaims
        );

        return new ReportValidation(
                passed,
                score,
                supportRatio,
                coverage,
                consistency,
                evidence.size(),
                claimCount,
                unsupportedClaims,
                issues,
                validatedClaims,
                evidence
        );
    }

    private List<Claim> extractClaims(String reportText) {
        List<Claim> claims = new ArrayList<>();
        if (reportText == null || reportText.isBlank()) {
            return claims;
        }
        String[] parts = CLAIM_SPLIT.split(reportText);
        int ordinal = 1;
        for (String part : parts) {
            String text = part.trim();
            if (text.length() < 2) {
                continue;
            }
            claims.add(Claim.of(
                    "claim-" + ordinal++,
                    text,
                    classify(text),
                    0.0F,
                    List.of(),
                    Set.of()
            ));
        }
        if (claims.isEmpty()) {
            claims.add(Claim.of(
                    "claim-1",
                    reportText.trim(),
                    classify(reportText),
                    0.0F,
                    List.of(),
                    Set.of()
            ));
        }
        return claims;
    }

    private ClaimKind classify(String text) {
        String lower = text.toLowerCase(Locale.ROOT);
        if (UNKNOWN.matcher(lower).find()) {
            return ClaimKind.UNKNOWN;
        }
        if (ASSUMPTION.matcher(lower).find()) {
            return ClaimKind.ASSUMPTION;
        }
        if (HEDGE.matcher(lower).find()) {
            return ClaimKind.INFERENCE;
        }
        return ClaimKind.FACT;
    }

    private List<ScoredEvidence> rankEvidence(String claimText, List<Evidence> evidence) {
        Set<String> claimTokens = tokens(claimText);
        List<ScoredEvidence> scored = new ArrayList<>();
        for (Evidence item : evidence) {
            float score = similarity(claimTokens, item);
            if (score > 0.0F) {
                scored.add(new ScoredEvidence(item, score));
            }
        }
        scored.sort((left, right) -> Float.compare(right.score(), left.score()));
        return scored;
    }

    private float similarity(Set<String> claimTokens, Evidence evidence) {
        Set<String> evidenceTokens = tokens(evidence.content());
        if (claimTokens.isEmpty() || evidenceTokens.isEmpty()) {
            return 0.0F;
        }
        Set<String> intersection = new LinkedHashSet<>(claimTokens);
        intersection.retainAll(evidenceTokens);
        float base = (float) intersection.size() / Math.min(claimTokens.size(), evidenceTokens.size());

        Set<String> tagTokens = new LinkedHashSet<>();
        for (String tag : evidence.tags()) {
            tagTokens.addAll(tokens(tag));
        }
        Set<String> tagIntersection = new LinkedHashSet<>(claimTokens);
        tagIntersection.retainAll(tagTokens);
        float tagBoost = tagIntersection.isEmpty()
                ? 0.0F
                : (float) tagIntersection.size() / claimTokens.size();

        return Math.min(1.0F, base + 0.2F * tagBoost);
    }

    private Set<String> tokens(String text) {
        Set<String> result = new LinkedHashSet<>();
        if (text == null || text.isBlank()) {
            return result;
        }
        String lower = text.toLowerCase(Locale.ROOT);
        Matcher matcher = TOKEN.matcher(lower);
        while (matcher.find()) {
            String token = matcher.group();
            if (token.length() >= 2 && !CHINESE.matcher(token).matches()) {
                result.add(token);
                continue;
            }
            if (CHINESE.matcher(token).matches()) {
                if (token.length() == 1) {
                    result.add(token);
                    continue;
                }
                for (int i = 0; i < token.length() - 1; i++) {
                    result.add(token.substring(i, i + 2));
                }
            }
        }
        return result;
    }

    private float coverage(String reportText, List<Evidence> evidence, ReportContract contract) {
        int total = contract.requiredPoints().size() + contract.requiredEvidenceKeys().size();
        if (total == 0) {
            return 1.0F;
        }
        int covered = 0;
        for (String point : contract.requiredPoints()) {
            if (contains(reportText, point)) {
                covered++;
            }
        }
        Set<String> tags = new LinkedHashSet<>();
        for (Evidence item : evidence) {
            tags.addAll(item.tags());
        }
        for (String key : contract.requiredEvidenceKeys()) {
            if (tags.contains(key)) {
                covered++;
            }
        }
        return (float) covered / total;
    }

    private float consistency(List<Evidence> evidence) {
        if (evidence.size() < 2) {
            return 1.0F;
        }
        int pairs = 0;
        int conflicts = 0;
        for (int i = 0; i < evidence.size(); i++) {
            for (int j = i + 1; j < evidence.size(); j++) {
                pairs++;
                Evidence left = evidence.get(i);
                Evidence right = evidence.get(j);
                if (left.conflicts().contains(right.id()) || right.conflicts().contains(left.id())) {
                    conflicts++;
                }
            }
        }
        return pairs == 0 ? 1.0F : 1.0F - (float) conflicts / pairs;
    }

    private boolean hasConflict(Evidence target, List<Evidence> evidence) {
        for (Evidence item : evidence) {
            if (!item.id().equals(target.id())
                    && (target.conflicts().contains(item.id()) || item.conflicts().contains(target.id()))) {
                return true;
            }
        }
        return false;
    }

    private List<String> issues(
            int claimCount,
            int evidenceCount,
            float supportRatio,
            float coverage,
            float consistency,
            ReportContract contract,
            List<Claim> claims
    ) {
        List<String> issues = new ArrayList<>();
        if (claimCount == 0) {
            issues.add("报告未产生可校验观点");
        }
        if (evidenceCount < contract.minEvidenceCount()) {
            issues.add("有效证据数量不足：" + evidenceCount + " < " + contract.minEvidenceCount());
        }
        if (supportRatio < contract.minSupportRatio()) {
            issues.add("观点支撑率不足：" + String.format(Locale.ROOT, "%.2f", supportRatio)
                    + " < " + String.format(Locale.ROOT, "%.2f", contract.minSupportRatio()));
        }
        if (coverage < contract.minCoverage()) {
            issues.add("报告契约覆盖不足：" + String.format(Locale.ROOT, "%.2f", coverage)
                    + " < " + String.format(Locale.ROOT, "%.2f", contract.minCoverage()));
        }
        if (consistency < contract.minConsistency()) {
            issues.add("证据一致性不足：" + String.format(Locale.ROOT, "%.2f", consistency)
                    + " < " + String.format(Locale.ROOT, "%.2f", contract.minConsistency()));
        }
        for (Claim claim : claims) {
            if (claim.flags().contains(FLAG_STRENGTH_MISMATCH)) {
                issues.add("强断言缺少强证据：" + claim.text());
            }
        }
        return issues;
    }

    private String outputText(Object output) {
        if (output == null) {
            return "";
        }
        if (output instanceof String text) {
            return text;
        }
        return String.valueOf(output);
    }

    private boolean contains(String text, String part) {
        if (part == null || part.isBlank()) {
            return true;
        }
        return text != null && text.toLowerCase(Locale.ROOT).contains(part.toLowerCase(Locale.ROOT));
    }

    private record ScoredEvidence(Evidence evidence, float score) {
    }
}
