package main;

import codewriter.CodeWriter;
import parser.Command;
import parser.CommandType;
import parser.Parser;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Ponto de entrada do VMTranslator.
 */
public final class Main {

    private Main() {
    }

    /**
     * Executa o tradutor pela linha de comando.
     */
    public static void main(String[] args) {

        if (args.length != 1) {

            System.err.println(
                    "Uso: java -jar vmtranslator.jar <arquivo.vm ou diretorio>"
            );

            System.exit(1);
        }

        try {

            Path input = Path.of(args[0]);

            Path output = translate(input);

            System.out.println("Traducao concluida com sucesso.");
            System.out.println("Arquivo gerado: " + output);

        } catch (
                IOException
                | IllegalArgumentException
                | UnsupportedOperationException e
        ) {

            System.err.println("Erro: " + e.getMessage());

            System.exit(1);
        }
    }

    /**
     * Traduz um arquivo VM ou os arquivos VM de um diretorio para um unico Assembly Hack.
     *
     * @param input arquivo VM ou diretorio de entrada
     * @return caminho do arquivo Assembly gerado
     */
    public static Path translate(Path input)
            throws IOException {

        input = input.toAbsolutePath().normalize();

        List<Path> sources;
        Path output;
        boolean bootstrap = false;
        if (Files.isDirectory(input)) {
            if (input.getFileName() == null) {
                throw new IllegalArgumentException("O diretorio precisa ter um nome");
            }
            try (var entries = Files.list(input)) {
                sources = entries.filter(Files::isRegularFile)
                        .filter(path -> path.getFileName().toString().endsWith(".vm"))
                        .sorted()
                        .toList();
            }
            if (sources.isEmpty()) {
                throw new IllegalArgumentException("Diretorio sem arquivos .vm: " + input);
            }
            bootstrap = sources.stream().anyMatch(path -> path.getFileName().toString().equals("Sys.vm"));
            output = input.resolve(input.getFileName() + ".asm");
        } else {
            if (!Files.isRegularFile(input)) {
                throw new IllegalArgumentException("Arquivo inexistente ou invalido: " + input);
            }
            if (!input.getFileName().toString().endsWith(".vm")) {
                throw new IllegalArgumentException("O arquivo de entrada deve possuir extensao .vm");
            }
            sources = List.of(input);
            output = input.resolveSibling(baseName(input) + ".asm");
        }

        /*
         * Utiliza um arquivo temporario para evitar deixar
         * um Assembly incompleto caso a traducao falhe.
         */
        Path temporary = Files.createTempFile(
                output.getParent(),
                ".vmtranslator-",
                ".tmp"
        );

        try {

            Map<Path, Parser> parsers = new LinkedHashMap<>();
            Set<String> reservedLabels = new HashSet<>();
            for (Path source : sources) {
                Parser parser = new Parser(source);
                parsers.put(source, parser);
                String scope = baseName(source);
                for (Command command : parser.commands()) {
                    if (command.type() == CommandType.C_FUNCTION) {
                        scope = command.arg1();
                    } else if (command.type() == CommandType.C_LABEL) {
                        reservedLabels.add(scope + "$" + command.arg1());
                    }
                }
            }

            try (CodeWriter codeWriter = new CodeWriter(temporary, reservedLabels)) {

                if (bootstrap) {
                    codeWriter.writeInit();
                }
                for (var entry : parsers.entrySet()) {
                    translateFile(entry.getKey(), entry.getValue(), codeWriter);
                }
            }

            Files.move(
                    temporary,
                    output,
                    StandardCopyOption.REPLACE_EXISTING
            );

            return output;

        } finally {

            Files.deleteIfExists(temporary);
        }
    }

    private static String baseName(Path source) {
        String name = source.getFileName().toString();
        return name.substring(0, name.length() - 3);
    }

    private static void translateFile(Path source, Parser parser, CodeWriter codeWriter) throws IOException {
        codeWriter.setFileName(baseName(source));
        while (parser.hasMoreCommands()) {

            parser.advance();

            codeWriter.writeComment(
                    parser.currentCommand().source()
            );

            switch (parser.commandType()) {

                case C_FUNCTION -> codeWriter.writeFunction(parser.arg1(), parser.arg2());
                case C_CALL -> codeWriter.writeCall(parser.arg1(), parser.arg2());
                case C_RETURN -> codeWriter.writeReturn();
                case C_LABEL -> codeWriter.writeLabel(parser.arg1());
                case C_GOTO -> codeWriter.writeGoto(parser.arg1());
                case C_IF -> codeWriter.writeIf(parser.arg1());

                case C_ARITHMETIC ->
                        codeWriter.writeArithmetic(
                                parser.arg1()
                        );

                case C_PUSH ->
                        codeWriter.writePush(
                                parser.arg1(),
                                parser.arg2()
                        );

                case C_POP ->
                        codeWriter.writePop(
                                parser.arg1(),
                                parser.arg2()
                        );
            }
        }
    }
}
