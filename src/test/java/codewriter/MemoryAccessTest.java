package codewriter;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class MemoryAccessTest {

    @TempDir
    Path tempDir;

    private static final Map<String, String> BASE_REGISTERS =
            Map.of(
                    "local", "LCL",
                    "argument", "ARG",
                    "this", "THIS",
                    "that", "THAT"
            );

    /**
     * Traduz um comando push.
     */
    private List<String> translatePush(
            String segment,
            int index
    ) throws IOException {

        Path output = tempDir.resolve("Push.asm");

        try (CodeWriter writer = new CodeWriter(output)) {

            writer.writePush(segment, index);
        }

        return Files.readAllLines(output);
    }

    /**
     * Traduz um comando pop.
     */
    private List<String> translatePop(
            String segment,
            int index
    ) throws IOException {

        Path output = tempDir.resolve("Pop.asm");

        try (CodeWriter writer = new CodeWriter(output)) {

            writer.writePop(segment, index);
        }

        return Files.readAllLines(output);
    }

    @Test
    void shouldTranslatePushForBaseSegments()
            throws IOException {

        for (var entry : BASE_REGISTERS.entrySet()) {

            String segment = entry.getKey();
            String register = entry.getValue();

            for (int index : new int[]{0, 1, 3, 10}) {

                assertEquals(
                        List.of(
                                "@" + register,
                                "D=M",
                                "@" + index,
                                "A=D+A",
                                "D=M",
                                "@SP",
                                "A=M",
                                "M=D",
                                "@SP",
                                "M=M+1"
                        ),
                        translatePush(segment, index),
                        "Falha em push " + segment + " " + index
                );
            }
        }
    }

    @Test
    void shouldTranslatePopForBaseSegments()
            throws IOException {

        for (var entry : BASE_REGISTERS.entrySet()) {

            String segment = entry.getKey();
            String register = entry.getValue();

            for (int index : new int[]{0, 1, 3, 10}) {

                assertEquals(
                        List.of(
                                "@" + register,
                                "D=M",
                                "@" + index,
                                "D=D+A",
                                "@R13",
                                "M=D",
                                "@SP",
                                "AM=M-1",
                                "D=M",
                                "@R13",
                                "A=M",
                                "M=D"
                        ),
                        translatePop(segment, index),
                        "Falha em pop " + segment + " " + index
                );
            }
        }
    }

    @Test
    void shouldTranslatePushForAllTempRegisters()
            throws IOException {

        for (int index = 0; index <= 7; index++) {

            assertEquals(
                    List.of(
                            "@R" + (5 + index),
                            "D=M",
                            "@SP",
                            "A=M",
                            "M=D",
                            "@SP",
                            "M=M+1"
                    ),
                    translatePush("temp", index),
                    "Falha em push temp " + index
            );
        }
    }

    @Test
    void shouldTranslatePopForAllTempRegisters()
            throws IOException {

        for (int index = 0; index <= 7; index++) {

            assertEquals(
                    List.of(
                            "@SP",
                            "AM=M-1",
                            "D=M",
                            "@R" + (5 + index),
                            "M=D"
                    ),
                    translatePop("temp", index),
                    "Falha em pop temp " + index
            );
        }
    }

    @Test
    void shouldTranslatePushForPointerRegisters()
            throws IOException {

        String[] registers = {"THIS", "THAT"};

        for (int index = 0; index <= 1; index++) {

            assertEquals(
                    List.of(
                            "@" + registers[index],
                            "D=M",
                            "@SP",
                            "A=M",
                            "M=D",
                            "@SP",
                            "M=M+1"
                    ),
                    translatePush("pointer", index),
                    "Falha em push pointer " + index
            );
        }
    }

    @Test
    void shouldTranslatePopForPointerRegisters()
            throws IOException {

        String[] registers = {"THIS", "THAT"};

        for (int index = 0; index <= 1; index++) {

            assertEquals(
                    List.of(
                            "@SP",
                            "AM=M-1",
                            "D=M",
                            "@" + registers[index],
                            "M=D"
                    ),
                    translatePop("pointer", index),
                    "Falha em pop pointer " + index
            );
        }
    }

    @Test
    void shouldRejectInvalidPointerIndices()
            throws IOException {

        Path output = tempDir.resolve("InvalidPointer.asm");

        try (CodeWriter writer = new CodeWriter(output)) {

            for (int index : new int[]{-1, 2, 3, 32767, 32768}) {

                assertThrows(
                        IllegalArgumentException.class,
                        () -> writer.writePush("pointer", index)
                );

                assertThrows(
                        IllegalArgumentException.class,
                        () -> writer.writePop("pointer", index)
                );
            }
        }

        assertTrue(Files.readAllLines(output).isEmpty());
    }

    @Test
    void shouldRejectInvalidMemoryIndices()
            throws IOException {

        Path output = tempDir.resolve("Invalid.asm");

        try (CodeWriter writer = new CodeWriter(output)) {

            for (String segment : BASE_REGISTERS.keySet()) {

                assertThrows(
                        IllegalArgumentException.class,
                        () -> writer.writePush(segment, -1)
                );

                assertThrows(
                        IllegalArgumentException.class,
                        () -> writer.writePop(segment, -1)
                );

                assertThrows(
                        IllegalArgumentException.class,
                        () -> writer.writePush(segment, 32768)
                );

                assertThrows(
                        IllegalArgumentException.class,
                        () -> writer.writePop(segment, 32768)
                );
            }

            assertThrows(
                    IllegalArgumentException.class,
                    () -> writer.writePush("temp", -1)
            );

            assertThrows(
                    IllegalArgumentException.class,
                    () -> writer.writePop("temp", -1)
            );

            assertThrows(
                    IllegalArgumentException.class,
                    () -> writer.writePush("temp", 8)
            );

            assertThrows(
                    IllegalArgumentException.class,
                    () -> writer.writePop("temp", 8)
            );
        }

        assertTrue(Files.readAllLines(output).isEmpty());
    }

    @Test
    void shouldRejectPopConstant()
            throws IOException {

        Path output = tempDir.resolve("InvalidPop.asm");

        try (CodeWriter writer = new CodeWriter(output)) {

            assertThrows(
                    IllegalArgumentException.class,
                    () -> writer.writePop("constant", 0)
            );
        }

        assertTrue(Files.readAllLines(output).isEmpty());
    }
}