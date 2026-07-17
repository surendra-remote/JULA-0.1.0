package com.jula.generator.coverage;

import com.jula.generator.domain.BranchObjective;
import com.jula.generator.domain.CoverageSnapshot;
import com.jula.generator.domain.GenerationObjective;
import com.jula.generator.domain.SourceMethodModel;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Component
public class GenerationObjectiveFactory {

    public List<GenerationObjective> initialObjectives(SourceMethodModel method, int budget) {
        List<GenerationObjective> out = new ArrayList<>();
        out.add(new GenerationObjective(method.id() + ":BASELINE",
                GenerationObjective.ObjectiveKind.BASELINE,
                "Generate the primary valid execution path for this method.",
                lineRange(method.beginLine(), method.endLine()), method.source()));
        for (BranchObjective branch : method.branchObjectives()) {
            if (out.size() >= budget) break;
            GenerationObjective.ObjectiveKind kind = switch (branch.kind()) {
                case "IF", "TERNARY" -> branch.desiredOutcome().equals("TRUE")
                        ? GenerationObjective.ObjectiveKind.BRANCH_TRUE
                        : GenerationObjective.ObjectiveKind.BRANCH_FALSE;
                case "FOREACH", "FOR", "WHILE", "DO_WHILE" -> GenerationObjective.ObjectiveKind.LOOP_BODY;
                case "SWITCH" -> GenerationObjective.ObjectiveKind.SWITCH_ARM;
                case "CATCH", "THROW" -> GenerationObjective.ObjectiveKind.EXCEPTION_PATH;
                default -> GenerationObjective.ObjectiveKind.COVERAGE_GAP;
            };
            out.add(new GenerationObjective(method.id() + ":" + branch.id(), kind,
                    branch.kind() + " condition `" + branch.condition() + "` outcome " + branch.desiredOutcome(),
                    lineRange(branch.beginLine(), branch.endLine()), branch.sourceExcerpt()));
        }
        return out;
    }

    public GenerationObjective coverageGap(SourceMethodModel method, CoverageSnapshot snapshot, int sequence) {
        Set<Integer> lines = new LinkedHashSet<>();
        snapshot.uncoveredBranchLines().stream()
                .map(CoverageSnapshot.UncoveredBranchLine::line)
                .filter(line -> line >= method.beginLine() && line <= method.endLine())
                .limit(8).forEach(lines::add);
        snapshot.uncoveredLines().stream()
                .filter(line -> line >= method.beginLine() && line <= method.endLine())
                .limit(12).forEach(lines::add);
        return new GenerationObjective(method.id() + ":COVERAGE_GAP_" + sequence,
                GenerationObjective.ObjectiveKind.COVERAGE_GAP,
                "Cover the still-uncovered lines/branch outcomes: " + lines,
                List.copyOf(lines), extractLines(method.source(), method.beginLine(), lines));
    }

    private List<Integer> lineRange(int begin, int end) {
        if (begin < 0 || end < begin) return List.of();
        List<Integer> values = new ArrayList<>();
        for (int i = begin; i <= end && values.size() < 100; i++) values.add(i);
        return values;
    }

    private String extractLines(String source, int methodStart, Set<Integer> absoluteLines) {
        if (absoluteLines.isEmpty()) return source;
        String[] lines = source.split("\\R", -1);
        int min = absoluteLines.stream().min(Integer::compareTo).orElse(methodStart);
        int max = absoluteLines.stream().max(Integer::compareTo).orElse(min);
        int from = Math.max(0, min - methodStart - 4);
        int to = Math.min(lines.length, max - methodStart + 5);
        StringBuilder out = new StringBuilder();
        for (int i = from; i < to; i++) {
            out.append(methodStart + i).append(": ").append(lines[i]).append(System.lineSeparator());
        }
        return out.toString();
    }
}
