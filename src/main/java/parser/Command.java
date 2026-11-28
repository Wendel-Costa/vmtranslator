package parser;

/**
 * Representa um comando VM decomposto pelo Parser.
 *
 * @param type   tipo do comando
 * @param arg1   primeiro argumento
 * @param arg2   segundo argumento, quando existente
 * @param source comando original normalizado
 */
public record Command(
        CommandType type,
        String arg1,
        Integer arg2,
        String source
) {
}