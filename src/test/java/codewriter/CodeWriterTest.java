package codewriter;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class CodeWriterTest {

    @TempDir
    Path tempDir;

    /**
     * Traduz uma operacao aritmetica.
     */
    private List<String> translateArithmetic(String command)
            throws IOException {

        Path output = tempDir.resolve("Arithmetic.asm");

        try (CodeWriter writer = new CodeWriter(output)) {

            writer.writeArithmetic(command);
        }

        return Files.readAllLines(output);
    }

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

        assertEquals(
                List.of(
                        "@SP",
                        "AM=M-1",
                        "D=M",
                        "A=A-1",
                        "M=D+M"
                ),
                translateArithmetic("add")
        );
    }

    @Test
    void shouldTranslateSub()
            throws IOException {

        assertEquals(
                List.of(
                        "@SP",
                        "AM=M-1",
                        "D=M",
                        "A=A-1",
                        "M=M-D"
                ),
                translateArithmetic("sub")
        );
    }

    @Test
    void shouldTranslateNeg()
            throws IOException {

        assertEquals(
                List.of(
                        "@SP",
                        "A=M-1",
                        "M=-M"
                ),
                translateArithmetic("neg")
        );
    }

    @Test
    void shouldTranslateAnd()
            throws IOException {

        assertEquals(
                List.of(
                        "@SP",
                        "AM=M-1",
                        "D=M",
                        "A=A-1",
                        "M=D&M"
                ),
                translateArithmetic("and")
        );
    }

    @Test
    void shouldTranslateOr()
            throws IOException {

        assertEquals(
                List.of(
                        "@SP",
                        "AM=M-1",
                        "D=M",
                        "A=A-1",
                        "M=D|M"
                ),
                translateArithmetic("or")
        );
    }

    @Test
    void shouldTranslateNot()
            throws IOException {

        assertEquals(
                List.of(
                        "@SP",
                        "A=M-1",
                        "M=!M"
                ),
                translateArithmetic("not")
        );
    }

    @Test
    void shouldTranslateEq()
            throws IOException {

        String prefix = "__VM_INTERNAL$CMP.0";

        assertEquals(
                List.of(
                        "@SP",
                        "AM=M-1",
                        "D=M",
                        "A=A-1",
                        "D=M-D",
                        "@" + prefix + ".TRUE",
                        "D;JEQ",
                        "(" + prefix + ".FALSE)",
                        "@SP",
                        "A=M-1",
                        "M=0",
                        "@" + prefix + ".END",
                        "0;JMP",
                        "(" + prefix + ".TRUE)",
                        "@SP",
                        "A=M-1",
                        "M=-1",
                        "(" + prefix + ".END)"
                ),
                translateArithmetic("eq")
        );
    }

    @Test
    void shouldTranslateGtWithSignChecking()
            throws IOException {

        List<String> assembly = translateArithmetic("gt");

        String prefix = "__VM_INTERNAL$CMP.0";

        assertEquals(
                List.of(
                        "@SP",
                        "AM=M-1",
                        "D=M",
                        "@R13",
                        "M=D",
                        "@SP",
                        "A=M-1",
                        "D=M",
                        "@" + prefix + ".X_NEG",
                        "D;JLT",
                        "@R13",
                        "D=M",
                        "@" + prefix + ".TRUE",
                        "D;JLT",
                        "@" + prefix + ".SAME_SIGN",
                        "0;JMP",
                        "(" + prefix + ".X_NEG)",
                        "@R13",
                        "D=M",
                        "@" + prefix + ".FALSE",
                        "D;JGE",
                        "(" + prefix + ".SAME_SIGN)",
                        "@SP",
                        "A=M-1",
                        "D=M",
                        "@R13",
                        "D=D-M",
                        "@" + prefix + ".TRUE",
                        "D;JGT",
                        "(" + prefix + ".FALSE)",
                        "@SP",
                        "A=M-1",
                        "M=0",
                        "@" + prefix + ".END",
                        "0;JMP",
                        "(" + prefix + ".TRUE)",
                        "@SP",
                        "A=M-1",
                        "M=-1",
                        "(" + prefix + ".END)"
                ),
                assembly
        );
    }

    @Test
    void shouldTranslateLtWithSignChecking()
            throws IOException {

        List<String> assembly = translateArithmetic("lt");

        String prefix = "__VM_INTERNAL$CMP.0";

        assertEquals(
                List.of(
                        "@SP",
                        "AM=M-1",
                        "D=M",
                        "@R13",
                        "M=D",
                        "@SP",
                        "A=M-1",
                        "D=M",
                        "@" + prefix + ".X_NEG",
                        "D;JLT",
                        "@R13",
                        "D=M",
                        "@" + prefix + ".FALSE",
                        "D;JLT",
                        "@" + prefix + ".SAME_SIGN",
                        "0;JMP",
                        "(" + prefix + ".X_NEG)",
                        "@R13",
                        "D=M",
                        "@" + prefix + ".TRUE",
                        "D;JGE",
                        "(" + prefix + ".SAME_SIGN)",
                        "@SP",
                        "A=M-1",
                        "D=M",
                        "@R13",
                        "D=D-M",
                        "@" + prefix + ".TRUE",
                        "D;JLT",
                        "(" + prefix + ".FALSE)",
                        "@SP",
                        "A=M-1",
                        "M=0",
                        "@" + prefix + ".END",
                        "0;JMP",
                        "(" + prefix + ".TRUE)",
                        "@SP",
                        "A=M-1",
                        "M=-1",
                        "(" + prefix + ".END)"
                ),
                assembly
        );
    }

    @Test
    void shouldGenerateUniqueComparisonLabels()
            throws IOException {

        Path output = tempDir.resolve("Comparisons.asm");

        try (CodeWriter writer = new CodeWriter(output)) {

            writer.setFileName("First");

            writer.writeArithmetic("eq");
            writer.writeArithmetic("gt");

            writer.setFileName("Second");

            writer.writeArithmetic("lt");
            writer.writeArithmetic("eq");
            writer.writeArithmetic("gt");
            writer.writeArithmetic("lt");
        }

        List<String> assembly = Files.readAllLines(output);

        List<String> labels = assembly.stream()
                .filter(line -> line.startsWith("("))
                .map(line -> line.substring(
                        1,
                        line.length() - 1
                ))
                .toList();

        Set<String> uniqueLabels = new HashSet<>(labels);

        // Cada eq gera 3 rotulos.
        // Cada gt ou lt gera 5 rotulos.
        assertEquals(26, labels.size());

        assertEquals(
                labels.size(),
                uniqueLabels.size(),
                "Nao pode haver rotulos duplicados"
        );

        for (int i = 0; i < 6; i++) {

            String prefix = "__VM_INTERNAL$CMP." + i;

            assertTrue(uniqueLabels.contains(prefix + ".TRUE"));
            assertTrue(uniqueLabels.contains(prefix + ".FALSE"));
            assertTrue(uniqueLabels.contains(prefix + ".END"));
        }

        // Todo salto interno deve referenciar
        // um rotulo existente.
        for (String line : assembly) {

            if (line.startsWith("@__VM_INTERNAL$CMP.")) {

                assertTrue(
                        uniqueLabels.contains(line.substring(1)),
                        "Rotulo inexistente: " + line
                );
            }
        }
    }

    @Test
    void shouldRejectUnsupportedCommands()
            throws IOException {

        Path output = tempDir.resolve("Unsupported.asm");

        try (CodeWriter writer = new CodeWriter(output)) {

            assertThrows(
                    UnsupportedOperationException.class,
                    () -> writer.writePush("pointer", 0)
            );

            assertThrows(
                    UnsupportedOperationException.class,
                    () -> writer.writePop("pointer", 0)
            );

            assertThrows(
                    UnsupportedOperationException.class,
                    () -> writer.writePush("static", 0)
            );

            assertThrows(
                    UnsupportedOperationException.class,
                    () -> writer.writePop("static", 0)
            );

            assertThrows(
                    UnsupportedOperationException.class,
                    () -> writer.writeArithmetic("multiply")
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