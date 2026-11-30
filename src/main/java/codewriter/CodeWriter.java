package codewriter;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;

/**
 * Traduz comandos VM para instrucoes Assembly Hack.
 */
public final class CodeWriter implements AutoCloseable {

    private final BufferedWriter writer;

    private String fileName;
    private String labelScope;
    private long callCounter;
    private final Set<String> reservedLabels;

    private String scopedLabel(String label) {
        return labelScope + "$" + label;
    }

    public void writeLabel(String label) throws IOException {
        emit("(" + scopedLabel(label) + ")");
    }

    public void writeGoto(String label) throws IOException {
        emit("@" + scopedLabel(label), "0;JMP");
    }

    public void writeIf(String label) throws IOException {
        popD();
        emit("@" + scopedLabel(label), "D;JNE");
    }

    public void writeFunction(String name, int localCount) throws IOException {
        labelScope = name;
        emit("(" + name + ")");
        for (int i = 0; i < localCount; i++) {
            emit("@SP", "A=M", "M=0", "@SP", "M=M+1");
        }
    }

    public void writeInit() throws IOException {
        labelScope = "Bootstrap";
        emit("@256", "D=A", "@SP", "M=D");
        writeCall("Sys.init", 0);
    }

    public void writeCall(String name, int argumentCount) throws IOException {
        String returnLabel;
        do {
            returnLabel = scopedLabel("ret." + callCounter++);
        } while (reservedLabels.contains(returnLabel));
        emit("@" + returnLabel, "D=A");
        pushD();
        for (String segment : new String[]{"LCL", "ARG", "THIS", "THAT"}) {
            emit("@" + segment, "D=M");
            pushD();
        }

        // ARG aponta para o primeiro argumento, abaixo das cinco palavras salvas.
        emit("@SP", "D=M", "@5", "D=D-A", "@" + argumentCount, "D=D-A", "@ARG", "M=D");
        emit("@SP", "D=M", "@LCL", "M=D", "@" + name, "0;JMP", "(" + returnLabel + ")");
    }

    public void writeReturn() throws IOException {
        // R13 percorre o frame. Salvar o retorno em R14 antes de sobrescrever *ARG.
        emit("@LCL", "D=M", "@R13", "M=D", "@5", "A=D-A", "D=M", "@R14", "M=D");
        popD();
        emit("@ARG", "A=M", "M=D", "@ARG", "D=M+1", "@SP", "M=D");

        for (String segment : new String[]{"THAT", "THIS", "ARG", "LCL"}) {
            emit("@R13", "AM=M-1", "D=M", "@" + segment, "M=D");
        }
        emit("@R14", "A=M", "0;JMP");
    }

    private long comparisonCounter = 0;

    /**
     * Abre o arquivo Assembly de saida.
     */
    public CodeWriter(Path output) throws IOException {

        this(output, Set.of());
    }

    public CodeWriter(Path output, Set<String> reservedLabels) throws IOException {
        this.reservedLabels = Set.copyOf(reservedLabels);
        this.writer = Files.newBufferedWriter(output);
    }

    /**
     * Define o nome do arquivo VM atual.
     */
    public void setFileName(String fileName) {

        this.fileName = fileName;
        this.labelScope = fileName;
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
     * Desempilha um valor e o armazena em D.
     */
    private void popD() throws IOException {

        emit(
                "@SP",
                "AM=M-1",
                "D=M"
        );
    }

    /**
     * Retorna o simbolo Assembly correspondente
     * ao endereco base do segmento.
     */
    private static String baseRegister(String segment) {

        return switch (segment) {

            case "local" -> "LCL";

            case "argument" -> "ARG";

            case "this" -> "THIS";

            case "that" -> "THAT";

            default -> throw new IllegalArgumentException(
                    "Segmento sem registrador base: " + segment
            );
        };
    }

    /**
     * Retorna o registrador correspondente
     * ao indice do segmento pointer.
     */
    private static String pointerRegister(int index) {

        return switch (index) {

            case 0 -> "THIS";

            case 1 -> "THAT";

            default -> throw new IllegalArgumentException(
                    "pointer aceita apenas os indices 0 e 1"
            );
        };
    }

    /**
     * Gera o simbolo Assembly de uma variavel estatica.
     *
     * Exemplo:
     * Foo.vm + static 3 = Foo.3
     */
    private String staticSymbol(int index) {

        if (fileName == null || fileName.isBlank()) {

            throw new IllegalStateException(
                    "Defina o nome do arquivo VM antes de usar static"
            );
        }

        /*
         * Os simbolos Hack devem comecar com uma letra
         * ou um dos caracteres especiais permitidos.
         */
        if (!fileName.matches(
                "[A-Za-z_.$:][A-Za-z0-9_.$:]*"
        )) {

            throw new IllegalArgumentException(
                    "Nome de arquivo invalido para static: "
                            + fileName
            );
        }

        return fileName + "." + index;
    }

    /**
     * Valida o indice de acesso a memoria.
     */
    private static void validateIndex(
            String segment,
            int index
    ) {

        if (index < 0 || index > 32767) {

            throw new IllegalArgumentException(
                    "Indice fora do intervalo permitido: " + index
            );
        }

        if (segment.equals("temp") && index > 7) {

            throw new IllegalArgumentException(
                    "temp aceita indices de 0 a 7"
            );
        }

        if (segment.equals("pointer") && index > 1) {

            throw new IllegalArgumentException(
                    "pointer aceita apenas os indices 0 e 1"
            );
        }

        if (segment.equals("static") && index > 239) {

            throw new IllegalArgumentException(
                    "static aceita indices de 0 a 239"
            );
        }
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
             * e y seja negativo.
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
             * e y seja maior ou igual a zero.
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

        // Resultado falso.
        emit(
                "(" + falseLabel + ")",
                "@SP",
                "A=M-1",
                "M=0",
                "@" + endLabel,
                "0;JMP"
        );

        // Resultado verdadeiro.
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
     */
    public void writePush(String segment, int index)
            throws IOException {

        validateIndex(segment, index);

        switch (segment) {

            case "constant" -> {

                emit(
                        "@" + index,
                        "D=A"
                );

                pushD();
            }

            case "local", "argument", "this", "that" -> {

                String base = baseRegister(segment);

                /*
                 * Calcula o endereco base + indice
                 * e carrega seu conteudo em D.
                 */
                emit(
                        "@" + base,
                        "D=M",
                        "@" + index,
                        "A=D+A",
                        "D=M"
                );

                pushD();
            }

            case "temp" -> {

                /*
                 * temp ocupa os registradores
                 * R5 ate R12.
                 */
                emit(
                        "@R" + (5 + index),
                        "D=M"
                );

                pushD();
            }

            case "pointer" -> {

                /*
                 * pointer 0 acessa THIS.
                 * pointer 1 acessa THAT.
                 */
                String register = pointerRegister(index);

                emit(
                        "@" + register,
                        "D=M"
                );

                pushD();
            }

            case "static" -> {

                /*
                 * Cada variavel estatica recebe
                 * um simbolo no formato Arquivo.indice.
                 */
                String symbol = staticSymbol(index);

                emit(
                        "@" + symbol,
                        "D=M"
                );

                pushD();
            }

            default -> throw new UnsupportedOperationException(
                    "Segmento desconhecido: " + segment
            );
        }
    }

    /**
     * Traduz comandos pop.
     */
    public void writePop(String segment, int index)
            throws IOException {

        validateIndex(segment, index);

        switch (segment) {

            case "local", "argument", "this", "that" -> {

                String base = baseRegister(segment);

                /*
                 * Calcula o endereco de destino
                 * e guarda em R13.
                 */
                emit(
                        "@" + base,
                        "D=M",
                        "@" + index,
                        "D=D+A",
                        "@R13",
                        "M=D"
                );

                // Desempilha o valor para D.
                popD();

                /*
                 * Recupera o endereco de destino
                 * e armazena o valor desempilhado.
                 */
                emit(
                        "@R13",
                        "A=M",
                        "M=D"
                );
            }

            case "temp" -> {

                popD();

                emit(
                        "@R" + (5 + index),
                        "M=D"
                );
            }

            case "pointer" -> {

                /*
                 * Modifica diretamente o registrador
                 * THIS ou THAT.
                 */
                String register = pointerRegister(index);

                popD();

                emit(
                        "@" + register,
                        "M=D"
                );
            }

            case "static" -> {

                /*
                 * Valida o simbolo antes de alterar
                 * a pilha.
                 */
                String symbol = staticSymbol(index);

                popD();

                emit(
                        "@" + symbol,
                        "M=D"
                );
            }

            case "constant" -> throw new IllegalArgumentException(
                    "pop constant nao e permitido"
            );

            default -> throw new UnsupportedOperationException(
                    "Segmento desconhecido: " + segment
            );
        }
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