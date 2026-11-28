package parser;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ParserTest {

    @TempDir
    Path tempDir;

    /**
     * Cria um arquivo VM temporario para cada teste.
     */
    private Parser createParser(String content)
            throws IOException {

        Path file = tempDir.resolve("Test.vm");

        Files.writeString(file, content);

        return new Parser(file);
    }

    @Test
    void shouldIgnoreCommentsAndEmptyLines()
            throws IOException {

        Parser parser = createParser("""
                // Comentario inicial

                push constant 7 // primeiro valor

                   push    constant    8

                add

                // Comentario final
                """);

        assertTrue(parser.hasMoreCommands());

        parser.advance();

        assertEquals(CommandType.C_PUSH, parser.commandType());
        assertEquals("constant", parser.arg1());
        assertEquals(7, parser.arg2());

        parser.advance();

        assertEquals(CommandType.C_PUSH, parser.commandType());
        assertEquals("constant", parser.arg1());
        assertEquals(8, parser.arg2());

        parser.advance();

        assertEquals(CommandType.C_ARITHMETIC, parser.commandType());
        assertEquals("add", parser.arg1());

        assertFalse(parser.hasMoreCommands());
    }

    @Test
    void shouldRecognizeAllArithmeticCommands()
            throws IOException {

        String[] operations = {
                "add", "sub", "neg",
                "eq", "gt", "lt",
                "and", "or", "not"
        };

        Parser parser = createParser(
                String.join("\n", operations)
        );

        for (String operation : operations) {

            assertTrue(parser.hasMoreCommands());

            parser.advance();

            assertEquals(
                    CommandType.C_ARITHMETIC,
                    parser.commandType()
            );

            assertEquals(operation, parser.arg1());
        }

        assertFalse(parser.hasMoreCommands());
    }

    @Test
    void shouldRecognizeAllMemorySegments()
            throws IOException {

        String[] segments = {
                "constant",
                "local",
                "argument",
                "this",
                "that",
                "temp",
                "pointer",
                "static"
        };

        for (String segment : segments) {

            Parser parser = createParser(
                    "push " + segment + " 0"
            );

            parser.advance();

            assertEquals(CommandType.C_PUSH, parser.commandType());
            assertEquals(segment, parser.arg1());
            assertEquals(0, parser.arg2());

            if (!segment.equals("constant")) {

                parser = createParser(
                        "pop " + segment + " 0"
                );

                parser.advance();

                assertEquals(CommandType.C_POP, parser.commandType());
                assertEquals(segment, parser.arg1());
                assertEquals(0, parser.arg2());
            }
        }
    }

    @Test
    void shouldNormalizeCommandSource()
            throws IOException {

        Parser parser = createParser(
                "  push\tconstant   17 // comentario"
        );

        parser.advance();

        assertEquals(
                "push constant 17",
                parser.currentCommand().source()
        );
    }

    @Test
    void shouldHandleEmptyFiles()
            throws IOException {

        Parser parser = createParser("""
                // Apenas comentarios

                """);

        assertFalse(parser.hasMoreCommands());
    }

    @Test
    void shouldRejectInvalidCommands() {

        String[] invalidCommands = {
                "multiply",
                "push",
                "push constant",
                "push unknown 0",
                "push constant -1",
                "push constant abc",
                "push constant 32768",
                "pop constant 0",
                "push pointer 2",
                "pop pointer 3",
                "push temp 8",
                "pop temp 9",
                "add 1"
        };

        for (String command : invalidCommands) {

            IllegalArgumentException exception = assertThrows(
                    IllegalArgumentException.class,
                    () -> createParser(
                            "// Comentario\n" + command
                    ),
                    "Deveria rejeitar: " + command
            );

            assertTrue(
                    exception.getMessage().contains("Test.vm:2:")
            );
        }
    }

    @Test
    void shouldRejectArg2ForArithmeticCommands()
            throws IOException {

        Parser parser = createParser("add");

        parser.advance();

        assertThrows(
                IllegalStateException.class,
                parser::arg2
        );
    }

    @Test
    void shouldControlParserIteration()
            throws IOException {

        Parser parser = createParser("push constant 10");

        assertThrows(
                IllegalStateException.class,
                parser::currentCommand
        );

        assertTrue(parser.hasMoreCommands());

        parser.advance();

        assertFalse(parser.hasMoreCommands());

        assertThrows(
                IllegalStateException.class,
                parser::advance
        );
    }
}