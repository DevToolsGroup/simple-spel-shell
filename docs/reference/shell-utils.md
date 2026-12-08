# Reference: ShellUtils

`org.devtoolsgroup.simplespelshell.ShellUtils` — static helpers used internally by the framework
and safe to call from your own code.

## Shorthand rewrite rules — `rewriteExpr`

Covered in [tutorial page 3](../tutorial/03-shorthand-and-fuzzy-matching.md). Tried in this order; the first match wins:

| Pattern | Rewritten to |
|---|---|
| `IDENTIFIER1 = IDENTIFIER2 rest` | `var('IDENTIFIER1', IDENTIFIER2(rest))` |
| `IDENTIFIER1 = IDENTIFIER2` | `var('IDENTIFIER1', IDENTIFIER2())` |
| `IDENTIFIER = rest` | `var('IDENTIFIER', rest)` |
| `IDENTIFIER rest` | `IDENTIFIER(rest)` |
| `IDENTIFIER` | `IDENTIFIER()` |
| *(no match)* | Returned unchanged, evaluated as raw SpEL. |

`IDENTIFIER` (and `IDENTIFIER2`, the method name) is fuzzy-matched against the shell's exposed zero-arg or one-arg
method names, as appropriate, via `matches(...)` below
— throwing `ShellException` if zero or more than one method matches.

## Fuzzy matching — `matches` / `splitForMatch`

`matches(String name, String pattern)` — used for shorthand command names, backtick name patterns,
and (in [tutorial page 13](../tutorial/13-operator-overloading.md)) application-level lookups.
A pattern matches if its characters, in order, form the start of successive segments of `name`,
where `splitForMatch(String)` first splits `name` on camelCase boundaries, `_`, `-`, `.`, `$`, `/`, `\`,
and digit transitions.
Matching is case-insensitive; an empty pattern matches everything.

Examples: `matches("addTask", "at")` → `true`;
`matches("setLastEvalResultMaxPrintLength", "llen")` → `true`;
`matches("ab-cd-ef", "aef")` → `true`.

## Name patterns — `replaceAllNamePatterns`

Rewrites `` `pat `` or `` `pat` `` to `npat('pat')` anywhere in a string
— run before shorthand rewriting, by `BaseSpelShellImpl`.
See [tutorial page 4](../tutorial/04-name-patterns-and-variables.md).

## History — `saveExprToHistFile` / `loadHistory`

`saveExprToHistFile(String expr, File histFile)` appends `\n<ISO-8601 instant, second precision> <expr>`,
with every run of consecutive `\n` and `\r` characters in `expr` replaced by a single space,
so each entry stays on one line;
`loadHistory(File)` reads all lines back (empty list if the file doesn't exist yet).
Driven automatically by the default `expressionInterceptor`
— see [tutorial page 7](../tutorial/07-history-and-scripting.md).

## Exiting — `exnExit`

`exnExit(Object result)` / `exnExit()` return a `Consumer<Object>` that throws `new ShellExitException(result)`
— meant to be passed to `setOnExit(...)`.
See [tutorial page 8](../tutorial/08-submenus.md).

## Readers — `lineReader` / `expressionReader`

`lineReader(String|File|InputStream|...)` builds a `LineReader` from various sources;
`expressionReader(...)` builds the `ExpressionReader` `runRepl()` and every `runScript(...)` read from,
handling comment-line skipping, trailing-`\` continuation,
and `<<`/`>>` and `/*`/`*/` multiline blocks (`readExpr`, private):

```java
ExpressionReader expressionReader(
    LineReader lineReader,
    String exprBlockOpenMarker,
    String exprBlockCloseMarker,
    String exprBlockLineSeparator,
    String commentLineMarker,
    String commentBlockOpenMarker,
    String commentBlockCloseMarker
)
```

The shell passes the corresponding `ReplConfig` fields ([ReplConfig reference](repl-config.md)).
A `null` open marker or comment-line marker disables that construct.
`exprBlockLineSeparator` is inserted between two content lines of an expression block;
`null` means no separator.
The single-argument overload `expressionReader(LineReader)` uses the defaults
`DEFAULT_EXPR_BLOCK_OPEN_MARKER` (`"<<"`), `DEFAULT_EXPR_BLOCK_CLOSE_MARKER` (`">>"`),
`DEFAULT_EXPR_BLOCK_LINE_SEPARATOR` (`"\n"`),
`DEFAULT_COMMENT_LINE_MARKER` (`"//"`), `DEFAULT_COMMENT_BLOCK_OPEN_MARKER` (`"/*"`),
and `DEFAULT_COMMENT_BLOCK_CLOSE_MARKER` (`"*/"`).
An overload without the `exprBlockLineSeparator` parameter is kept for compatibility
and uses `DEFAULT_EXPR_BLOCK_LINE_SEPARATOR`.
See [Multiline Expressions and Comments](../features/multiline-expressions-and-comments.md) for the block syntax.

`isCommentLine(String line, String commentLineMarker)` is the single-line comment check `readExpr` uses:
`true` if `commentLineMarker` is non-`null` and `line`, with leading whitespace stripped, starts with it.

## Other

`getSortOrder(Method)` reads a method's `@Order` value (`0` if unannotated)
— see [tutorial page 6](../tutorial/06-order-and-help-visibility.md).
`isParentChild(Path parent, Path child)` checks sandbox containment — used by `FileSystemAwareSpelShellImpl`.
`truncateWithEllipsis(String, int)` is what the default `evalResultInterceptor` uses to cap printed results.
`getStackTrace(Throwable)` formats a stack trace as a `String`.

---
Back to [reference index](index.md) · [documentation index](../index.md)
