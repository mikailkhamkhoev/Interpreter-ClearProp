# Clear Prop! F pipeline

Java interpreter for the course language F. `Main` runs the lexer, parser,
analyzer and interpreter in order. Each stage writes a file that can be inspected
or used as input for a separate run.

| Component | Reads | Writes |
| --- | --- | --- |
| Lexer | input.f or the selected F file | lexerOutput.txt |
| Parser | lexerOutput.txt | parserOutput.txt |
| Analyzer | parserOutput.txt | analyzerOutput.txt |
| Interpreter | analyzerOutput.txt | interpreterOutput.txt and standard output (via `print`) |

## Run

From this directory, with Java 23:

```sh
java Main.java
```

Run one of the 15 original examples, or the combined file:

```sh
java Main.java examples/05_factorial.f
java Main.java all_examples.f
```

Passing a source path leaves `input.f` intact. At startup, `Main` clears all four
output files. It stops at the first error and writes the diagnostic to standard
error. If execution fails after a `print`, the current run’s earlier output
remains in `interpreterOutput.txt`.

To run the stages separately, execute these commands in order:

```sh
java Lexer.java input.f
java Parser.java
java Analyzer.java
java Interpreter.java
```

Each stage accepts an optional input path followed by an optional output path.
The table lists the defaults. To replay a saved tree and choose the output file:

```sh
java Interpreter.java analyzerOutput.txt result.txt
```

## Tree and analyzer

Node.java defines the shared AST. Node.Kind is an enum, including separate
QUOTE, SETQ, FUNC, LAMBDA, PROG, COND, WHILE, RETURN and BREAK kinds.
Integer, real and boolean values use BigInteger, BigDecimal and Boolean.
Identifier names remain strings. Node.read reconstructs these types from the
text file, so the analyzer does not work with unclassified strings.

The analyzer checks special forms, binding names, known condition types and
trusted built-in calls. It folds integer constants, simplifies constant
conditions and false loops, and removes unreachable actions.

all_examples.f contains the 15 examples in numbered sections, without changing
their source. Because it includes eval, the analyzer conservatively disables
built-in assumptions for that combined program. Run examples/01_arithmetic.f
alone to see its arithmetic expression become INTEGER 14.

## Checks

1. Special-form argument counts: quote, setq, func, lambda, prog, cond, while,
   return and break.
2. Binding names: assignment targets and function names must be identifiers.
   Parameters and prog locals must be identifier lists without duplicate names.
3. Boolean conditions: cond and while reject conditions known to have another
   type, including quoted lists and numeric expressions.
4. Built-in argument counts: for example, plus requires two arguments and
   head requires one.
5. Partial operand types: arithmetic needs numbers, logical operations need
   booleans, and list operations need a list in the relevant argument position.
   Unknown variable and function results are left for runtime checking.

Quoted contents are treated as data. F permits return inside prog and permits
return or break to terminate the program when no enclosing context or loop
exists. The analyzer does not introduce restrictions from another language.

## Optimizations

1. Fold integer calls to plus, minus, times and divide, including nested calls.
2. Replace a cond with a literal boolean condition by its selected branch.
   A false cond without an alternative becomes null.
3. Replace a while with a false condition by null.
4. Remove actions after a direct return or break in a program or prog sequence.
   A return inside a nested prog does not remove later outer actions.

Folding only applies when operands and results fit signed 32-bit integers.
Overflow, real arithmetic, division by zero and negative division remain
unchanged. Integer values outside this range can still be parsed and stored.

Built-in checks and arithmetic folding are disabled if the program mentions
eval or binds a built-in name. This conservative rule avoids treating a
user-defined function as the original built-in. Quotes and lists starting
with a literal are preserved. Calls with side effects are not moved,
duplicated or removed unless they are in a branch or sequence that cannot run.

## Interpreter

`Interpreter.java` reads the analyzed AST with `Node.read` and evaluates its
top-level expressions in order. Each run starts with a fresh global scope.
For an ordinary call, it resolves the function, evaluates arguments from left
to right, checks the argument count and calls the function. A lambda retains a
reference to its defining scope. Each call binds its parameters in a new scope.

`quote` keeps its operand as data. `cond` evaluates only the selected branch,
and `while` checks its condition before each iteration. Only `print` produces
program output: it writes the same line to the console and the output file,
then returns `null`.

## Example

Input demonstrating all four optimizations:

```text
(print (plus 2 3))
(print (cond false 10 20))
(while false (print 99))
(prog () (return 7) (print 99))
```

analyzerOutput.txt:

```text
PROGRAM
  LIST
    IDENTIFIER print
    INTEGER 5
  LIST
    IDENTIFIER print
    INTEGER 20
  NULL
  LIST
    PROG
    LIST
    LIST
      RETURN
      INTEGER 7
```

The interpreter prints two lines to the console and to `interpreterOutput.txt`:

```text
5
20
```

The loop body never runs. The final `prog` returns 7 before reaching its
`print`, and the program does not print that return value.

Example errors, tested separately:

```text
(setq x)
Semantic error: setq expects 2 argument(s), got 1
```

```text
(lambda (x x) x)
Semantic error: duplicate name 'x' in lambda parameters
```

```text
(cond 1 10 20)
Semantic error: cond condition must be boolean
```

```text
(plus true 1)
Semantic error: plus expects numeric arguments
```

The analyzer accepts the empty list as a list argument. During execution,
`head` reports a runtime error because there is no first element:

```text
(head ())
Runtime error: head of an empty list
```