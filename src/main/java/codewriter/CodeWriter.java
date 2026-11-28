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

    private long comparisonCounter = 0;

    /**
     * Abre o arquivo Assembly de saida.
     */
    public CodeWriter(Path output) throws IOException {

        this.writer = Files.newBufferedWriter(output);
    }

    /**
     * Define o nome do arquivo VM atual.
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
     * Executa uma operacao binaria.
     *
     * M representa o primeiro operando.
     * D representa o segundo operando.
     */
    private void writeBinaryOperation(String operation)
            throws IOException {

        emit(
                "@SP",
                "AM=M-1",
                "D=M",
                "A=A-1",
                "M=" + operation
        );
    }

    /**
     * Executa uma operacao unaria sem alterar SP.
     */
    private void writeUnaryOperation(String operation)
            throws IOException {

        emit(
                "@SP",
                "A=M-1",
                "M=" + operation
        );
    }

    /**
     * Traduz eq, gt e lt.
     *
     * As comparacoes gt e lt verificam os sinais
     * dos operandos antes de realizar a subtracao.
     * Isso evita resultados incorretos por overflow.
     */
    private void writeComparison(String command)
            throws IOException {

        String prefix = "__VM_INTERNAL$CMP."
                + comparisonCounter++;

        String trueLabel = prefix + ".TRUE";
        String falseLabel = prefix + ".FALSE";
        String endLabel = prefix + ".END";

        // Desempilha o segundo operando (y).
        emit(
                "@SP",
                "AM=M-1",
                "D=M"
        );

        if (command.equals("eq")) {

            // Para igualdade, basta verificar x - y.
            emit(
                    "A=A-1",
                    "D=M-D",
                    "@" + trueLabel,
                    "D;JEQ"
            );

        } else {

            String negativeLabel = prefix + ".X_NEG";
            String sameSignLabel = prefix + ".SAME_SIGN";

            boolean greater = command.equals("gt");

            /*
             * Guarda y em R13 e verifica
             * se o primeiro operando (x) e negativo.
             */
            emit(
                    "@R13",
                    "M=D",
                    "@SP",
                    "A=M-1",
                    "D=M",
                    "@" + negativeLabel,
                    "D;JLT"
            );

            /*
             * Caso x seja maior ou igual a zero
             * e y seja negativo:
             *
             * gt = verdadeiro
             * lt = falso
             */
            emit(
                    "@R13",
                    "D=M",
                    "@" + (greater ? trueLabel : falseLabel),
                    "D;JLT",
                    "@" + sameSignLabel,
                    "0;JMP"
            );

            /*
             * Caso x seja negativo
             * e y seja maior ou igual a zero:
             *
             * gt = falso
             * lt = verdadeiro
             */
            emit(
                    "(" + negativeLabel + ")",
                    "@R13",
                    "D=M",
                    "@" + (greater ? falseLabel : trueLabel),
                    "D;JGE"
            );

            /*
             * Os operandos possuem o mesmo sinal.
             * Nesse caso, x - y nao causa overflow.
             */
            emit(
                    "(" + sameSignLabel + ")",
                    "@SP",
                    "A=M-1",
                    "D=M",
                    "@R13",
                    "D=D-M",
                    "@" + trueLabel,
                    greater ? "D;JGT" : "D;JLT"
            );
        }

        /*
         * Resultado falso: armazena 0.
         */
        emit(
                "(" + falseLabel + ")",
                "@SP",
                "A=M-1",
                "M=0",
                "@" + endLabel,
                "0;JMP"
        );

        /*
         * Resultado verdadeiro: armazena -1.
         */
        emit(
                "(" + trueLabel + ")",
                "@SP",
                "A=M-1",
                "M=-1",
                "(" + endLabel + ")"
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
     */
    public void writeArithmetic(String command)
            throws IOException {

        switch (command) {

            case "add" -> writeBinaryOperation("D+M");

            case "sub" -> writeBinaryOperation("M-D");

            case "and" -> writeBinaryOperation("D&M");

            case "or" -> writeBinaryOperation("D|M");

            case "neg" -> writeUnaryOperation("-M");

            case "not" -> writeUnaryOperation("!M");

            case "eq", "gt", "lt" -> writeComparison(command);

            default -> throw new UnsupportedOperationException(
                    "Comando aritmetico desconhecido: " + command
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