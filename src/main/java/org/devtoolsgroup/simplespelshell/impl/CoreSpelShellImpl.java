/*
MIT License

Copyright (c) 2026-present DevToolsGroup (https://github.com/DevToolsGroup)

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
*/

package org.devtoolsgroup.simplespelshell.impl;

import org.devtoolsgroup.simplespelshell.Console;
import org.devtoolsgroup.simplespelshell.CoreSpelShell;
import org.devtoolsgroup.simplespelshell.ExpressionReader;
import org.devtoolsgroup.simplespelshell.LineReader;
import org.devtoolsgroup.simplespelshell.ReplConfig;
import org.devtoolsgroup.simplespelshell.ShellException;
import org.devtoolsgroup.simplespelshell.ShellExitException;
import org.devtoolsgroup.simplespelshell.ShellUtils;
import org.devtoolsgroup.simplespelshell.SpelEvaluator;
import org.springframework.core.annotation.Order;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Stream;

import static org.devtoolsgroup.simplespelshell.ShellUtils.getSortOrder;
import static org.devtoolsgroup.simplespelshell.ShellUtils.getStackTrace;

public class CoreSpelShellImpl implements CoreSpelShell {
    protected final Set<String> internalMethods;
    protected final List<String> zeroArgMethodsForRewrite;
    protected final List<String> oneArgMethodsForRewrite;

    private final SpelEvaluator spelEvaluator;
    protected Object lastEvalResult;
    protected String lastEvalResultVarName = "$";
    protected int lastEvalResultMaxPrintLength = 100;

    private Console console;
    private ReplConfig replConfig;
    private ReplConfig replConfigForScript;

    public CoreSpelShellImpl(CoreSpelShell parentShell, Console console) {
        internalMethods = Set.of("equals", "getClass", "hashCode", "notify", "notifyAll", "toString", "wait");
        zeroArgMethodsForRewrite = getMethodsWithNumOfArgs(0, method -> !isMethodToHideInRewrite(method));
        oneArgMethodsForRewrite = getMethodsWithNumOfArgs(1, method -> !isMethodToHideInRewrite(method));
        this.console = console;

        if (parentShell == null) {
            spelEvaluator = new SpelEvaluatorImpl();

            replConfig = new ReplConfig();
            replConfig.setExprHistoryFile(null);
            replConfig.setPrompt(_ -> "SpEL> ");
            replConfig.setExprBlockOpenMarker(ShellUtils.DEFAULT_EXPR_BLOCK_OPEN_MARKER);
            replConfig.setExprBlockCloseMarker(ShellUtils.DEFAULT_EXPR_BLOCK_CLOSE_MARKER);
            replConfig.setExprBlockLineSeparator(ShellUtils.DEFAULT_EXPR_BLOCK_LINE_SEPARATOR);
            replConfig.setCommentLineMarker(ShellUtils.DEFAULT_COMMENT_LINE_MARKER);
            replConfig.setCommentBlockOpenMarker(ShellUtils.DEFAULT_COMMENT_BLOCK_OPEN_MARKER);
            replConfig.setCommentBlockCloseMarker(ShellUtils.DEFAULT_COMMENT_BLOCK_CLOSE_MARKER);
            replConfig.setExpressionInterceptor(makeDefaultExpressionInterceptor(false));
            replConfig.setExprBeforeEvalInterceptor(null);
            replConfig.setEvalResultInterceptor((_, res) -> {
                if (res != null) {
                    getConsole().println(ShellUtils.truncateWithEllipsis(res.toString(), lastEvalResultMaxPrintLength));
                }
            });
            replConfig.setStopOnException(ShellExitException.class);

            replConfigForScript = new ReplConfig();
            replConfigForScript.setExprHistoryFile(null);
            replConfigForScript.setPrompt(null);
            replConfigForScript.setExprBlockOpenMarker(replConfig.getExprBlockOpenMarker());
            replConfigForScript.setExprBlockCloseMarker(replConfig.getExprBlockCloseMarker());
            replConfigForScript.setCommentLineMarker(replConfig.getCommentLineMarker());
            replConfigForScript.setExprBlockLineSeparator(replConfig.getExprBlockLineSeparator());
            replConfigForScript.setCommentBlockOpenMarker(replConfig.getCommentBlockOpenMarker());
            replConfigForScript.setCommentBlockCloseMarker(replConfig.getCommentBlockCloseMarker());
            replConfigForScript.setExpressionInterceptor(makeDefaultExpressionInterceptor(true));
            replConfigForScript.setExprBeforeEvalInterceptor(null);
            replConfigForScript.setEvalResultInterceptor(null);
            replConfigForScript.setStopOnException(Exception.class);
        } else {
            if (this.console == null) {
                this.console = parentShell.getConsole();
            }
            spelEvaluator = parentShell.getSpelEvaluator();

            ReplConfig parentReplConfig = parentShell.getReplConfig();
            replConfig = new ReplConfig();
            replConfig.setExprHistoryFile(parentReplConfig.getExprHistoryFile());
            replConfig.setPrompt(parentReplConfig.getPrompt());
            replConfig.setExprBlockOpenMarker(parentReplConfig.getExprBlockOpenMarker());
            replConfig.setExprBlockCloseMarker(parentReplConfig.getExprBlockCloseMarker());
            replConfig.setExprBlockLineSeparator(parentReplConfig.getExprBlockLineSeparator());
            replConfig.setCommentLineMarker(parentReplConfig.getCommentLineMarker());
            replConfig.setCommentBlockOpenMarker(parentReplConfig.getCommentBlockOpenMarker());
            replConfig.setCommentBlockCloseMarker(parentReplConfig.getCommentBlockCloseMarker());
            replConfig.setExpressionInterceptor(parentReplConfig.getExpressionInterceptor());
            replConfig.setExprBeforeEvalInterceptor(parentReplConfig.getExprBeforeEvalInterceptor());
            replConfig.setEvalResultInterceptor(parentReplConfig.getEvalResultInterceptor());
            replConfig.setStopOnException(parentReplConfig.getStopOnException());

            ReplConfig parentReplConfigForScript = parentShell.getReplConfigForScript();
            replConfigForScript = new ReplConfig();
            replConfigForScript.setExprHistoryFile(parentReplConfigForScript.getExprHistoryFile());
            replConfigForScript.setPrompt(parentReplConfigForScript.getPrompt());
            replConfigForScript.setExprBlockOpenMarker(parentReplConfigForScript.getExprBlockOpenMarker());
            replConfigForScript.setExprBlockCloseMarker(parentReplConfigForScript.getExprBlockCloseMarker());
            replConfigForScript.setExprBlockLineSeparator(parentReplConfigForScript.getExprBlockLineSeparator());
            replConfigForScript.setCommentLineMarker(parentReplConfigForScript.getCommentLineMarker());
            replConfigForScript.setCommentBlockOpenMarker(parentReplConfigForScript.getCommentBlockOpenMarker());
            replConfigForScript.setCommentBlockCloseMarker(parentReplConfigForScript.getCommentBlockCloseMarker());
            replConfigForScript.setExpressionInterceptor(parentReplConfigForScript.getExpressionInterceptor());
            replConfigForScript.setExprBeforeEvalInterceptor(parentReplConfigForScript.getExprBeforeEvalInterceptor());
            replConfigForScript.setEvalResultInterceptor(parentReplConfigForScript.getEvalResultInterceptor());
            replConfigForScript.setStopOnException(parentReplConfigForScript.getStopOnException());
        }
    }

    @Order(-1000)
    @Override
    public Object runRepl() {
        return runRepl(null);
    }

    @Order(-1000)
    @Override
    public Object runRepl(Object args) {
        ExpressionReader expressionReader = ShellUtils.expressionReader(
            console::read,
            replConfig.getExprBlockOpenMarker(),
            replConfig.getExprBlockCloseMarker(),
            replConfig.getExprBlockLineSeparator(),
            replConfig.getCommentLineMarker(),
            replConfig.getCommentBlockOpenMarker(),
            replConfig.getCommentBlockCloseMarker()
        );
        return runWithArgs(args, () -> runRepl(replConfig, expressionReader));
    }

    @Order(-100)
    @Override
    public Object runScript(String script) {
        return runScript(script, null);
    }

    @Order(-100)
    @Override
    public Object runScript(String script, Object args) {
        ExpressionReader expressionReader = ShellUtils.expressionReader(
            ShellUtils.lineReader(script),
            replConfigForScript.getExprBlockOpenMarker(),
            replConfigForScript.getExprBlockCloseMarker(),
            replConfigForScript.getExprBlockLineSeparator(),
            replConfigForScript.getCommentLineMarker(),
            replConfigForScript.getCommentBlockOpenMarker(),
            replConfigForScript.getCommentBlockCloseMarker()
        );
        return runWithArgs(args, () -> runRepl(replConfigForScript, expressionReader));
    }

    @Order(-100)
    @Override
    public Object runScript(LineReader scriptLineReader) {
        return runScript(scriptLineReader, null);
    }

    @Order(-100)
    @Override
    public Object runScript(LineReader scriptLineReader, Object args) {
        ExpressionReader expressionReader = ShellUtils.expressionReader(
            scriptLineReader,
            replConfigForScript.getExprBlockOpenMarker(),
            replConfigForScript.getExprBlockCloseMarker(),
            replConfigForScript.getExprBlockLineSeparator(),
            replConfigForScript.getCommentLineMarker(),
            replConfigForScript.getCommentBlockOpenMarker(),
            replConfigForScript.getCommentBlockCloseMarker()
        );
        return runWithArgs(args, () -> runRepl(replConfigForScript, expressionReader));
    }

    @Order(-100)
    @Override
    public Object eval(Object rootObject, String expression) {
        return spelEvaluator.evaluate(rootObject, expression);
    }

    @Order(-1000)
    @Override
    public Console getConsole() {
        return console;
    }

    @Order(-1000)
    @Override
    public void setConsole(Console console) {
        this.console = console;
    }

    @Order(-1000)
    @Override
    public ReplConfig getReplConfig() {
        return replConfig;
    }

    @Order(-1000)
    @Override
    public void setReplConfig(ReplConfig replConfig) {
        this.replConfig = replConfig;
    }

    @Order(-1000)
    @Override
    public ReplConfig getReplConfigForScript() {
        return replConfigForScript;
    }

    @Order(-1000)
    @Override
    public void setReplConfigForScript(ReplConfig replConfigForScript) {
        this.replConfigForScript = replConfigForScript;
    }

    @Order(-1000)
    @Override
    public void setLastEvalResultVarName(String varName) {
        lastEvalResultVarName = varName;
    }

    @Order(-1000)
    @Override
    public String getLastEvalResultVarName() {
        return lastEvalResultVarName;
    }

    @Order(-100)
    @Override
    public void setLastEvalResultMaxPrintLength(int lastEvalResultMaxPrintLength) {
        this.lastEvalResultMaxPrintLength = lastEvalResultMaxPrintLength;
    }

    @Order(-1000)
    @Override
    public SpelEvaluator getSpelEvaluator() {
        return spelEvaluator;
    }

    protected Object getRootObject() {
        return this;
    }

    protected boolean isMethodToHideInRewrite(Method method) {
        return internalMethods.contains(method.getName()) || getSortOrder(method) < -100;
    }

    protected Stream<Method> getExposedMethods(Predicate<Method> predicate) {
        return Arrays.stream(getRootObject().getClass().getMethods())
            .filter(method -> !Modifier.isStatic(method.getModifiers()) && predicate.test(method));
    }

    protected Object runWithArgs(Object args, Supplier<Object> action) {
        getSpelEvaluator().pushArgs(args);
        try {
            return action.get();
        } finally {
            getSpelEvaluator().popArgs();
        }
    }

    protected Object runRepl(ReplConfig config, ExpressionReader expressionReader) {
        while (true) {
            Function<Object, String> prompt = config.getPrompt();
            BiFunction<Object, String, String> expressionInterceptor = config.getExpressionInterceptor();
            BiConsumer<Object, String> exprBeforeEvalInterceptor = config.getExprBeforeEvalInterceptor();
            BiConsumer<Object, Object> evalResultInterceptor = config.getEvalResultInterceptor();
            Class<? extends Exception> stopOnException = config.getStopOnException();
            Object rootObject = getRootObject();
            try {
                if (prompt != null) {
                    console.print(prompt.apply(rootObject));
                }
                String expr = expressionReader.readExpression();
                if (expressionInterceptor != null) {
                    expr = expressionInterceptor.apply(rootObject, expr);
                }
                if (expr == null) {
                    return lastEvalResult;
                }
                if (expr.isBlank()) {
                    continue;
                }
                if (exprBeforeEvalInterceptor != null) {
                    exprBeforeEvalInterceptor.accept(rootObject, expr);
                }
                lastEvalResult = spelEvaluator.evaluate(rootObject, expr);
                spelEvaluator.addVariable(lastEvalResultVarName, lastEvalResult);
                if (evalResultInterceptor != null) {
                    evalResultInterceptor.accept(rootObject, lastEvalResult);
                }
            } catch (Exception ex) {
                if (stopOnException != null && stopOnException.isAssignableFrom(ex.getClass())) {
                    throw ex;
                }
                if (ex.getMessage() != null) {
                    console.println(ex.getMessage());
                }
                if (!(ex instanceof ShellException se) || se.isPrintStackTrace()) {
                    console.println(getStackTrace(ex));
                }
            }
        }
    }

    private BiFunction<Object, String, String> makeDefaultExpressionInterceptor(boolean forScript) {
        return (rootObj, expr) -> {
            CoreSpelShellImpl shell = (CoreSpelShellImpl) rootObj;
            String rewrittenExpr = ShellUtils.rewriteExpr(expr, shell.zeroArgMethodsForRewrite, shell.oneArgMethodsForRewrite);
            ReplConfig config = forScript ? shell.getReplConfigForScript() : shell.getReplConfig();
            if (
                config.getExprHistoryFile() != null && rewrittenExpr != null
                    && !rewrittenExpr.startsWith("hist(")
                    && !rewrittenExpr.startsWith("help(")
                    && !rewrittenExpr.startsWith("exit(")
                    && !rewrittenExpr.isBlank()
            ) {
                ShellUtils.saveExprToHistFile(expr, config.getExprHistoryFile());
            }
            return rewrittenExpr;
        };
    }

    private List<String> getMethodsWithNumOfArgs(int numOfArgs, Predicate<Method> predicate) {
        return getExposedMethods(predicate)
            .filter(m -> m.getGenericParameterTypes().length == numOfArgs)
            .map(Method::getName)
            .distinct()
            .toList();
    }
}
