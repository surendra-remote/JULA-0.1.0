package com.jula.generator.source;

import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.expr.ConditionalExpr;
import com.github.javaparser.ast.stmt.CatchClause;
import com.github.javaparser.ast.stmt.DoStmt;
import com.github.javaparser.ast.stmt.ForEachStmt;
import com.github.javaparser.ast.stmt.ForStmt;
import com.github.javaparser.ast.stmt.IfStmt;
import com.github.javaparser.ast.stmt.SwitchEntry;
import com.github.javaparser.ast.stmt.ThrowStmt;
import com.github.javaparser.ast.stmt.WhileStmt;
import com.jula.generator.domain.BranchObjective;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

@Component
public class BranchObjectiveExtractor {

    public List<BranchObjective> extract(MethodDeclaration method) {
        List<BranchObjective> out = new ArrayList<>();
        AtomicInteger sequence = new AtomicInteger();
        method.findAll(IfStmt.class).forEach(stmt -> {
            add(out, sequence, "IF", stmt.getCondition().toString(), "TRUE", stmt.getThenStmt());
            add(out, sequence, "IF", stmt.getCondition().toString(), "FALSE", stmt.getElseStmt().orElse(stmt));
        });
        method.findAll(ConditionalExpr.class).forEach(expr -> {
            add(out, sequence, "TERNARY", expr.getCondition().toString(), "TRUE", expr.getThenExpr());
            add(out, sequence, "TERNARY", expr.getCondition().toString(), "FALSE", expr.getElseExpr());
        });
        method.findAll(SwitchEntry.class).forEach(entry -> add(out, sequence, "SWITCH",
                entry.getLabels().isEmpty() ? "default" : entry.getLabels().toString(), "ARM", entry));
        method.findAll(ForEachStmt.class).forEach(loop -> {
            add(out, sequence, "FOREACH", loop.getIterable().toString(), "BODY", loop.getBody());
            add(out, sequence, "FOREACH", loop.getIterable().toString(), "SKIP", loop);
        });
        method.findAll(ForStmt.class).forEach(loop -> {
            String condition = loop.getCompare().map(Object::toString).orElse("loop condition");
            add(out, sequence, "FOR", condition, "BODY", loop.getBody());
            add(out, sequence, "FOR", condition, "SKIP", loop);
        });
        method.findAll(WhileStmt.class).forEach(loop -> {
            add(out, sequence, "WHILE", loop.getCondition().toString(), "BODY", loop.getBody());
            add(out, sequence, "WHILE", loop.getCondition().toString(), "SKIP", loop);
        });
        method.findAll(DoStmt.class).forEach(loop -> {
            add(out, sequence, "DO_WHILE", loop.getCondition().toString(), "BODY", loop.getBody());
            add(out, sequence, "DO_WHILE", loop.getCondition().toString(), "EXIT", loop);
        });
        method.findAll(CatchClause.class).forEach(catchClause -> add(out, sequence, "CATCH",
                catchClause.getParameter().getTypeAsString(), "EXCEPTION", catchClause));
        method.findAll(ThrowStmt.class).forEach(throwStmt -> add(out, sequence, "THROW",
                throwStmt.getExpression().toString(), "EXCEPTION", throwStmt));
        return out.stream().sorted(Comparator.comparingInt(BranchObjective::beginLine)
                .thenComparing(BranchObjective::id)).toList();
    }

    private void add(List<BranchObjective> out, AtomicInteger sequence, String kind,
                     String condition, String outcome, Node node) {
        int begin = node.getBegin().map(position -> position.line).orElse(-1);
        int end = node.getEnd().map(position -> position.line).orElse(begin);
        out.add(new BranchObjective(kind + "-" + sequence.incrementAndGet(), kind, condition,
                outcome, begin, end, node.toString()));
    }
}
