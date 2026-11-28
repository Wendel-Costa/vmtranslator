package codewriter;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CodeWriterTest {

    @TempDir
    Path tempDir;

    @Test
    void shouldTranslatePushConstant()
            throws IOException {

        Path output = tempDir.resolve("Push.asm");

        try (CodeWriter writer = new CodeWriter(output)) {

            writer.writeComment("push constant 17");

            writer.writePush("constant", 17);
        }

        assertEquals(
                List.of(
                        "// push constant 17",
                        "@17",
                        "D=A",
                        "@SP",
                        "A=M",
                        "M=D",
                        "@SP",
                        "M=M+1"
                ),
                Files.readAllLines(output)
        );
    }

    @Test
    void shouldTranslateAdd()
            throws IOException {

        Path output = tempDir.resolve("Add.asm");

        try (CodeWriter writer = new CodeWriter(output)) {

            writer.writeArithmetic("add");
        }

        assertEquals(
                List.of(
                        "@SP",
                        "AM=M-1",
                        "D=M",
                        "A=A-1",
                        "M=D+M"
                ),
                Files.readAllLines(output)
        );
    }

    @Test
    void shouldRejectUnsupportedCommands()
            throws IOException {

        Path output = tempDir.resolve("Unsupported.asm");

        try (CodeWriter writer = new CodeWriter(output)) {

            assertThrows(
                    UnsupportedOperationException.class,
                    () -> writer.writePush("local", 0)
            );

            assertThrows(
                    UnsupportedOperationException.class,
                    () -> writer.writePop("local", 0)
            );

            assertThrows(
                    UnsupportedOperationException.class,
                    () -> writer.writeArithmetic("sub")
            );
        }
    }

    @Test
    void shouldRejectInvalidConstant()
            throws IOException {

        Path output = tempDir.resolve("Invalid.asm");

        try (CodeWriter writer = new CodeWriter(output)) {

            assertThrows(
                    IllegalArgumentException.class,
                    () -> writer.writePush("constant", -1)
            );

            assertThrows(
                    IllegalArgumentException.class,
                    () -> writer.writePush("constant", 32768)
            );
        }
    }
}