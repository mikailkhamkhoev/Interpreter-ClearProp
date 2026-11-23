import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public class Lexer {
    public void run(Path input, Path output) throws IOException {
        try (PrintStream out = new PrintStream(Files.newOutputStream(output), false, StandardCharsets.UTF_8)) {
            String source = Files.readString(input);
            int i = 0;
            if (source.startsWith("\uFEFF")) i = 1;

            while (i < source.length()) {
                int c = source.codePointAt(i);
                if (Character.isWhitespace(c) || Character.isSpaceChar(c)) {
                    i += Character.charCount(c);
                    continue;
                }
                if (source.startsWith("//", i)) {
                    while (i < source.length() && source.charAt(i) != '\n' && source.charAt(i) != '\r') i++;
                    continue;
                }
                if (c == '(') {
                    out.println("LPAREN (");
                    i++;
                    continue;
                }
                if (c == ')') {
                    out.println("RPAREN )");
                    i++;
                    continue;
                }
                if (c == '\'') {
                    out.println("APOSTROPHE '");
                    i++;
                    continue;
                }

                int start = i;
                String type;
                if (Character.isLetter(c)) {
                    while (i < source.length()) {
                        c = source.codePointAt(i);
                        if (!Character.isLetter(c) && !(c >= '0' && c <= '9')) break;
                        i += Character.charCount(c);
                    }
                    String word = source.substring(start, i);
                    switch (word) {
                        case "true":
                        case "false": type = "BOOLEAN"; break;
                        case "null": type = "NULL"; break;
                        case "quote": type = "QUOTE"; break;
                        case "setq": type = "SETQ"; break;
                        case "func": type = "FUNC"; break;
                        case "lambda": type = "LAMBDA"; break;
                        case "prog": type = "PROG"; break;
                        case "cond": type = "COND"; break;
                        case "while": type = "WHILE"; break;
                        case "return": type = "RETURN"; break;
                        case "break": type = "BREAK"; break;
                        default: type = "IDENTIFIER";
                    }
                } else if ((c >= '0' && c <= '9') || c == '+' || c == '-') {
                    if (c == '+' || c == '-') i++;
                    int digits = i;
                    while (i < source.length() && source.charAt(i) >= '0' && source.charAt(i) <= '9') i++;
                    if (i == digits) {
                        throw new IllegalArgumentException("Expected a digit at index " + i);
                    }
                    type = "INTEGER";
                    if (i < source.length() && source.charAt(i) == '.') {
                        type = "REAL";
                        i++;
                        digits = i;
                        while (i < source.length() && source.charAt(i) >= '0' && source.charAt(i) <= '9') i++;
                        if (i == digits) {
                            throw new IllegalArgumentException("Expected a digit after the dot at index " + i);
                        }
                    }
                } else {
                    throw new IllegalArgumentException("Invalid character at index " + i);
                }

                if (i < source.length()) {
                    c = source.codePointAt(i);
                    if (!Character.isWhitespace(c) && !Character.isSpaceChar(c)
                            && c != '(' && c != ')' && c != '\'' && !source.startsWith("//", i)) {
                        throw new IllegalArgumentException("Invalid character after a token at index " + i);
                    }
                }
                out.println(type + " " + source.substring(start, i));
            }
            out.println("EOF");
            if (out.checkError()) throw new IOException("Cannot write " + output);
        }
    }

    public static void main(String[] args) {
        if (args.length > 2) {
            System.err.println("Usage: java Lexer.java [input.f] [lexerOutput.txt]");
            System.exit(1);
        }
        try {
            new Lexer().run(Path.of(args.length > 0 ? args[0] : "input.f"),
                    Path.of(args.length > 1 ? args[1] : "lexerOutput.txt"));
        } catch (IOException | IllegalArgumentException e) {
            System.err.println(e.getMessage());
            System.exit(1);
        }
    }
}
