package com.jula.generator.execution;

import com.jula.generator.config.JulaProperties;
import com.jula.generator.domain.GenerationRequest;
import com.jula.generator.domain.MavenModule;
import com.jula.generator.domain.TestExecutionResult;
import com.jula.generator.process.ProcessExecutor;
import com.jula.generator.process.ProcessResult;
import com.jula.generator.repository.MavenCommandFactory;
import org.springframework.stereotype.Component;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

@Component
public class CandidateTestRunner {
    private final ProcessExecutor processExecutor;
    private final MavenCommandFactory commandFactory;
    private final JulaProperties properties;
    private final SurefireReportParser reportParser;

    public CandidateTestRunner(ProcessExecutor processExecutor, MavenCommandFactory commandFactory,
                               JulaProperties properties, SurefireReportParser reportParser) {
        this.processExecutor = processExecutor;
        this.commandFactory = commandFactory;
        this.properties = properties;
        this.reportParser = reportParser;
    }

    public TestExecutionResult run(MavenModule module, GenerationRequest request,
                                   String testFqcn, String testMethodName) {
        List<String> command = new ArrayList<>(commandFactory.baseCommand(module, request));
        command.add("-Dtest=" + testFqcn + "#" + testMethodName);
        command.add("-DfailIfNoTests=false");
        command.add("test");
        ProcessResult process = processExecutor.execute(command, module.repositoryRoot(), properties.maven().timeout());
        Path reports = module.moduleRoot().resolve("target/surefire-reports");
        return reportParser.parse(reports, testFqcn, process.succeeded(), process.stdout(), process.stderr());
    }

    public TestExecutionResult runSuite(MavenModule module, GenerationRequest request, String testFqcn) {
        List<String> command = new ArrayList<>(commandFactory.baseCommand(module, request));
        command.add("-Dtest=" + testFqcn);
        command.add("-DfailIfNoTests=false");
        command.add("test");
        ProcessResult process = processExecutor.execute(command, module.repositoryRoot(), properties.maven().timeout());
        return reportParser.parse(module.moduleRoot().resolve("target/surefire-reports"),
                testFqcn, process.succeeded(), process.stdout(), process.stderr());
    }
}
