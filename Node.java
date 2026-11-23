import java.io.IOException;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class Node {
    public enum Kind {
        PROGRAM, LIST, IDENTIFIER, INTEGER, REAL, BOOLEAN, NULL,
        QUOTE, SETQ, FUNC, LAMBDA, PROG, COND, WHILE, RETURN, BREAK
    }

    public final Kind kind;
    public final Object value;
    public final List<Node> children = new ArrayList<>();

    public Node(Kind kind) {
        this(kind, "");
    }

    public Node(Kind kind, String text) {
        this.kind = kind;
        value = switch (kind) {
            case IDENTIFIER -> {
                if (!text.matches("\\p{L}[\\p{L}0-9]*"))
                    throw new IllegalArgumentException("Invalid identifier: " + text);
                yield text;
            }
            case INTEGER -> new BigInteger(text);
            case REAL -> new BigDecimal(text);
            case BOOLEAN -> {
                if (!text.equals("true") && !text.equals("false"))
                    throw new IllegalArgumentException("Invalid boolean: " + text);
                yield Boolean.valueOf(text);
            }
            default -> {
                if (!text.isEmpty())
                    throw new IllegalArgumentException("Unexpected value for " + kind);
                yield null;
            }
        };
    }

    public void print(PrintStream out, String indent) {
        out.println(indent + kind.name() + (value == null ? "" : " " + value));
        for (Node child : children)
            child.print(out, indent + "  ");
    }

    public static Node read(Path file) throws IOException {
        List<String> lines = Files.readAllLines(file);
        if (lines.size() < 2 || !lines.get(0).equals("PROGRAM")) {
            throw new IllegalArgumentException("Invalid parser output: expected a nonempty PROGRAM");
        }
        Node root = new Node(Kind.PROGRAM);
        List<Node> parents = new ArrayList<>();
        parents.add(root);
        for (int i = 1; i < lines.size(); i++) {
            String line = lines.get(i);
            int spaces = 0;
            while (spaces < line.length() && line.charAt(spaces) == ' ')
                spaces++;
            int depth = spaces / 2;
            if (spaces % 2 != 0 || depth < 1 || depth > parents.size()) {
                throw new IllegalArgumentException("Invalid tree indentation at line " + (i + 1));
            }
            String entry = line.substring(spaces);
            int split = entry.indexOf(' ');
            Node node;
            try {
                Kind kind = Kind.valueOf(split < 0 ? entry : entry.substring(0, split));
                if (kind == Kind.PROGRAM)
                    throw new IllegalArgumentException("Nested PROGRAM");
                node = new Node(kind, split < 0 ? "" : entry.substring(split + 1));
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("Invalid tree node at line " + (i + 1) + ": " + e.getMessage());
            }
            Node parent = parents.get(depth - 1);
            if (parent.kind != Kind.PROGRAM && parent.kind != Kind.LIST) {
                throw new IllegalArgumentException("A leaf cannot have children at line " + (i + 1));
            }
            parent.children.add(node);
            while (parents.size() > depth)
                parents.remove(parents.size() - 1);
            parents.add(node);
        }
        return root;
    }
}
