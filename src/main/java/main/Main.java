package main;

import codewriter.CodeWriter;
import parser.Parser;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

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
                    "Uso: java -jar vmtranslator.jar <arquivo.vm>"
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
     * Traduz um arquivo VM para Assembly Hack.
     *
     * @param input arquivo VM de entrada
     * @return caminho do arquivo Assembly gerado
     */
    public static Path translate(Path input)
            throws IOException {

        input = input.toAbsolutePath().normalize();

        if (!Files.isRegularFile(input)) {

            throw new IllegalArgumentException(
                    "Arquivo inexistente ou invalido: " + input
            );
        }

        String fileName = input.getFileName().toString();

        if (!fileName.endsWith(".vm")) {

            throw new IllegalArgumentException(
                    "O arquivo de entrada deve possuir extensao .vm"
            );
        }

        String baseName = fileName.substring(
                0,
                fileName.length() - 3
        );

        Path output = input.resolveSibling(
                baseName + ".asm"
        );

        Parser parser = new Parser(input);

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

            try (CodeWriter codeWriter = new CodeWriter(temporary)) {

                codeWriter.setFileName(baseName);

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
}