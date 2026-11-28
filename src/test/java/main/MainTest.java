package main;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class MainTest {

    @TempDir
    Path tempDir;

    @Test
    void shouldTranslateSimpleAdd()
            throws IOException {

        Path input = tempDir.resolve("SimpleAdd.vm");

        Files.writeString(input, """
                // Soma de dois valores

                push constant 7
                push constant 8
                add
                """);

        Path output = Main.translate(input);

        assertEquals(
                tempDir.resolve("SimpleAdd.asm"),
                output
        );

        assertTrue(Files.exists(output));

        String expected = """
                // push constant 7
                @7
                D=A
                @SP
                A=M
                M=D
                @SP
                M=M+1
                // push constant 8
                @8
                D=A
                @SP
                A=M
                M=D
                @SP
                M=M+1
                // add
                @SP
                AM=M-1
                D=M
                A=A-1
                M=D+M
                """;

        assertEquals(
                expected.lines().toList(),
                Files.readAllLines(output)
        );
    }

    @Test
    void shouldRejectMissingFile() {

        Path input = tempDir.resolve("Missing.vm");

        assertThrows(
                IllegalArgumentException.class,
                () -> Main.translate(input)
        );
    }

    @Test
    void shouldRejectInvalidExtension()
            throws IOException {

        Path input = tempDir.resolve("Test.txt");

        Files.writeString(input, "push constant 10");

        assertThrows(
                IllegalArgumentException.class,
                () -> Main.translate(input)
        );
    }

    @Test
    void shouldPreserveOutputWhenTranslationFails()
            throws IOException {

        Path input = tempDir.resolve("Unsupported.vm");

        Path output = tempDir.resolve("Unsupported.asm");

        Files.writeString(input, """
                push constant 10
                push pointer 0
                """);

        Files.writeString(output, "// Arquivo anterior");

        assertThrows(
                UnsupportedOperationException.class,
                () -> Main.translate(input)
        );

        assertEquals(
                "// Arquivo anterior",
                Files.readString(output)
        );
    }
}