# 7. History and Scripting

Two independent features on this page: logging everything you type to a file,
and running a batch of expressions non-interactively from a script.

## Turning on history

History is off by default.
Turn it on by pointing `getReplConfig().setExprHistoryFile(...)` at a file:

```java
import java.io.File;
...

public static void main(String[] args) {
    TaskShell shell = new TaskShell();
    shell.getReplConfig().setExprHistoryFile(new File("tasks-history.log"));
    shell.runRepl();
}
```

Every evaluated expression gets appended to that file as `<ISO-8601 timestamp> <what you typed>`
— specifically, what you typed *before* shorthand rewriting,
so the history stays readable rather than filling up with expanded `var('x', ...)` calls.
Each entry stays on a single line:
any run of consecutive line breaks (`\n`, `\r`) in a multiline expression is replaced with a single space.
Three kinds of expressions are deliberately excluded from the log:
anything that rewrites to `help(...)`, `hist(...)`, or `exit(...)`
— so browsing your own history doesn't clutter the history itself.

Read it back with the `hist` command:
`hist()`/`hist(int)` prints the last *N* entries (100 by default),
and `hist(String)` filters by substring:

```shell
mvn test-compile exec:java -Dexec.classpathScope=test -Dexec.mainClass=org.devtoolsgroup.tutorial.example5.TaskShell
```

```
SpEL> addTask 'Read a book'
Added: Read a book
SpEL> lt
Read a book
SpEL> hist 2
2026-09-11T10:15:32Z addTask 'Read a book'
2026-09-11T10:15:41Z lt
```

**A gotcha worth knowing about:** `getReplConfig()` returns the `ReplConfig` used for the *interactive* loop.
There's a second, separate `ReplConfig` — `getReplConfigForScript()` —
used when you call `runScript(...)`, and it has its own independent `exprHistoryFile`.
Setting one doesn't set the other.
If you want script-run expressions logged too, set both explicitly.

## Running a script

`runScript(String)`, `runScript(Path)` (covered in [page 9](09-filesystem-shells.md)),
and `runScript(LineReader)` all feed a batch of expressions through the exact same evaluation pipeline
as the interactive loop — shorthand rewriting included —
just without printing a prompt or echoing each result by default,
and with a stricter default: any `Exception` (not just `ShellExitException`) stops the script.

A common use: seed some starter data before dropping into the interactive prompt.
Create `init-tasks.txt`:

```
// seed a couple of starter tasks
addTask 'Buy milk'
addTask 'Walk the dog'
```

`//`-prefixed lines are comments by default (`ReplConfig.getCommentLineMarker()`),
and — as shown here — shorthand syntax works inside scripts exactly as it does interactively,
since it's the same `expressionInterceptor` doing the rewriting either way.

```java
public static void main(String[] args) {
    TaskShell shell = new TaskShell();
    shell.runScript(ShellUtils.lineReader(
            new File("src/test/java/org/devtoolsgroup/tutorial/example6/init-tasks.txt")
    ));
    shell.runRepl();
}
```

(`runScript(LineReader)` is the most direct option here
since `TaskShell` doesn't yet know about the filesystem-aware `runScript(Path)`
— that comes with `FileSystemAwareSpelShellImpl` in the next page.
`ShellUtils.lineReader(File)` is the same helper the framework uses internally
to turn a file into a line-by-line source.)

```shell
mvn test-compile exec:java -Dexec.classpathScope=test -Dexec.mainClass=org.devtoolsgroup.tutorial.example6.TaskShell
```

```
SpEL> lt
Buy milk
Walk the dog
```

Both starter tasks are already there by the time the interactive prompt appears.

## Passing arguments to a script

Every `runScript(...)` overload shown above (and `runRepl()`) has a sibling taking an `Object args` parameter,
made available inside the script as the SpEL variable `#_`, so a script can be a small, parameterized unit of work
instead of relying on global shell state.
See [Script Arguments](../features/script-args.md) for the full picture.

## Splitting a long expression across lines

A line ending in `\` gets joined with the next one before evaluation, with the backslash stripped
and the two lines concatenated exactly as written — no space is inserted for you
— the same mechanism the interactive prompt itself uses for multi-line input,
since both read through the same `ExpressionReader` (`ShellUtils.readExpr`, [ShellUtils reference](../reference/shell-utils.md)).
It's most useful in a script, once one expression gets too long to read comfortably on a single line
— for instance, a task with a long title:

```
addTask('Draft the Q3 planning doc, circulate it for review, \
and schedule the kickoff meeting')
```

Both lines are read as one expression before shorthand rewriting or evaluation ever sees them,
becoming `addTask('Draft the Q3 planning doc, circulate it for review, and schedule the kickoff meeting')`
— note the trailing space before the `\` on the first line;
drop it and the two halves join with no separator at all, producing `review,and` instead.
`readExpr` keeps consuming lines as long as each one ends in `\`, so a chain can span more than two lines the same way.

## An alternative: multiline blocks

The trailing-`\` approach above needs every line to end in `\`.
A second mechanism covers the same need without a per-line marker — a `<<` ... `>>` block.
Unlike trailing `\`, a block keeps the line breaks: its lines are joined with a newline (`"\n"`) by default:

```
<< addTask(
    'Draft the Q3 planning doc, circulate it for review, and schedule the kickoff meeting'
)
>>
```

SpEL treats the newlines as whitespace, so this is the same call as the one-line form.
Inside a string literal, though, a newline is kept as part of the string,
so splitting the title itself across two lines of a block would put a line break into the task's title.
The separator is configurable with `ReplConfig.setExprBlockLineSeparator(...)`;
set it to `null` to join the lines with nothing in between, exactly like trailing `\`.

No whitespace is required right after `<<` at all — content can start immediately
(`<<addTask(...)`) with nothing stripped or added.

A similar `/*` ... `*/` block works as a multiline comment, and can itself contain further nested comment blocks.
Both `//` lines and `/*` ... `*/` blocks can also be used inside an expression block to comment out some of its lines.
See [Multiline Expressions and Comments](../features/multiline-expressions-and-comments.md) for the full syntax,
including comment-block nesting, comments inside expression blocks, and how to configure the markers.

---
Previous: [6. Controlling Help and Shorthand Visibility with @Order](06-order-and-help-visibility.md) · Next: [8. Sub-shells and Menu-Driven CLIs](08-submenus.md)
