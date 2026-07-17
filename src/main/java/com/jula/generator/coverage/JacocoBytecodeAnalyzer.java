package com.jula.generator.coverage;

import com.jula.generator.domain.FailureCode;
import com.jula.generator.domain.MethodMetric;
import com.jula.generator.domain.PipelineException;
import com.jula.generator.domain.PipelineStage;
import org.jacoco.core.analysis.Analyzer;
import org.jacoco.core.analysis.CoverageBuilder;
import org.jacoco.core.analysis.IClassCoverage;
import org.jacoco.core.analysis.IMethodCoverage;
import org.jacoco.core.data.ExecutionDataStore;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Component
public class JacocoBytecodeAnalyzer {

    public List<MethodMetric> analyze(Path classFile) {
        if (!Files.isRegularFile(classFile)) {
            throw new PipelineException(FailureCode.CLASS_FILE_NOT_FOUND, PipelineStage.BYTECODE_ANALYSIS,
                    "Compiled class file not found: " + classFile);
        }
        try (InputStream input = Files.newInputStream(classFile)) {
            CoverageBuilder builder = new CoverageBuilder();
            Analyzer analyzer = new Analyzer(new ExecutionDataStore(), builder);
            analyzer.analyzeClass(input, classFile.toString());
            List<MethodMetric> metrics = new ArrayList<>();
            for (IClassCoverage classCoverage : builder.getClasses()) {
                for (IMethodCoverage method : classCoverage.getMethods()) {
                    metrics.add(new MethodMetric(
                            method.getName(), method.getDesc(), method.getFirstLine(), method.getLastLine(),
                            method.getInstructionCounter().getTotalCount(),
                            method.getBranchCounter().getTotalCount(),
                            method.getComplexityCounter().getTotalCount(),
                            method.getLineCounter().getTotalCount(),
                            method.getMethodCounter().getTotalCount()));
                }
            }
            return metrics.stream().sorted(Comparator.comparingInt(MethodMetric::firstLine)).toList();
        } catch (Exception ex) {
            throw new PipelineException(FailureCode.BYTECODE_ANALYSIS_FAILED, PipelineStage.BYTECODE_ANALYSIS,
                    "JaCoCo bytecode analysis failed for " + classFile, ex);
        }
    }
}
