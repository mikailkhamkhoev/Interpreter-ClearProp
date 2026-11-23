# Clear Prop! F pipeline

Java implementation of the course language F. Main only creates and runs the
stages. Each stage reads the previous stage's file and writes its own file.

| Component | Reads | Writes |
| --- | --- | --- |
| Lexer | input.f or the selected F file | lexerOutput.txt |
| Parser | lexerOutput.txt | parserOutput.txt |
| Analyzer | parserOutput.txt | analyzerOutput.txt |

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

The selected source file is not copied over input.f. Output files are replaced
on each run. The pipeline stops on the first error and does not leave an old
analyzer result behind.

Each stage can also run separately:

```sh
java Lexer.java input.f
java Parser.java
java Analyzer.java
```

Lexer, Parser and Analyzer optionally accept an input path and an output path.
The defaults are the files listed in the table. No stage calls the next stage.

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
