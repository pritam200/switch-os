package com.switchos.content;

import java.nio.file.Path;
import java.util.List;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

public final class ContentCli {

    private ContentCli() {
    }

    public static void main(String[] args) {
        if (args.length < 2 || !List.of("validate", "load").contains(args[0])) {
            System.err.println("usage: validate <content-dir> | load <content-dir> <git-commit>");
            System.exit(2);
        }
        Path root = Path.of(args[1]).toAbsolutePath().normalize();
        ContentReader.Result read = new ContentReader().read(root);
        List<ContentIssue> issues = new java.util.ArrayList<>(read.issues());
        if (read.issues().stream().noneMatch(i -> i.level() == ContentIssue.Level.ERROR)) {
            issues.addAll(new ContentValidator().validate(read.bundle()));
        }
        long errors = issues.stream().filter(i -> i.level() == ContentIssue.Level.ERROR).count();
        long warnings = issues.size() - errors;
        issues.forEach(System.out::println);
        int topics = read.bundle().tracks().stream().mapToInt(t -> t.topics().size()).sum();
        System.out.printf("%d tracks, %d topics, %d resources, %d problems: %d errors, %d warnings%n",
                read.bundle().tracks().size(), topics, read.bundle().resources().size(), read.bundle().problems().size(),
                errors, warnings);
        if (errors > 0) {
            System.exit(1);
        }
        if (args[0].equals("load")) {
            if (args.length < 3) {
                System.err.println("load needs the git commit of the content repo");
                System.exit(2);
            }
            String url = requireEnv("SWITCHOS_DB_URL");
            var dataSource = new DriverManagerDataSource(url, requireEnv("SWITCHOS_DB_USER"), System.getenv().getOrDefault("SWITCHOS_DB_PASSWORD", ""));
            long id = new ContentLoader(dataSource).load(read.bundle(), issues, args[2]);
            System.out.println("Loaded content release " + id);
        }
    }

    private static String requireEnv(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            System.err.println(name + " is not set");
            System.exit(2);
        }
        return value;
    }
}
