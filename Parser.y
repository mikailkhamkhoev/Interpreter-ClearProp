%language "Java"
%define api.parser.class {Parser}
%define api.parser.public
%define parse.error detailed

%code imports {
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
}

%code {
    public Node root;

    public Parser(Path input) throws IOException {
        this(new TokenReader(input));
    }

    public void run(Path output) throws IOException {
        try (PrintStream out = new PrintStream(Files.newOutputStream(output), false, StandardCharsets.UTF_8)) {
            if (!parse()) throw new IllegalArgumentException("Syntax error");
            root.print(out, "");
            if (out.checkError()) throw new IOException("Cannot write " + output);
        }
    }

    private static class TokenReader implements Lexer {
        private final List<String> tokens;
        private int line;
        private String text;

        TokenReader(Path input) throws IOException {
            tokens = Files.readAllLines(input);
        }

        public String getLVal() { return text; }

        public void yyerror(String message) {
            throw new IllegalArgumentException(message + " at token line " + line);
        }

        public int yylex() {
            if (line == tokens.size()) throw new IllegalArgumentException("Missing EOF in token file");
            String token = tokens.get(line++);
            if (token.equals("EOF")) {
                if (line != tokens.size()) yyerror("Unexpected tokens after EOF");
                return YYEOF;
            }
            int space = token.indexOf(' ');
            if (space < 1 || space == token.length() - 1) yyerror("Invalid token record");
            text = token.substring(space + 1);
            return switch (token.substring(0, space)) {
                case "LPAREN" -> LPAREN;
                case "RPAREN" -> RPAREN;
                case "APOSTROPHE" -> APOSTROPHE;
                case "IDENTIFIER" -> IDENTIFIER;
                case "INTEGER" -> INTEGER;
                case "REAL" -> REAL;
                case "BOOLEAN" -> BOOLEAN;
                case "NULL" -> NULL;
                case "QUOTE" -> QUOTE;
                case "SETQ" -> SETQ;
                case "FUNC" -> FUNC;
                case "LAMBDA" -> LAMBDA;
                case "PROG" -> PROG;
                case "COND" -> COND;
                case "WHILE" -> WHILE;
                case "RETURN" -> RETURN;
                case "BREAK" -> BREAK;
                default -> throw new IllegalArgumentException("Unknown token at line " + line);
            };
        }
    }

    public static void main(String[] args) {
        if (args.length > 2) {
            System.err.println("Usage: java Parser.java [lexerOutput.txt] [parserOutput.txt]");
            System.exit(1);
        }
        Path output = Path.of(args.length > 1 ? args[1] : "parserOutput.txt");
        try {
            Files.writeString(output, "");
            new Parser(Path.of(args.length > 0 ? args[0] : "lexerOutput.txt")).run(output);
        } catch (IOException | IllegalArgumentException e) {
            System.err.println(e.getMessage());
            System.exit(1);
        }
    }
}

%token LPAREN "(" RPAREN ")" APOSTROPHE "'"
%token <String> IDENTIFIER INTEGER REAL BOOLEAN NULL
%token QUOTE SETQ FUNC LAMBDA PROG COND WHILE RETURN BREAK
%type <Node> program elements element atom
%type <Node.Kind> keyword
%start program

%%

program:
    element {
        root = new Node(Node.Kind.PROGRAM);
        root.children.add($1);
        $$ = root;
    }
  | program element { $1.children.add($2); $$ = $1; }
;

elements:
    %empty { $$ = new Node(Node.Kind.LIST); }
  | elements element { $1.children.add($2); $$ = $1; }
;

element:
    atom
  | LPAREN elements RPAREN { $$ = $2; }
  | APOSTROPHE element {
        Node quoted = new Node(Node.Kind.LIST);
        quoted.children.add(new Node(Node.Kind.QUOTE));
        quoted.children.add($2);
        $$ = quoted;
    }
;

atom:
    IDENTIFIER { $$ = new Node(Node.Kind.IDENTIFIER, $1); }
  | INTEGER    { $$ = new Node(Node.Kind.INTEGER, $1); }
  | REAL       { $$ = new Node(Node.Kind.REAL, $1); }
  | BOOLEAN    { $$ = new Node(Node.Kind.BOOLEAN, $1); }
  | NULL       { $$ = new Node(Node.Kind.NULL); }
  | keyword    { $$ = new Node($1); }
;

keyword:
    QUOTE  { $$ = Node.Kind.QUOTE; }
  | SETQ   { $$ = Node.Kind.SETQ; }
  | FUNC   { $$ = Node.Kind.FUNC; }
  | LAMBDA { $$ = Node.Kind.LAMBDA; }
  | PROG   { $$ = Node.Kind.PROG; }
  | COND   { $$ = Node.Kind.COND; }
  | WHILE  { $$ = Node.Kind.WHILE; }
  | RETURN { $$ = Node.Kind.RETURN; }
  | BREAK  { $$ = Node.Kind.BREAK; }
;
