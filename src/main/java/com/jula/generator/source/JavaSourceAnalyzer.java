package com.jula.generator.source;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ParseResult;
import com.github.javaparser.ParserConfiguration;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.Modifier;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.body.ConstructorDeclaration;
import com.github.javaparser.ast.body.EnumDeclaration;
import com.github.javaparser.ast.body.FieldDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.body.RecordDeclaration;
import com.github.javaparser.ast.body.TypeDeclaration;
import com.github.javaparser.ast.body.VariableDeclarator;
import com.github.javaparser.ast.expr.MethodCallExpr;
import com.github.javaparser.ast.type.ClassOrInterfaceType;
import com.jula.generator.domain.BranchObjective;
import com.jula.generator.domain.FailureCode;
import com.jula.generator.domain.FieldModel;
import com.jula.generator.domain.MethodParameterModel;
import com.jula.generator.domain.PipelineException;
import com.jula.generator.domain.PipelineStage;
import com.jula.generator.domain.SourceClassModel;
import com.jula.generator.domain.SourceMethodModel;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
public class JavaSourceAnalyzer {
    private static final Set<String> SIMPLE_NON_COLLABORATORS = Set.of(
            "String", "Boolean", "Byte", "Short", "Integer", "Long", "Float", "Double",
            "Character", "BigDecimal", "BigInteger", "LocalDate", "LocalDateTime", "Instant",
            "Logger", "Class");
    private static final Set<String> INJECTION_ANNOTATIONS = Set.of(
            "Autowired", "Inject", "Resource", "MockBean", "MockitoBean");

    private final BranchObjectiveExtractor branchObjectiveExtractor;

    public JavaSourceAnalyzer(BranchObjectiveExtractor branchObjectiveExtractor) {
        this.branchObjectiveExtractor = branchObjectiveExtractor;
    }

    public SourceClassModel analyze(Path sourcePath) {
        try {
            String source = Files.readString(sourcePath);
            ParserConfiguration config = new ParserConfiguration()
                    .setLanguageLevel(ParserConfiguration.LanguageLevel.BLEEDING_EDGE)
                    .setAttributeComments(false);
            ParseResult<CompilationUnit> result = new JavaParser(config).parse(source);
            if (!result.isSuccessful() || result.getResult().isEmpty()) {
                throw new PipelineException(FailureCode.SOURCE_PARSE_FAILED, PipelineStage.SOURCE_ANALYSIS,
                        "JavaParser failed for " + sourcePath + ": " + result.getProblems());
            }
            CompilationUnit unit = result.getResult().orElseThrow();
            TypeDeclaration<?> primary = unit.getPrimaryType().orElseGet(() -> unit.getTypes().get(0));
            String packageName = unit.getPackageDeclaration().map(value -> value.getNameAsString()).orElse("");
            String className = primary.getNameAsString();
            String fqcn = packageName.isBlank() ? className : packageName + "." + className;

            List<FieldModel> fields = new ArrayList<>(primary.getFields().stream()
                    .flatMap(field -> field.getVariables().stream().map(variable -> toField(field, variable)))
                    .toList());
            if (primary instanceof RecordDeclaration recordDeclaration) {
                recordDeclaration.getParameters().forEach(component -> fields.add(new FieldModel(
                        component.getNameAsString(), component.getTypeAsString(), Set.of("private", "final"),
                        component.getAnnotations().stream().map(value -> value.getName().getIdentifier()).toList(),
                        false, false, true, "record component")));
            }
            List<SourceMethodModel> methods = new ArrayList<>();
            Map<String, SourceMethodModel> byId = new LinkedHashMap<>();
            for (MethodDeclaration method : primary.getMethods()) {
                SourceMethodModel model = toMethod(method);
                methods.add(model);
                byId.put(model.id(), model);
            }
            List<String> constructors = constructorContracts(primary, className, fields);
            return new SourceClassModel(
                    sourcePath.toAbsolutePath().normalize(), packageName, className, fqcn,
                    kind(primary), modifiers(primary.getModifiers()), annotations(primary),
                    unit.getImports().stream().map(Object::toString).map(String::strip).toList(),
                    fields, methods, constructors, source, byId);
        } catch (PipelineException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new PipelineException(FailureCode.SOURCE_PARSE_FAILED, PipelineStage.SOURCE_ANALYSIS,
                    "Unable to parse " + sourcePath, ex);
        }
    }

    private FieldModel toField(FieldDeclaration declaration, VariableDeclarator variable) {
        String type = variable.getTypeAsString();
        Set<String> modifiers = modifiers(declaration.getModifiers());
        List<String> annotations = annotations(declaration);
        boolean configuration = annotations.stream().anyMatch(value -> value.equals("Value"));
        boolean injected = annotations.stream().anyMatch(INJECTION_ANNOTATIONS::contains);
        boolean staticFinal = modifiers.contains("static") && modifiers.contains("final");
        boolean initialized = variable.getInitializer().isPresent();
        String simpleType = simpleType(type);
        boolean primitive = variable.getType().isPrimitiveType();
        boolean collaborator = !staticFinal && !configuration && !primitive
                && !SIMPLE_NON_COLLABORATORS.contains(simpleType)
                && !simpleType.endsWith("[]")
                && (injected || !initialized);
        return new FieldModel(variable.getNameAsString(), type, modifiers, annotations,
                collaborator, configuration, initialized,
                variable.getInitializer().map(Object::toString).orElse(""));
    }

    private SourceMethodModel toMethod(MethodDeclaration method) {
        List<MethodParameterModel> parameters = method.getParameters().stream()
                .map(parameter -> new MethodParameterModel(parameter.getNameAsString(), parameter.getTypeAsString()))
                .toList();
        String id = method.getNameAsString() + "(" + String.join(",",
                parameters.stream().map(MethodParameterModel::type).toList()) + ")";
        Set<String> calls = new LinkedHashSet<>();
        method.findAll(MethodCallExpr.class).forEach(call -> calls.add(call.getNameAsString()));
        Set<String> referencedTypes = new LinkedHashSet<>();
        referencedTypes.add(method.getTypeAsString());
        parameters.forEach(parameter -> referencedTypes.add(parameter.type()));
        method.findAll(ClassOrInterfaceType.class)
                .forEach(type -> referencedTypes.add(type.getNameWithScope()));
        List<BranchObjective> objectives = branchObjectiveExtractor.extract(method);
        return new SourceMethodModel(
                id,
                method.getNameAsString(),
                method.getDeclarationAsString(false, false, true),
                method.getTypeAsString(), parameters,
                modifiers(method.getModifiers()), annotations(method),
                method.getBegin().map(p -> p.line).orElse(-1),
                method.getEnd().map(p -> p.line).orElse(-1),
                method.toString(), calls, referencedTypes, objectives);
    }


    private List<String> constructorContracts(TypeDeclaration<?> primary, String className, List<FieldModel> fields) {
        List<String> contracts = new ArrayList<>(primary.getConstructors().stream()
                .map(ConstructorDeclaration::getDeclarationAsString).toList());
        if (primary instanceof RecordDeclaration) {
            contracts.add("public " + className + "(" + String.join(", ", fields.stream()
                    .map(field -> field.type() + " " + field.name()).toList()) + ") [record canonical]");
        }
        List<String> typeAnnotations = annotations(primary);
        List<FieldModel> instanceFields = fields.stream()
                .filter(field -> !field.modifiers().contains("static")).toList();
        if (typeAnnotations.contains("NoArgsConstructor")) {
            contracts.add("public " + className + "()");
        }
        if (typeAnnotations.contains("AllArgsConstructor")) {
            contracts.add(constructorSignature(className, instanceFields));
        }
        if (typeAnnotations.contains("RequiredArgsConstructor")) {
            List<FieldModel> required = instanceFields.stream()
                    .filter(field -> !field.productionInitialized())
                    .filter(field -> field.modifiers().contains("final") || field.annotations().contains("NonNull"))
                    .toList();
            contracts.add(constructorSignature(className, required));
        }
        if (contracts.isEmpty()) {
            contracts.add("public " + className + "() [implicit]");
        }
        return contracts.stream().distinct().toList();
    }

    private String constructorSignature(String className, List<FieldModel> fields) {
        return "public " + className + "(" + String.join(", ", fields.stream()
                .map(field -> field.type() + " " + field.name()).toList()) + ") [Lombok-generated]";
    }

    private String kind(TypeDeclaration<?> type) {
        if (type instanceof RecordDeclaration) return "record";
        if (type instanceof EnumDeclaration) return "enum";
        if (type instanceof ClassOrInterfaceDeclaration declaration && declaration.isInterface()) return "interface";
        if (type.isAnnotationDeclaration()) return "annotation";
        return "class";
    }

    private Set<String> modifiers(com.github.javaparser.ast.NodeList<Modifier> values) {
        Set<String> out = new LinkedHashSet<>();
        values.forEach(value -> out.add(value.getKeyword().asString()));
        return out;
    }

    private List<String> annotations(com.github.javaparser.ast.nodeTypes.NodeWithAnnotations<?> node) {
        return node.getAnnotations().stream().map(value -> value.getName().getIdentifier()).toList();
    }

    private String simpleType(String type) {
        String clean = type.replaceAll("<.*>", "").replace("[]", "");
        int dot = clean.lastIndexOf('.');
        return dot >= 0 ? clean.substring(dot + 1) : clean;
    }
}
