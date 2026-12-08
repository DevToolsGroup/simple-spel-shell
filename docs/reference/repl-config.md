# Reference: ReplConfig

`org.devtoolsgroup.simplespelshell.ReplConfig` — every shell has two instances:
`getReplConfig()` (used by `runRepl()`)
and `getReplConfigForScript()` (used by `runScript(...)`), independently configurable.
Full walkthrough: [tutorial page 12](../tutorial/12-repl-hooks.md).

| Field | Type | Default | Fires |
|---|---|---|---|
| `prompt` | `Function<Object, String>` | `_ -> "SpEL> "` (REPL); `null` (script) | Before reading a line, if non-`null`. |
| `exprBlockOpenMarker` | `String` | `"<<"` | While reading — opens a multiline expression block; `null` disables expression blocks. |
| `exprBlockCloseMarker` | `String` | `">>"` | While reading — closes a multiline expression block. |
| `exprBlockLineSeparator` | `String` | `"\n"` | While reading — inserted between two content lines of a multiline expression block; `null` means no separator. Not used for trailing-`\` continuations. |
| `commentLineMarker` | `String` | `"//"` | While reading — lines whose leading-whitespace-stripped content starts with it are skipped; `null` disables single-line comments. |
| `commentBlockOpenMarker` | `String` | `"/*"` | While reading — opens a multiline comment block, independent of `commentLineMarker`; `null` disables comment blocks. |
| `commentBlockCloseMarker` | `String` | `"*/"` | While reading — closes a multiline comment block. |
| `expressionInterceptor` | `BiFunction<Object, String, String>` | shorthand rewrite + history logging (wrapped once more by `BaseSpelShellImpl` for backtick expansion) | After a full expression is read. |
| `exprBeforeEvalInterceptor` | `BiConsumer<Object, String>` | `null` | Right before evaluation, with the final expression. |
| `evalResultInterceptor` | `BiConsumer<Object, Object>` | prints the truncated, non-`null` result | Right after evaluation, with the result. |
| `exprHistoryFile` | `File` | `null` (off) | N/A — read by `hist(...)`, written by the default `expressionInterceptor`. See [page 7](../tutorial/07-history-and-scripting.md). |
| `stopOnException` | `Class<? extends Exception>` | `ShellExitException.class` (REPL); `Exception.class` (script) | An exception whose class this is assignable from ends `runRepl()` instead of being caught and printed. See [page 10](../tutorial/10-error-handling.md). |

Accessors follow the standard `getX()`/`setX(...)` pattern for every field above.

## Order of operations inside `runRepl()`

1. `prompt.apply(root)` is printed (if non-`null`).
2. A line is read — or several lines, via trailing `\` continuation, a `<<` ... `>>` block, or a `/*` ... `*/` block
(see [Multiline Expressions and Comments](../features/multiline-expressions-and-comments.md)).
3. `expressionInterceptor.apply(root, expr)` runs; its return value is what gets evaluated.
A `null` ends the loop (EOF); a blank line is skipped.
4. `exprBeforeEvalInterceptor.accept(root, expr)` runs, if non-`null`.
5. `SpelEvaluator.evaluate(root, expr)` runs;
the result is stored under the `$` SpEL variable (configurable, [page 14](../tutorial/14-other-extension-points.md)).
6. `evalResultInterceptor.accept(root, result)` runs, if non-`null`.
7. Any exception thrown during 1–6 is caught:
if its class matches `stopOnException`, it's rethrown (ending the loop);
otherwise its message is printed, along with a stack trace
— the stack trace is not printed only when the exception is a `ShellException` with `printStackTrace = false`
— and the loop continues.

---
Back to [reference index](index.md) · [documentation index](../index.md)
