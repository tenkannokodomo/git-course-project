package edu.chronicle;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ResourceLock(Resources.SYSTEM_OUT)
@ResourceLock(Resources.SYSTEM_PROPERTIES)
class ChronicleCliTest {
    private static final String JOURNAL_PROPERTY = "chronicle.file";
    private static final List<String> ENTRIES = List.of(
            "[2026-01-03T00:00:00Z] First",
            "[2026-01-02T00:00:00Z] Second",
            "[2026-01-01T00:00:00Z] Third");

    @TempDir Path directory;
    private Path file;
    private String previousFile;
    private PrintStream previousOut;
    private PrintStream testOut;
    private final ByteArrayOutputStream output = new ByteArrayOutputStream();

    @BeforeEach void setUp() {
        file = directory.resolve("journal.txt");
        previousFile = System.setProperty(JOURNAL_PROPERTY, file.toString());
        previousOut = System.out;
        testOut = new PrintStream(output, true, StandardCharsets.UTF_8);
        System.setOut(testOut);
    }

    @AfterEach void tearDown() {
        System.setOut(previousOut);
        testOut.close();
        if (previousFile == null) {
            System.clearProperty(JOURNAL_PROPERTY);
        } else {
            System.setProperty(JOURNAL_PROPERTY, previousFile);
        }
    }

    @Test void listsTheLastEntriesInFileOrderWithoutChangingTheJournal() throws Exception {
        Files.write(file, ENTRIES, StandardCharsets.UTF_8);
        byte[] before = Files.readAllBytes(file);

        assertEquals(ENTRIES.subList(1, 3), run("list", "--limit", "2"));
        assertArrayEquals(before, Files.readAllBytes(file));
    }

    @ParameterizedTest
    @ValueSource(strings = {"5", "2147483648"})
    void showsTheEntireJournalWhenTheLimitExceedsItsSize(String limit) throws Exception {
        Files.write(file, ENTRIES, StandardCharsets.UTF_8);

        assertEquals(ENTRIES, run("list", "--limit", limit));
    }

    @Test void showsAllEntriesWhenTheLimitEqualsTheirCount() throws Exception {
        Files.write(file, ENTRIES, StandardCharsets.UTF_8);

        assertEquals(ENTRIES, run("list", "--limit", "3"));
    }

    @Test void showsOnlyTheLastEntryWhenTheLimitIsOne() throws Exception {
        Files.write(file, ENTRIES, StandardCharsets.UTF_8);

        assertEquals(List.of(ENTRIES.get(2)), run("list", "--limit", "1"));
    }

    @Test void emptyJournalProducesNoOutput() throws Exception {
        Files.createFile(file);

        assertEquals(List.of(), run("list", "--limit", "5"));
        assertEquals(0, Files.size(file));
    }

    @Test void absentJournalProducesNoOutputAndIsNotCreated() throws Exception {
        assertEquals(List.of(), run("list", "--limit", "5"));
        assertFalse(Files.exists(file));
    }

    @Test void limitReadsOnlyTheActiveJournal() throws Exception {
        Path archive = directory.resolve("journal.txt.1");
        Files.write(file, ENTRIES, StandardCharsets.UTF_8);
        Files.writeString(archive, "archived entry", StandardCharsets.UTF_8);
        byte[] before = Files.readAllBytes(archive);

        assertEquals(ENTRIES, run("list", "--limit", "5"));
        assertArrayEquals(before, Files.readAllBytes(archive));
    }

    @Test void ordinaryListStillShowsTheEntireJournal() throws Exception {
        Files.write(file, ENTRIES, StandardCharsets.UTF_8);

        assertEquals(ENTRIES, run("list"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "abc", "1.5"})
    void rejectsInvalidLimits(String limit) {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> run("list", "--limit", limit));

        assertTrue(error.getMessage().contains("positive integer"));
    }

    @Test void rejectsAMissingLimit() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> run("list", "--limit"));

        assertTrue(error.getMessage().contains("--limit N"));
    }

    private List<String> run(String... args) throws Exception {
        ChronicleCli.run(args);
        return output.toString(StandardCharsets.UTF_8).lines().collect(Collectors.toList());
    }
}
