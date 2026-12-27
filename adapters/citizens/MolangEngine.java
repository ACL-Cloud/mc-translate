package net.citizensnpcs.npc.ai.tree;

import net.citizensnpcs.api.expr.CompiledExpression;
import net.citizensnpcs.api.expr.ExpressionEngine;

// Citizens eagerly creates the engine even for NPCs without behaviour trees.
public final class MolangEngine implements ExpressionEngine {
    public String getName() { return "molang"; }

    public CompiledExpression compile(String expression) throws ExpressionCompileException {
        String term = expression.strip();
        if (term.equals("true") || term.equals("false")) return scope -> Boolean.parseBoolean(term);
        if (term.length() >= 2 && term.startsWith("'") && term.endsWith("'") && term.indexOf('\'', 1) == term.length() - 1)
            return scope -> term.substring(1, term.length() - 1);
        try {
            double number = Double.parseDouble(term);
            return scope -> number;
        } catch (NumberFormatException ignored) {
            if (term.matches("[a-zA-Z_][a-zA-Z0-9_.]*")) return scope -> scope.get(term);
            throw new ExpressionCompileException("Complex Molang expressions require Mocha");
        }
    }
}
