# 12. REPL Hooks: Prompts, Comments, and Interceptors

Several earlier pages already used one `ReplConfig` hook or another without naming the mechanism:
dynamic submenu prompt in page 8, the history file in page 7.
This page names all four, in the order `CoreSpelShellImpl.runRepl()` actually calls them,
and shows how to layer behavior onto the default without breaking it.

## The four hooks, in firing order

Each `ReplConfig` holds these fields (there are two `ReplConfig`s per shell
— one for `runRepl()`, one for `runScript(...)`
— see page 7):

| Hook | Type | Called with | When |
|---|---|---|---|
| `prompt` | `Function<Object, String>` | the root object | before reading a line, to render the prompt (skipped entirely if `null`, as it is for scripts) |
| `expressionInterceptor` | `BiFunction<Object, String, String>` | root object, raw expression | after a full expression is read; returns the (possibly rewritten) expression to evaluate |
| `exprBeforeEvalInterceptor` | `BiConsumer<Object, String>` | root object, final expression | right before evaluation — a side-effect-only hook, `null` by default |
| `evalResultInterceptor` | `BiConsumer<Object, Object>` | root object, the result | right after evaluation, with whatever `evaluate(...)` returned |

`expressionInterceptor` is the one doing all the heavy lifting we've relied on throughout this tutorial:
its default implementation (`CoreSpelShellImpl.makeDefaultExpressionInterceptor`)
is what calls `ShellUtils.rewriteExpr` for shorthand syntax
and logs to the history file.
`BaseSpelShellImpl` wraps that default once more, to expand backtick name patterns before the shorthand rewrite runs.
`evalResultInterceptor`'s default is what auto-prints a non-`null` result, truncated
— the behavior we've been relying on since page 2.

## A dynamic prompt

Submenus example (page 8) set a `Function<Object, String>` prompt that reads live fields off the shell.
Let's do the same at the top level — show how many tasks exist right in the prompt:

```java
package org.devtoolsgroup.tutorial.example10;

public class TaskShell extends FileSystemAwareSpelShellImpl {

    ...
    
    public TaskShell(Path tasksDir) {
        super(tasksDir);
        getReplConfig().setPrompt(_ -> "tasks(" + countTasks() + ")> ");
    }

    ...

    private int countTasks() {
        return (int) findFilesByName(new NamePattern("")).stream().filter(File::isFile).count();
    }
}
```

```shell
mvn test-compile exec:java -Dexec.classpathScope=test -Dexec.mainClass=org.devtoolsgroup.tutorial.example10.TaskShell
```

```
tasks(0)> at 'Buy milk'
Added: Buy milk
tasks(1)> at 'Walk the dog'
Added: Walk the dog
tasks(2)>
```

Since `prompt` is re-evaluated every iteration of the loop, the count updates on its own — no manual refresh needed.

## Changing the comment marker

Besides the hooks, `ReplConfig` also holds plain `String` markers that shape how lines are read.
`commentLineMarker` (default `"//"`) is the prefix of a single-line comment:

```java
getReplConfigForScript().setCommentLineMarker("#");
```

Now `# like this` is treated as a comment in scripts (page 7) and skipped while reading,
while `// like this` no longer is.
A line is a comment when, after stripping its leading whitespace, it starts with the marker;
setting the marker to `null` turns single-line comments off entirely.
The multiline block markers (`<<`/`>>` and `/*`/`*/`) are configured the same way,
and so is `exprBlockLineSeparator` (default `"\n"`), the string inserted between the lines of a `<<` ... `>>` block
— see [Multiline Expressions and Comments](../features/multiline-expressions-and-comments.md).

## The expression interceptor

`commentLineMarker` was safe to overwrite because it does one small thing.
`expressionInterceptor` is different: it's what makes shorthand syntax and history logging work at all,
so replacing it outright would silently turn both off.
The pattern to reach for
— the same one `BaseSpelShellImpl` itself uses internally to layer backtick expansion on top of the default —
is to capture the existing interceptor and call it from inside your replacement:

```java
package org.devtoolsgroup.tutorial.example11;

public class TaskShell extends BaseSpelShellImpl {

    ...
    
    public TaskShell() {
        BiFunction<Object, String, String> defaultInterceptor = getReplConfig().getExpressionInterceptor();
        getReplConfig().setExpressionInterceptor((root, expr) -> {
            String rewritten = defaultInterceptor.apply(root, expr);
            System.err.println("[audit] " + expr + " -> " + rewritten);
            return rewritten;
        });
    }

    ...
}
```

This adds a simple audit trail to stderr while leaving shorthand rewriting and history logging fully intact
— `defaultInterceptor.apply(root, expr)` still does that work;
we're only observing its result on the way past:

```shell
mvn test-compile exec:java -Dexec.classpathScope=test -Dexec.mainClass=org.devtoolsgroup.tutorial.example11.TaskShell
```

```text
SpEL> at 'Buy milk'
[audit] at 'Buy milk' -> addTask('Buy milk')
Added: Buy milk
SpEL> he `tas
[audit] he `tas -> help(npat('tas'))
addTask(title: String): void
completeTask(title: String): void
listTasks(): void
SpEL> 
```

## `exprBeforeEvalInterceptor`

Unlike `expressionInterceptor`, this one is `null` by default, so there's nothing to preserve — set it directly:

```java
getReplConfig().setExprBeforeEvalInterceptor((_, expr) -> System.err.println("[eval] " + expr));
```

It fires once per expression, after all rewriting is done and right before `SpelEvaluator.evaluate(...)` runs
— useful for logging exactly what's about to execute,
as opposed to `expressionInterceptor`, which logs (and can still change) what was typed.

---
Previous: [11. Custom Type Converters](11-custom-type-converters.md) · Next: [13. Operator Overloading](13-operator-overloading.md)
