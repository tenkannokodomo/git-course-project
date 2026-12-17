package edu.chronicle;

import java.io.IOException;
import java.math.BigInteger;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

public final class ChronicleCli {
    private ChronicleCli() {}

    public static void main(String[] args) {
        try {
            run(args);
        } catch (IOException | IllegalArgumentException | java.time.DateTimeException e) {
            System.err.println("Error: " + e.getMessage());
            System.exit(1);
        }
    }

    static void run(String[] args) throws IOException {
        if (args.length == 0) {
            throw new IllegalArgumentException("Usage: add <text> | list [--limit N] | search <YYYY-MM-DD> (UTC journal)");
        }
        Path path = Path.of(System.getProperty("chronicle.file", "journal.txt"));
        Journal journal = new Journal(path, Clock.systemUTC());
        switch (args[0]) {
            case "add":
                if (args.length < 2) {
                    throw new IllegalArgumentException("add requires text.");
                }
                journal.add(String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length)));
                System.out.println("Entry added.");
                break;
            case "list":
                listEntries(journal, args).forEach(System.out::println);
                break;
            case "search":
                if (args.length != 2) {
                    throw new IllegalArgumentException("search requires one ISO date.");
                }
                journal.search(LocalDate.parse(args[1])).forEach(System.out::println);
                break;
            default:
                throw new IllegalArgumentException("Unknown command: " + args[0]);
        }
    }

    private static List<String> listEntries(Journal journal, String[] args) throws IOException {
        if (args.length == 1) {
            return journal.list();
        }
        if (args.length != 3 || !args[1].equals("--limit")) {
            throw new IllegalArgumentException("Usage: list [--limit N], where N is a positive integer.");
        }

        BigInteger limit;
        try {
            limit = new BigInteger(args[2]);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("N must be a positive integer.", e);
        }
        if (limit.signum() <= 0) {
            throw new IllegalArgumentException("N must be a positive integer.");
        }

        List<String> entries = journal.list();
        int size = entries.size();
        int count = limit.min(BigInteger.valueOf(size)).intValue();
        return entries.subList(size - count, size);
    }
}
