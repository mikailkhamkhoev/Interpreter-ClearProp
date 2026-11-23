import java.io.IOException;
import java.io.PrintStream;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class Analyzer {
    private static final Set<String> ARITHMETIC = Set.of("plus", "minus", "times", "divide");
    private static final Set<String> COMPARISONS = Set.of("equal", "nonequal", "less", "lesseq", "greater",
            "greatereq");
    private static final Set<String> LOGICAL = Set.of("and", "or", "xor", "not");
    private static final Map<String, Integer> ARITY = Map.ofEntries(
            Map.entry("plus", 2), Map.entry("minus", 2), Map.entry("times", 2), Map.entry("divide", 2),
            Map.entry("head", 1), Map.entry("tail", 1), Map.entry("cons", 2),
            Map.entry("equal", 2), Map.entry("nonequal", 2), Map.entry("less", 2),
            Map.entry("lesseq", 2), Map.entry("greater", 2), Map.entry("greatereq", 2),
            Map.entry("isint", 1), Map.entry("isreal", 1), Map.entry("isbool", 1),
            Map.entry("isnull", 1), Map.entry("isatom", 1), Map.entry("islist", 1),
            Map.entry("and", 2), Map.entry("or", 2), Map.entry("xor", 2), Map.entry("not", 1),
            Map.entry("eval", 1), Map.entry("print", 1));

    enum Type {
        INTEGER, REAL, NUMBER, BOOLEAN, NULL, LIST, ATOM, FUNCTION, UNKNOWN
    }

    static Node.Kind form(Node node) {
        return node.kind == Node.Kind.LIST && !node.children.isEmpty()
                ? node.children.get(0).kind
                : Node.Kind.LIST;
    }

    static boolean data(Node node) {
        return node.kind == Node.Kind.LIST && (node.children.isEmpty()
                || Set.of(Node.Kind.INTEGER, Node.Kind.REAL, Node.Kind.BOOLEAN, Node.Kind.NULL)
                        .contains(node.children.get(0).kind));
    }

    static void require(boolean condition, String message) {
        if (!condition)
            throw new IllegalArgumentException("Semantic error: " + message);
    }

    static void names(Node node, String where) {
        require(node.kind == Node.Kind.LIST, where + " must be a list of identifiers");
        Set<Object> seen = new HashSet<>();
        for (Node name : node.children) {
            require(name.kind == Node.Kind.IDENTIFIER, where + " must contain only identifiers");
            require(seen.add(name.value), "duplicate name '" + name.value + "' in " + where);
        }
    }

    static Type literalType(Node.Kind kind) {
        return switch (kind) {
            case INTEGER -> Type.INTEGER;
            case REAL -> Type.REAL;
            case BOOLEAN -> Type.BOOLEAN;
            case NULL -> Type.NULL;
            case LIST -> Type.LIST;
            default -> Type.ATOM;
        };
    }

    static Type type(Node node, boolean builtins) {
        if (node.kind == Node.Kind.IDENTIFIER)
            return Type.UNKNOWN;
        if (node.kind != Node.Kind.LIST)
            return literalType(node.kind);
        if (data(node))
            return Type.LIST;
        if (form(node) == Node.Kind.QUOTE)
            return literalType(node.children.get(1).kind);
        if (form(node) == Node.Kind.FUNC || form(node) == Node.Kind.LAMBDA)
            return Type.FUNCTION;
        if (builtins && form(node) == Node.Kind.IDENTIFIER) {
            String name = (String) node.children.get(0).value;
            if (ARITHMETIC.contains(name))
                return Type.NUMBER;
            if (COMPARISONS.contains(name) || LOGICAL.contains(name)
                    || Set.of("isint", "isreal", "isbool", "isnull", "isatom", "islist").contains(name))
                return Type.BOOLEAN;
            if (name.equals("cons") || name.equals("tail"))
                return Type.LIST;
            if (name.equals("print"))
                return Type.NULL;
        }
        return Type.UNKNOWN;
    }

    static boolean numeric(Type type) {
        return type == Type.UNKNOWN || type == Type.INTEGER || type == Type.REAL || type == Type.NUMBER;
    }

    static void builtin(Node node) {
        String name = (String) node.children.get(0).value;
        Integer arity = ARITY.get(name);
        if (arity == null)
            return;
        require(node.children.size() == arity + 1,
                name + " expects " + arity + " argument(s), got " + (node.children.size() - 1));
        for (int i = 1; i < node.children.size(); i++) {
            Type actual = type(node.children.get(i), true);
            if (ARITHMETIC.contains(name))
                require(numeric(actual), name + " expects numeric arguments");
            if (LOGICAL.contains(name))
                require(actual == Type.UNKNOWN || actual == Type.BOOLEAN, name + " expects boolean arguments");
            if (COMPARISONS.contains(name))
                require(numeric(actual) || actual == Type.BOOLEAN, name + " expects numbers or booleans");
            if (name.equals("head") || name.equals("tail") || (name.equals("cons") && i == 2)) {
                require(actual == Type.UNKNOWN || actual == Type.LIST, name + " expects a list at argument " + i);
            }
        }
    }

    static void check(Node node, boolean builtins) {
        if (data(node))
            return;
        Node.Kind name = form(node);
        int count = node.children.size() - 1;
        int expected = switch (name) {
            case QUOTE, RETURN -> 1;
            case SETQ, LAMBDA, WHILE -> 2;
            case FUNC -> 3;
            case BREAK -> 0;
            default -> -1;
        };
        if (expected >= 0)
            require(count == expected, name.name().toLowerCase(java.util.Locale.ROOT) + " expects " + expected
                    + " argument(s), got " + count);
        if (name == Node.Kind.COND)
            require(count == 2 || count == 3, "cond expects 2 or 3 arguments, got " + count);
        if (name == Node.Kind.PROG)
            require(count >= 1, "prog expects a list of local names");
        switch (name) {
            case QUOTE:
                return;
            case SETQ:
                require(node.children.get(1).kind == Node.Kind.IDENTIFIER, "setq target must be an identifier");
                check(node.children.get(2), builtins);
                return;
            case FUNC:
                require(node.children.get(1).kind == Node.Kind.IDENTIFIER, "func name must be an identifier");
                names(node.children.get(2), "func parameters");
                check(node.children.get(3), builtins);
                return;
            case LAMBDA:
                names(node.children.get(1), "lambda parameters");
                check(node.children.get(2), builtins);
                return;
            case PROG:
                names(node.children.get(1), "prog locals");
                for (int i = 2; i < node.children.size(); i++)
                    check(node.children.get(i), builtins);
                return;
            default:
                break;
        }

        for (Node child : node.children)
            check(child, builtins);
        if (name == Node.Kind.COND || name == Node.Kind.WHILE) {
            Type condition = type(node.children.get(1), builtins);
            require(condition == Type.UNKNOWN || condition == Type.BOOLEAN,
                    name.name().toLowerCase(java.util.Locale.ROOT) + " condition must be boolean");
        }
        if (builtins && name == Node.Kind.IDENTIFIER)
            builtin(node);
    }

    static boolean mayRebindBuiltins(Node node) {
        if (node.kind == Node.Kind.IDENTIFIER && node.value.equals("eval"))
            return true;
        Node.Kind name = form(node);
        if ((name == Node.Kind.SETQ || name == Node.Kind.FUNC) && node.children.size() > 1
                && node.children.get(1).kind == Node.Kind.IDENTIFIER
                && ARITY.containsKey(node.children.get(1).value))
            return true;
        int bindings = name == Node.Kind.FUNC ? 2 : (name == Node.Kind.LAMBDA || name == Node.Kind.PROG) ? 1 : -1;
        if (bindings >= 0 && node.children.size() > bindings) {
            for (Node local : node.children.get(bindings).children) {
                if (local.value != null && ARITY.containsKey(local.value))
                    return true;
            }
        }
        for (Node child : node.children)
            if (mayRebindBuiltins(child))
                return true;
        return false;
    }

    static Node fold(Node node) {
        if (node.kind != Node.Kind.LIST || node.children.size() != 3)
            return node;
        Node head = node.children.get(0);
        if (head.kind != Node.Kind.IDENTIFIER || !ARITHMETIC.contains(head.value))
            return node;
        Node left = node.children.get(1), right = node.children.get(2);
        if (left.kind != Node.Kind.INTEGER || right.kind != Node.Kind.INTEGER)
            return node;
        try {
            int a = ((BigInteger) left.value).intValueExact(), b = ((BigInteger) right.value).intValueExact();
            String name = (String) head.value;
            if (name.equals("divide") && (a < 0 || b <= 0))
                return node;
            int result = switch (name) {
                case "plus" -> Math.addExact(a, b);
                case "minus" -> Math.subtractExact(a, b);
                case "times" -> Math.multiplyExact(a, b);
                default -> a / b;
            };
            return new Node(Node.Kind.INTEGER, Integer.toString(result));
        } catch (ArithmeticException e) {
            return node;
        }
    }

    static void sequence(Node node, int start, boolean builtins) {
        for (int i = start; i < node.children.size(); i++) {
            Node child = optimize(node.children.get(i), builtins);
            node.children.set(i, child);
            if (form(child) == Node.Kind.RETURN || form(child) == Node.Kind.BREAK) {
                node.children.subList(i + 1, node.children.size()).clear();
                break;
            }
        }
    }

    static Node optimize(Node node, boolean builtins) {
        if (data(node) || form(node) == Node.Kind.QUOTE)
            return node;
        if (node.kind == Node.Kind.PROGRAM) {
            sequence(node, 0, builtins);
            return node;
        }
        Node.Kind name = form(node);
        if (name == Node.Kind.PROG) {
            sequence(node, 2, builtins);
            return node;
        }
        int start = switch (name) {
            case FUNC -> 3;
            case LAMBDA, SETQ -> 2;
            default -> 0;
        };
        for (int i = start; i < node.children.size(); i++) {
            node.children.set(i, optimize(node.children.get(i), builtins));
        }
        if (name == Node.Kind.COND && node.children.get(1).kind == Node.Kind.BOOLEAN) {
            if (Boolean.TRUE.equals(node.children.get(1).value))
                return node.children.get(2);
            return node.children.size() == 4 ? node.children.get(3) : new Node(Node.Kind.NULL);
        }
        if (name == Node.Kind.WHILE && Boolean.FALSE.equals(node.children.get(1).value))
            return new Node(Node.Kind.NULL);
        return builtins ? fold(node) : node;
    }

    public void run(Path input, Path output) throws IOException {
        try (PrintStream out = new PrintStream(Files.newOutputStream(output), false, StandardCharsets.UTF_8)) {
            Node root = Node.read(input);
            boolean builtins = !mayRebindBuiltins(root);
            check(root, builtins);
            root = optimize(root, builtins);
            check(root, builtins);
            root.print(out, "");
            if (out.checkError())
                throw new IOException("Cannot write " + output);
        }
    }

    public static void main(String[] args) {
        if (args.length > 2) {
            System.err.println("Usage: java Analyzer.java [parserOutput.txt] [analyzerOutput.txt]");
            System.exit(1);
        }
        try {
            new Analyzer().run(Path.of(args.length > 0 ? args[0] : "parserOutput.txt"),
                    Path.of(args.length > 1 ? args[1] : "analyzerOutput.txt"));
        } catch (IOException | IllegalArgumentException e) {
            System.err.println(e.getMessage());
            System.exit(1);
        }
    }
}
