package codewriter;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class StaticAccessTest {

    @TempDir
    Path tempDir;

    @Test
    void shouldTranslatePushStatic()
            throws IOException {

        Path output = tempDir.resolve("Push.asm");

        for (int index : new int[]{0, 1, 3, 8, 239}) {

            try (CodeWriter writer = new CodeWriter(output)) {

                writer.setFileName("Foo");

                writer.writePush("static", index);
            }

            assertEquals(
                    List.of(
                            "@Foo." + index,
                            "D=M",
                            "@SP",
                            "A=M",
                            "M=D",
                            "@SP",
                            "M=M+1"
                    ),
                    Files.readAllLines(output),
                    "Falha em push static " + index
            );
        }
    }

    @Test
    void shouldTranslatePopStatic()
            throws IOException {

        Path output = tempDir.resolve("Pop.asm");

        for (int index : new int[]{0, 1, 3, 8, 239}) {

            try (CodeWriter writer = new CodeWriter(output)) {

                writer.setFileName("Foo");

                writer.writePop("static", index);
            }

            assertEquals(
                    List.of(
                            "@SP",
                            "AM=M-1",
                            "D=M",
                            "@Foo." + index,
                            "M=D"
                    ),
                    Files.readAllLines(output),
                    "Falha em pop static " + index
            );
        }
    }

    @Test
    void shouldKeepStaticVariablesSeparateByFile()
            throws IOException {

        Path output = tempDir.resolve("MultipleFiles.asm");

        try (CodeWriter writer = new CodeWriter(output)) {

            writer.setFileName("Class1");

            writer.writePop("static", 0);

            writer.writePush("static", 0);

            writer.setFileName("Class2");

            writer.writePop("static", 0);

            writer.writePush("static", 0);

            writer.setFileName("Class1");

            writer.writePush("static", 0);
        }

        List<String> assembly = Files.readAllLines(output);

        List<String> staticReferences = assembly.stream()
                .filter(line ->
                        line.startsWith("@Class1.")
                                || line.startsWith("@Class2.")
                )
                .toList();

        assertEquals(
                List.of(
                        "@Class1.0",
                        "@Class1.0",
                        "@Class2.0",
                        "@Class2.0",
                        "@Class1.0"
                ),
                staticReferences
        );
    }

    @Test
    void shouldRejectInvalidStaticIndices()
            throws IOException {

        Path output = tempDir.resolve("InvalidIndex.asm");

        try (CodeWriter writer = new CodeWriter(output)) {

            writer.setFileName("Foo");

            for (int index : new int[]{-1, 240, 32767, 32768}) {

                assertThrows(
                        IllegalArgumentException.class,
                        () -> writer.writePush("static", index)
                );

                assertThrows(
                        IllegalArgumentException.class,
                        () -> writer.writePop("static", index)
                );
            }
        }

        assertTrue(Files.readAllLines(output).isEmpty());
    }

    @Test
    void shouldRejectMissingOrInvalidFileNames()
            throws IOException {

        Path output = tempDir.resolve("InvalidFileName.asm");

        try (CodeWriter writer = new CodeWriter(output)) {

            assertThrows(
                    IllegalStateException.class,
                    () -> writer.writePush("static", 0)
            );

            assertThrows(
                    IllegalStateException.class,
                    () -> writer.writePop("static", 0)
            );

            writer.setFileName("");

            assertThrows(
                    IllegalStateException.class,
                    () -> writer.writePush("static", 0)
            );

            assertThrows(
                    IllegalStateException.class,
                    () -> writer.writePop("static", 0)
            );

            String[] invalidNames = {
                    "123File",
                    "File Name",
                    "File-Name",
                    "Folder/File"
            };

            for (String name : invalidNames) {

                writer.setFileName(name);

                assertThrows(
                        IllegalArgumentException.class,
                        () -> writer.writePush("static", 0)
                );

                assertThrows(
                        IllegalArgumentException.class,
                        () -> writer.writePop("static", 0)
                );
            }
        }

        assertTrue(Files.readAllLines(output).isEmpty());
    }
}