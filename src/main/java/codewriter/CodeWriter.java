package codewriter;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Traduz comandos VM para instrucoes Assembly Hack.
 */
public final class CodeWriter implements AutoCloseable {

    private final BufferedWriter writer;

    private String fileName;

    /**
     * Abre o arquivo Assembly de saida.
     */
    public CodeWriter(Path output) throws IOException {

        this.writer = Files.newBufferedWriter(output);
    }

    /**
     * Define o nome do arquivo VM atual.
     * Sera utilizado na traducao do segmento static.
     */
    public void setFileName(String fileName) {

        this.fileName = fileName;
    }

    /**
     * Escreve uma ou mais linhas de Assembly.
     */
    private void emit(String... instructions)
            throws IOException {

        for (String instruction : instructions) {

            writer.write(instruction);
            writer.newLine();
        }
    }

    /**
     * Escreve o comando VM original como comentario.
     */
    public void writeComment(String command)
            throws IOException {

        emit("// " + command);
    }

    /**
     * Empilha o valor armazenado no registrador D.
     */
    private void pushD() throws IOException {

        emit(
                "@SP",
                "A=M",
                "M=D",
                "@SP",
                "M=M+1"
        );
    }

    /**
     * Traduz comandos push.
     * Inicialmente, apenas o segmento constant.
     */
    public void writePush(String segment, int index)
            throws IOException {

        if (index < 0 || index > 32767) {

            throw new IllegalArgumentException(
                    "Indice fora do intervalo permitido: " + index
            );
        }

        switch (segment) {

            case "constant" -> {

                emit(
                        "@" + index,
                        "D=A"
                );

                pushD();
            }

            default -> throw new UnsupportedOperationException(
                    "Segmento ainda nao implementado: " + segment
            );
        }
    }

    /**
     * Traduz comandos pop.
     * Sera implementado nos proximos commits.
     */
    public void writePop(String segment, int index)
            throws IOException {

        throw new UnsupportedOperationException(
                "Comando pop ainda nao implementado: "
                        + segment + " " + index
        );
    }

    /**
     * Traduz comandos aritmeticos e logicos.
     * Inicialmente, apenas add.
     */
    public void writeArithmetic(String command)
            throws IOException {

        switch (command) {

            case "add" -> emit(
                    "@SP",
                    "AM=M-1",
                    "D=M",
                    "A=A-1",
                    "M=D+M"
            );

            default -> throw new UnsupportedOperationException(
                    "Comando aritmetico ainda nao implementado: "
                            + command
            );
        }
    }

    /**
     * Fecha o arquivo Assembly.
     */
    @Override
    public void close() throws IOException {

        writer.close();
    }
}