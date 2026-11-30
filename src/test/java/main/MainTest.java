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
    void shouldSkipUserReturnLabelsEvenWhenDeclaredAfterCalls() throws IOException {
        Path input = tempDir.resolve("Main.vm");
        Files.writeString(input, """
                function Main.run 0
                call Main.value 0
                label ret.0
                call Main.value 0
                label ret.2
                function Main.value 0
                push constant 1
                return
                """);
        var lines = Files.readAllLines(Main.translate(input));
        for (int i = 0; i < 4; i++) {
            assertEquals(1, java.util.Collections.frequency(lines, "(Main.run$ret." + i + ")"));
        }
        assertTrue(lines.contains("@Main.run$ret.1"));
        assertTrue(lines.contains("@Main.run$ret.3"));
    }

    @Test
    void shouldReserveLabelsBeforeEmittingBootstrap() throws IOException {
        Files.writeString(tempDir.resolve("Sys.vm"), "function Sys.init 0");
        Files.writeString(tempDir.resolve("Bootstrap.vm"), "label ret.0");
        var lines = Files.readAllLines(Main.translate(tempDir));
        assertEquals(1, java.util.Collections.frequency(lines, "(Bootstrap$ret.0)"));
        assertTrue(lines.contains("@Bootstrap$ret.1"));
    }

    @Test
    void shouldBootstrapOnlyForDirectoryContainingSysVm() throws IOException {
        Path folder = Files.createDirectory(tempDir.resolve("App"));
        Files.writeString(folder.resolve("Main.vm"), "function Main.run 0");
        String withoutSys = Files.readString(Main.translate(folder));
        assertTrue(withoutSys.startsWith("// function Main.run 0"));

        Path sys = folder.resolve("Sys.vm");
        Files.writeString(sys, "function Sys.init 0");
        assertTrue(Files.readString(Main.translate(sys)).startsWith("// function Sys.init 0"));

        String asm = Files.readString(Main.translate(folder));
        assertTrue(asm.startsWith("@256\nD=A\n@SP\nM=D\n"));
        int call = asm.indexOf("@Sys.init\n0;JMP");
        assertTrue(call >= 0 && call < asm.indexOf("// function Main.run 0"));
        assertEquals(call, asm.lastIndexOf("@Sys.init\n0;JMP"));
    }

    @Test
    void shouldCombineDirectVmFilesInOrderWithIndependentSymbols() throws IOException {
        Path folder = Files.createDirectory(tempDir.resolve("App"));
        Files.writeString(folder.resolve("B.vm"), "label START\npush static 0");
        Files.writeString(folder.resolve("A.vm"), "function A.run 0\npush static 0");
        Files.writeString(folder.resolve("notes.txt"), "invalid");
        Files.createDirectory(folder.resolve("nested.vm"));

        Path output = Main.translate(folder);
        assertEquals(folder.resolve("App.asm"), output);
        String asm = Files.readString(output);
        assertTrue(asm.contains("@A.0") && asm.contains("@B.0"));
        assertTrue(asm.indexOf("@A.0") < asm.indexOf("@B.0"));
        assertTrue(asm.contains("(B$START)"));
    }

    @Test
    void shouldPreserveDirectoryOutputWhenLaterFileFails() throws IOException {
        Path folder = Files.createDirectory(tempDir.resolve("App"));
        Files.writeString(folder.resolve("App.asm"), "// anterior");
        Files.writeString(folder.resolve("A.vm"), "push constant 1");
        Files.writeString(folder.resolve("B.vm"), "invalid");
        assertThrows(IllegalArgumentException.class, () -> Main.translate(folder));
        assertEquals("// anterior", Files.readString(folder.resolve("App.asm")));
    }

    @Test
    void shouldRejectEmptyDirectory() {
        assertThrows(IllegalArgumentException.class, () -> Main.translate(tempDir));
    }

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
    void shouldTranslateBranchCommands() throws IOException {
        Path input = tempDir.resolve("Flow.vm");
        Files.writeString(input, "label LOOP\nif-goto LOOP // consome a condicao\ngoto LOOP");
        assertEquals("""
                // label LOOP
                (Flow$LOOP)
                // if-goto LOOP
                @SP
                AM=M-1
                D=M
                @Flow$LOOP
                D;JNE
                // goto LOOP
                @Flow$LOOP
                0;JMP
                """.lines().toList(), Files.readAllLines(Main.translate(input)));
    }

    @Test
    void shouldRejectMalformedBranchCommands() throws IOException {
        Path input = tempDir.resolve("Invalid.vm");
        for (String command : new String[]{"label", "goto 9start", "if-goto A B"}) {
            Files.writeString(input, command);
            assertThrows(IllegalArgumentException.class, () -> Main.translate(input));
        }
    }

    @Test
    void shouldScopeLabelsAndAllocateOnlyDeclaredLocals() throws IOException {
        Path input = tempDir.resolve("Main.vm");
        Files.writeString(input, """
                function Main.first 0
                label LOOP
                goto LOOP
                function Main.second 1
                label LOOP
                if-goto LOOP
                """);
        String asm = Files.readString(Main.translate(input));
        assertTrue(asm.contains("(Main.first)\n// label LOOP\n(Main.first$LOOP)"));
        assertTrue(asm.contains("@Main.first$LOOP\n0;JMP"));
        assertTrue(asm.contains("(Main.second)\n@SP\nA=M\nM=0\n@SP\nM=M+1\n// label LOOP\n(Main.second$LOOP)"));
        assertTrue(asm.contains("@Main.second$LOOP\nD;JNE"));
    }

    @Test
    void shouldGenerateDistinctReturnAddressesForSuccessiveCalls() throws IOException {
        Path input = tempDir.resolve("Main.vm");
        Files.writeString(input, """
                function Main.run 0
                call Main.value 0
                call Main.value 0
                function Main.value 0
                push constant 7
                return
                """);
        String asm = Files.readString(Main.translate(input));
        for (String address : new String[]{"Main.run$ret.0", "Main.run$ret.1"}) {
            assertTrue(asm.contains("@" + address + "\nD=A"));
            assertTrue(asm.contains("@Main.value\n0;JMP\n(" + address + ")"));
        }
    }

    @Test
    void shouldRejectMalformedFunctionCommands() throws IOException {
        Path input = tempDir.resolve("Invalid.vm");
        for (String command : new String[]{"return 1", "function F", "function 9F 0", "function F -1",
                "call F", "call 1F 0", "call F -1", "call F 32768"}) {
            Files.writeString(input, command);
            assertThrows(IllegalArgumentException.class, () -> Main.translate(input));
        }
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

        Path input = tempDir.resolve("Invalid.vm");

        Path output = tempDir.resolve("Invalid.asm");

        /*
         * O primeiro comando e valido.
         * O segundo possui um indice static invalido.
         *
         * A falha nao deve sobrescrever o Assembly anterior.
         */
        Files.writeString(input, """
                push constant 10
                push static 240
                """);

        Files.writeString(output, "// Arquivo anterior");

        assertThrows(
                IllegalArgumentException.class,
                () -> Main.translate(input)
        );

        assertEquals(
                "// Arquivo anterior",
                Files.readString(output)
        );
    }

    @Test
    void shouldUseInputFileNameForStaticSymbols()
            throws IOException {

        Path input = tempDir.resolve("Storage.vm");

        Files.writeString(input, """
                push constant 10
                pop static 3
                push static 3
                """);

        Path output = Main.translate(input);

        assertEquals(
                tempDir.resolve("Storage.asm"),
                output
        );

        String expected = """
                // push constant 10
                @10
                D=A
                @SP
                A=M
                M=D
                @SP
                M=M+1
                // pop static 3
                @SP
                AM=M-1
                D=M
                @Storage.3
                M=D
                // push static 3
                @Storage.3
                D=M
                @SP
                A=M
                M=D
                @SP
                M=M+1
                """;

        assertEquals(
                expected.lines().toList(),
                Files.readAllLines(output)
        );
    }
}