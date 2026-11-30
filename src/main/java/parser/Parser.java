package parser;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Le e interpreta os comandos de um arquivo VM.
 */
public final class Parser {

    private static final Set<String> ARITHMETIC = Set.of(
            "add",
            "sub",
            "neg",
            "eq",
            "gt",
            "lt",
            "and",
            "or",
            "not"
    );

    private static final Set<String> SEGMENTS = Set.of(
            "constant",
            "local",
            "argument",
            "this",
            "that",
            "temp",
            "pointer",
            "static"
    );

    private final List<Command> commands = new ArrayList<>();

    private int index = -1;

    public List<Command> commands() {
        return List.copyOf(commands);
    }

    /**
     * Carrega os comandos de um arquivo VM,
     * ignorando comentarios e linhas vazias.
     */
    public Parser(Path file) throws IOException {

        List<String> lines = Files.readAllLines(file);

        for (int i = 0; i < lines.size(); i++) {

            String line = lines.get(i)
                    .split("//", 2)[0]
                    .strip();

            if (line.isEmpty()) {
                continue;
            }

            commands.add(
                    parse(line, file + ":" + (i + 1))
            );
        }
    }

    /**
     * Interpreta uma linha da linguagem VM.
     */
    private static Command parse(
            String line,
            String location
    ) {

        String[] tokens = line.split("\\s+");

        String op = tokens[0];

        String source = String.join(" ", tokens);

        // Comandos aritmeticos e logicos.
        if (ARITHMETIC.contains(op)) {

            if (tokens.length != 1) {
                throw error(
                        location,
                        "Comando aritmetico deve ter apenas um token"
                );
            }

            return new Command(
                    CommandType.C_ARITHMETIC,
                    op,
                    null,
                    source
            );
        }

        if (op.equals("function") || op.equals("call")) {
            if (tokens.length != 3 || !tokens[1].matches("[A-Za-z_.:][A-Za-z0-9_.:]*")) {
                throw error(location, "Esperado: " + op + " nome quantidade");
            }
            CommandType type = op.equals("call") ? CommandType.C_CALL : CommandType.C_FUNCTION;
            return new Command(type, tokens[1], parseIndex(tokens[2], location), source);
        }

        if (op.equals("return")) {
            if (tokens.length != 1) {
                throw error(location, "return nao recebe argumentos");
            }
            return new Command(CommandType.C_RETURN, null, null, source);
        }

        CommandType branchType = switch (op) {
            case "label" -> CommandType.C_LABEL;
            case "goto" -> CommandType.C_GOTO;
            case "if-goto" -> CommandType.C_IF;
            default -> null;
        };

        if (branchType != null) {
            if (tokens.length != 2 || !tokens[1].matches("[A-Za-z_.:][A-Za-z0-9_.:]*")) {
                throw error(location, "Esperado: " + op + " rotulo valido");
            }
            return new Command(branchType, tokens[1], null, source);
        }

        // Comandos de acesso a memoria.
        if (op.equals("push") || op.equals("pop")) {

            if (tokens.length != 3) {
                throw error(
                        location,
                        "Esperado: " + op + " segmento indice"
                );
            }

            String segment = tokens[1];

            if (!SEGMENTS.contains(segment)) {
                throw error(
                        location,
                        "Segmento desconhecido: " + segment
                );
            }

            if (op.equals("pop") && segment.equals("constant")) {
                throw error(
                        location,
                        "pop constant nao e permitido"
                );
            }

            int value = parseIndex(tokens[2], location);

            if (segment.equals("pointer") && value > 1) {
                throw error(
                        location,
                        "pointer aceita apenas 0 ou 1"
                );
            }

            if (segment.equals("temp") && value > 7) {
                throw error(
                        location,
                        "temp aceita indices de 0 a 7"
                );
            }

            CommandType type = op.equals("push")
                    ? CommandType.C_PUSH
                    : CommandType.C_POP;

            return new Command(
                    type,
                    segment,
                    value,
                    source
            );
        }

        throw error(
                location,
                "Comando desconhecido: " + op
        );
    }

    /**
     * Converte e valida um indice numerico.
     */
    private static int parseIndex(
            String token,
            String location
    ) {

        try {

            if (!token.matches("[0-9]+")) {
                throw new NumberFormatException();
            }

            int value = Integer.parseInt(token);

            if (value > 32767) {
                throw new NumberFormatException();
            }

            return value;

        } catch (NumberFormatException e) {

            throw error(
                    location,
                    "Indice invalido (esperado 0 a 32767): " + token
            );
        }
    }

    /**
     * Cria uma excecao contendo o arquivo
     * e a linha em que ocorreu o erro.
     */
    private static IllegalArgumentException error(
            String location,
            String message
    ) {

        return new IllegalArgumentException(
                location + ": " + message
        );
    }

    /**
     * Indica se ainda existem comandos para leitura.
     */
    public boolean hasMoreCommands() {

        return index + 1 < commands.size();
    }

    /**
     * Avanca para o proximo comando.
     */
    public void advance() {

        if (!hasMoreCommands()) {
            throw new IllegalStateException(
                    "Nao ha mais comandos"
            );
        }

        index++;
    }

    /**
     * Retorna o comando atual.
     */
    public Command currentCommand() {

        if (index < 0) {
            throw new IllegalStateException(
                    "Chame advance() primeiro"
            );
        }

        return commands.get(index);
    }

    /**
     * Retorna o tipo do comando atual.
     */
    public CommandType commandType() {

        return currentCommand().type();
    }

    /**
     * Retorna o primeiro argumento do comando.
     */
    public String arg1() {

        return currentCommand().arg1();
    }

    /**
     * Retorna o segundo argumento do comando.
     */
    public int arg2() {

        Integer value = currentCommand().arg2();

        if (value == null) {
            throw new IllegalStateException(
                    "Comando nao possui arg2"
            );
        }

        return value;
    }
}