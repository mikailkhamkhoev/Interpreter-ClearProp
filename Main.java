import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class Main {
    public static void main(String[] args) {
        if (args.length > 1) {
            System.err.println("Usage: java Main.java [input.f]");
            System.exit(1);
        }
        Path input = Path.of(args.length == 0 ? "input.f" : args[0]);
        Path tokens = Path.of("lexerOutput.txt");
        Path tree = Path.of("parserOutput.txt");
        Path analyzed = Path.of("analyzerOutput.txt");
        Path output = Path.of("interpreterOutput.txt");
        try {
            Files.writeString(tokens, "");
            Files.writeString(tree, "");
            Files.writeString(analyzed, "");
            Files.writeString(output, "");

            Lexer lexer = new Lexer();
            lexer.run(input, tokens);
            Parser parser = new Parser(tokens);
            parser.run(tree);
            Analyzer analyzer = new Analyzer();
            analyzer.run(tree, analyzed);
            Interpreter interpreter = new Interpreter();
            interpreter.run(analyzed, output);
        } catch (IOException | IllegalArgumentException e) {
            System.err.println(e.getMessage());
            System.exit(1);
        }
    }
}
