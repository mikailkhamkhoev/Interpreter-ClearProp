import java.io.IOException;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.MathContext;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.StringJoiner;
import java.util.function.BinaryOperator;
import java.util.function.UnaryOperator;

public class Interpreter {
    private static class Scope {
        final Scope parent;
        final Map<String, Object> values = new HashMap<>();

        Scope(Scope parent) {
            this.parent = parent;
        }

        Object lookup(String name) {
            for (Scope scope = this; scope != null; scope = scope.parent) {
                if (scope.values.containsKey(name))
                    return scope.values.get(name);
            }
            throw error("undefined name '" + name + "'");
        }

        void unary(String name, UnaryOperator<Object> operation) {
            values.put(name, new Procedure(name, 1, (args, caller) -> operation.apply(args.get(0))));
        }

        void binary(String name, BinaryOperator<Object> operation) {
            values.put(name, new Procedure(name, 2, (args, caller) -> operation.apply(args.get(0), args.get(1))));
        }
    }

    private interface Body {
        Object call(List<Object> args, Scope caller);
    }

    private record Procedure(String name, int arity, Body body) {
    }

    private static class Returned extends RuntimeException {
        final Object value;

        Returned(Object value) {
            super(null, null, false, false);
            this.value = value;
        }
    }

    private static class Break extends RuntimeException {
        Break() {
            super(null, null, false, false);
        }
    }

    public void run(Path input, Path output) throws IOException {
        try (PrintStream out = new PrintStream(Files.newOutputStream(output), false, StandardCharsets.UTF_8)) {
            Node program = Node.read(input);
            Scope globals = globals(out);
            try {
                sequence(program.children, globals);
            } catch (Returned | Break end) {
            } finally {
                if (out.checkError())
                    throw new IOException("Cannot write " + output);
            }
        }
    }

    private static Object sequence(List<?> expressions, Scope scope) {
        Object result = null;
        for (Object expression : expressions)
            result = eval(expression, scope);
        return result;
    }

    private static Object unpack(Object expression) {
        if (!(expression instanceof Node node))
            return expression;
        return switch (node.kind) {
            case LIST -> node.children;
            case INTEGER, REAL, BOOLEAN, NULL -> node.value;
            default -> node;
        };
    }

    private static Object quoted(Object expression) {
        Object value = unpack(expression);
        if (value instanceof List<?> list)
            return list.stream().map(Interpreter::quoted).toList();
        return value;
    }

    private static Object eval(Object expression, Scope scope) {
        Object value = unpack(expression);
        if (value instanceof Node symbol && symbol.kind == Node.Kind.IDENTIFIER) {
            return scope.lookup((String) symbol.value);
        }
        if (!(value instanceof List<?> list) || list.isEmpty())
            return value;

        Object head = unpack(list.getFirst());
        if (head == null || head instanceof Number || head instanceof Boolean)
            return quoted(list);
        List<?> args = list.subList(1, list.size());
        if (head instanceof Node symbol && symbol.kind != Node.Kind.IDENTIFIER) {
            return special(symbol.kind, args, scope);
        }

        Object target = eval(head, scope);
        if (!(target instanceof Procedure function))
            throw error("expected a function, got " + display(target));
        List<Object> values = new ArrayList<>();
        for (Object arg : args)
            values.add(eval(arg, scope));
        arity(function.name, function.arity, values.size());
        return function.body.call(values, scope);
    }

    private static Object special(Node.Kind kind, List<?> args, Scope scope) {
        return switch (kind) {
            case QUOTE -> {
                arity("quote", 1, args.size());
                yield quoted(args.get(0));
            }
            case SETQ -> {
                arity("setq", 2, args.size());
                String name = identifier(args.get(0));
                Object value = eval(args.get(1), scope);
                scope.values.put(name, value);
                yield value;
            }
            case FUNC -> {
                arity("func", 3, args.size());
                String name = identifier(args.get(0));
                Procedure function = closure(name, args.get(1), args.get(2), scope);
                scope.values.put(name, function);
                yield function;
            }
            case LAMBDA -> {
                arity("lambda", 2, args.size());
                yield closure("lambda", args.get(0), args.get(1), scope);
            }
            case PROG -> {
                if (args.isEmpty())
                    throw error("prog expects a list of local names");
                Scope local = new Scope(scope);
                for (String name : names(args.get(0)))
                    local.values.put(name, null);
                try {
                    yield sequence(args.subList(1, args.size()), local);
                } catch (Returned end) {
                    yield end.value;
                }
            }
            case COND -> {
                if (args.size() != 2 && args.size() != 3)
                    throw error("cond expects 2 or 3 arguments");
                if (bool(eval(args.get(0), scope)))
                    yield eval(args.get(1), scope);
                yield args.size() == 3 ? eval(args.get(2), scope) : null;
            }
            case WHILE -> {
                arity("while", 2, args.size());
                try {
                    while (bool(eval(args.get(0), scope)))
                        eval(args.get(1), scope);
                } catch (Break end) {
                }
                yield null;
            }
            case RETURN -> {
                arity("return", 1, args.size());
                throw new Returned(eval(args.get(0), scope));
            }
            case BREAK -> {
                arity("break", 0, args.size());
                throw new Break();
            }
            default -> throw error("unexpected form " + kind);
        };
    }

    private static Procedure closure(String name, Object parameters, Object body, Scope definingScope) {
        List<String> names = names(parameters);
        return new Procedure(name, names.size(), (args, caller) -> {
            Scope local = new Scope(definingScope);
            for (int i = 0; i < names.size(); i++)
                local.values.put(names.get(i), args.get(i));
            try {
                return eval(body, local);
            } catch (Returned end) {
                return end.value;
            }
        });
    }

    private static String identifier(Object value) {
        if (value instanceof Node node && node.kind == Node.Kind.IDENTIFIER)
            return (String) node.value;
        throw error("expected an identifier");
    }

    private static List<String> names(Object expression) {
        List<String> names = new ArrayList<>();
        for (Object item : list(unpack(expression))) {
            String name = identifier(item);
            if (names.contains(name))
                throw error("duplicate name '" + name + "'");
            names.add(name);
        }
        return names;
    }

    private static Scope globals(PrintStream out) {
        Scope scope = new Scope(null);
        for (String op : List.of("plus", "minus", "times", "divide")) {
            scope.binary(op, (a, b) -> arithmetic(op, a, b));
        }
        for (String op : List.of("equal", "nonequal", "less", "lesseq", "greater", "greatereq")) {
            scope.binary(op, (a, b) -> compare(op, a, b));
        }
        scope.unary("head", value -> nonemptyList(value, "head").getFirst());
        scope.unary("tail", value -> {
            List<?> items = nonemptyList(value, "tail");
            return items.subList(1, items.size());
        });
        scope.binary("cons", (first, rest) -> {
            List<Object> result = new ArrayList<>();
            result.add(first);
            result.addAll(list(rest));
            return result;
        });
        scope.unary("isint", value -> value instanceof BigInteger);
        scope.unary("isreal", value -> value instanceof BigDecimal);
        scope.unary("isbool", value -> value instanceof Boolean);
        scope.unary("isnull", value -> value == null);
        scope.unary("isatom", value -> value instanceof Node);
        scope.unary("islist", value -> value instanceof List<?>);
        scope.binary("and", (a, b) -> bool(a) & bool(b));
        scope.binary("or", (a, b) -> bool(a) | bool(b));
        scope.binary("xor", (a, b) -> bool(a) ^ bool(b));
        scope.unary("not", value -> !bool(value));
        scope.values.put("eval", new Procedure("eval", 1, (args, caller) -> {
            Object code = args.getFirst();
            return code instanceof List<?> ? eval(code, caller) : code;
        }));
        scope.unary("print", value -> {
            String line = display(value);
            out.println(line);
            System.out.println(line);
            return null;
        });
        return scope;
    }

    private static boolean bool(Object value) {
        if (value instanceof Boolean b)
            return b;
        throw error("expected a boolean, got " + display(value));
    }

    private static List<?> list(Object value) {
        if (value instanceof List<?> items)
            return items;
        throw error("expected a list, got " + display(value));
    }

    private static List<?> nonemptyList(Object value, String operation) {
        List<?> items = list(value);
        if (items.isEmpty())
            throw error(operation + " of an empty list");
        return items;
    }

    private static BigDecimal decimal(Object value) {
        if (value instanceof BigDecimal real)
            return real;
        if (value instanceof BigInteger integer)
            return new BigDecimal(integer);
        throw error("expected a number, got " + display(value));
    }

    private static Object arithmetic(String op, Object left, Object right) {
        if (left instanceof BigInteger a && right instanceof BigInteger b) {
            return switch (op) {
                case "plus" -> a.add(b);
                case "minus" -> a.subtract(b);
                case "times" -> a.multiply(b);
                case "divide" -> {
                    if (b.signum() == 0)
                        throw error("division by zero");
                    yield a.divide(b);
                }
                default -> throw error("unknown arithmetic operation " + op);
            };
        }
        BigDecimal a = decimal(left);
        BigDecimal b = decimal(right);
        return switch (op) {
            case "plus" -> a.add(b);
            case "minus" -> a.subtract(b);
            case "times" -> a.multiply(b);
            case "divide" -> {
                if (b.signum() == 0)
                    throw error("division by zero");
                yield a.divide(b, MathContext.DECIMAL128);
            }
            default -> throw error("unknown arithmetic operation " + op);
        };
    }

    private static boolean compare(String op, Object left, Object right) {
        int order;
        if (left instanceof Boolean a && right instanceof Boolean b)
            order = a.compareTo(b);
        else
            order = decimal(left).compareTo(decimal(right));
        return switch (op) {
            case "equal" -> order == 0;
            case "nonequal" -> order != 0;
            case "less" -> order < 0;
            case "lesseq" -> order <= 0;
            case "greater" -> order > 0;
            case "greatereq" -> order >= 0;
            default -> throw error("unknown comparison " + op);
        };
    }

    private static String display(Object value) {
        if (value instanceof List<?> items) {
            StringJoiner text = new StringJoiner(" ", "(", ")");
            for (Object item : items)
                text.add(display(item));
            return text.toString();
        }
        if (value instanceof Node symbol) {
            if (symbol.kind == Node.Kind.IDENTIFIER)
                return (String) symbol.value;
            return symbol.kind.name().toLowerCase(Locale.ROOT);
        }
        if (value instanceof BigDecimal real) {
            BigDecimal decimal = real.stripTrailingZeros();
            return decimal.toPlainString() + (decimal.scale() <= 0 ? ".0" : "");
        }
        if (value instanceof Procedure function)
            return "<function " + function.name + ">";
        return String.valueOf(value);
    }

    private static IllegalArgumentException error(String message) {
        return new IllegalArgumentException("Runtime error: " + message);
    }

    private static void arity(String name, int expected, int actual) {
        if (expected != actual)
            throw error(name + " expects " + expected + " argument(s), got " + actual);
    }

    public static void main(String[] args) {
        if (args.length > 2) {
            System.err.println("Usage: java Interpreter.java [analyzerOutput.txt] [interpreterOutput.txt]");
            System.exit(1);
        }
        Path input = Path.of(args.length > 0 ? args[0] : "analyzerOutput.txt");
        Path output = Path.of(args.length > 1 ? args[1] : "interpreterOutput.txt");
        try {
            new Interpreter().run(input, output);
        } catch (IOException | IllegalArgumentException e) {
            System.err.println(e.getMessage());
            System.exit(1);
        }
    }
}
