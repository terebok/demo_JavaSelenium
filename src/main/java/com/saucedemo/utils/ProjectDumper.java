package com.saucedemo.utils;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.Charset;
import java.nio.charset.MalformedInputException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ProjectDumper {

    // [AI-MARK]
    private static final Set<String> SKIP_DIRS = new HashSet<>(Arrays.asList(
            "target", ".idea", ".allure", ".git", ".venv", "venv", "node_modules", "dump"
    ));

    private static final Set<String> BINARY_EXTS = new HashSet<>(Arrays.asList(
            ".png", ".gif", ".jpg", ".jpeg", ".ico", ".jar", ".class", ".so", ".exe", ".dll", ".zip"
    ));

    // [AI-MARK] Источник точных значений — существующий файл testdata.properties
    private static final String TESTDATA_FILE = "src/test/resources/testdata.properties";

    private static final Pattern EMAIL_PATTERN = Pattern.compile("[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}");

    // [AI-MARK]
    private static final Pattern LOCAL_PATH_PATTERN = Pattern.compile("[A-Za-z]:\\\\[^:*?\"<>|\\r\\n]*\\\\[^:*?\"<>|\\r\\n]+");

    private static final Pattern IP_PATTERN = Pattern.compile("\\b\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}\\b");

    // [AI-MARK]
    private static final Pattern GITHUB_URL_PATTERN = Pattern.compile("https?://github\\.com/[^\\s\"'<>)]+");

    private final Map<String, String> mapping = new LinkedHashMap<>();
    private int counter = 1;
    private final List<String> exactMatches = new ArrayList<>();

    public static void main(String[] args) {
        try {
            new ProjectDumper().generateDump();
            System.out.println("Дамп успешно сгенерирован.");
        } catch (Exception e) {
            System.err.println("Ошибка при генерации дампа: " + e.getMessage());
            e.printStackTrace();
        }
    }

    public void generateDump() throws IOException {
        Path root = Paths.get("").toAbsolutePath().normalize();

        // [AI-MARK] Точные значения читаются из testdata.properties
        loadExactMatches(root);

        Path outputFile = root.resolve("dump/project_dump.txt");
        Path mappingFile = root.resolve("dump/project_dump_keys.txt");

        List<String> outLines = new ArrayList<>();
        outLines.add("# СТРУКТУРА ПРОЕКТА ДЛЯ АНАЛИЗА ИИ");

        String safeRootStr = maskText(root.toString(), "MASK");
        outLines.add("# Корневой каталог: " + safeRootStr);

        DateTimeFormatter dtf = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        outLines.add("# Сгенерировано: " + LocalDateTime.now().format(dtf));
        outLines.add("=".repeat(80));
        outLines.add("");

        outLines.add("## ДЕРЕВО КАТАЛОГОВ");
        outLines.add("```text");
        outLines.add(safeRootStr + "/");
        printTree(root, "", outLines);
        outLines.add("```");
        outLines.add("");
        outLines.add("=".repeat(80));
        outLines.add("");

        outLines.add("## СОДЕРЖИМОЕ ФАЙЛОВ");
        outLines.add("");

        List<Path> allFiles = new ArrayList<>();
        collectFiles(root, allFiles);
        allFiles.sort(Comparator.comparing(Path::toString));

        int count = 0;
        for (Path path : allFiles) {
            Path rel = root.relativize(path);
            if (path.equals(outputFile) || path.equals(mappingFile)) {
                continue;
            }

            String safeRel = maskText(rel.toString().replace("\\", "/"), "MASK");
            String ext = getFileExtension(path.getFileName().toString()).toLowerCase();

            if (BINARY_EXTS.contains(ext)) {
                outLines.add("### ФАЙЛ: " + safeRel + "  [пропущен: двоичный]");
                outLines.add("");
                continue;
            }

            String content;
            try {
                content = Files.readString(path, StandardCharsets.UTF_8);
            } catch (MalformedInputException e) {
                try {
                    content = Files.readString(path, Charset.forName("windows-1251"));
                } catch (Exception ex) {
                    outLines.add("### ФАЙЛ: " + safeRel + "  [нет доступа]");
                    outLines.add("");
                    continue;
                }
            } catch (IOException e) {
                outLines.add("### ФАЙЛ: " + safeRel + "  [нет доступа]");
                outLines.add("");
                continue;
            }

            String safeContent = maskText(content, "MASK");

            outLines.add("### ФАЙЛ: " + safeRel);
            outLines.add("```");
            outLines.add(safeContent);
            outLines.add("```");
            outLines.add("");
            count++;
        }

        outLines.add("=".repeat(80));
        outLines.add("# ИТОГО ФАЙЛОВ В ДАМПЕ: " + count);

        Files.write(outputFile, String.join("\n", outLines).getBytes(StandardCharsets.UTF_8));

        List<String> keyLines = new ArrayList<>();
        keyLines.add("# СЛОВАРЬ ОБЕЗЛИЧЕННЫХ ДАННЫХ");
        keyLines.add("# Формат: [МЕТКА] = ОРИГИНАЛЬНОЕ ЗНАЧЕНИЕ");
        keyLines.add("=".repeat(80));
        keyLines.add("");
        for (Map.Entry<String, String> entry : mapping.entrySet()) {
            keyLines.add(entry.getKey() + " = " + entry.getValue());
        }
        Files.write(mappingFile, String.join("\n", keyLines).getBytes(StandardCharsets.UTF_8));
    }

    // [AI-MARK] Загрузка точных значений из testdata.properties
    private void loadExactMatches(Path root) throws IOException {
        exactMatches.clear();
        Path file = root.resolve(TESTDATA_FILE);
        if (!Files.isRegularFile(file)) {
            System.out.println("Внимание: файл " + TESTDATA_FILE + " не найден. Точные значения не маскируются.");
            return;
        }
        Properties props = new Properties();
        try (InputStream input = Files.newInputStream(file)) {
            props.load(input);
        }
        for (String key : props.stringPropertyNames()) {
            String value = props.getProperty(key);
            if (value != null && !value.trim().isEmpty()) {
                exactMatches.add(value.trim());
            }
        }
        exactMatches.sort((a, b) -> Integer.compare(b.length(), a.length()));
    }

    private void printTree(Path directory, String prefix, List<String> lines) throws IOException {
        List<Path> entries = new ArrayList<>();
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(directory)) {
            for (Path entry : stream) {
                if (!isSkipped(entry)) {
                    entries.add(entry);
                }
            }
        }

        entries.sort((a, b) -> {
            boolean aIsDir = Files.isDirectory(a);
            boolean bIsDir = Files.isDirectory(b);
            if (aIsDir != bIsDir) return aIsDir ? -1 : 1;
            return a.getFileName().toString().toLowerCase().compareTo(b.getFileName().toString().toLowerCase());
        });

        for (int i = 0; i < entries.size(); i++) {
            Path entry = entries.get(i);
            boolean isLast = (i == entries.size() - 1);
            String connector = isLast ? "└── " : "├── ";
            String suffix = Files.isDirectory(entry) ? "/" : "";

            String safeName = maskText(entry.getFileName().toString(), "MASK");
            lines.add(prefix + connector + safeName + suffix);

            if (Files.isDirectory(entry)) {
                String extension = isLast ? "    " : "│   ";
                printTree(entry, prefix + extension, lines);
            }
        }
    }

    private void collectFiles(Path dir, List<Path> files) throws IOException {
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir)) {
            for (Path entry : stream) {
                if (Files.isDirectory(entry)) {
                    if (!isSkipped(entry)) {
                        collectFiles(entry, files);
                    }
                } else if (Files.isRegularFile(entry)) {
                    if (!isSkipped(entry)) {
                        files.add(entry);
                    }
                }
            }
        }
    }

    private boolean isSkipped(Path entry) {
        if (Files.isSymbolicLink(entry)) {
            return true;
        }
        String name = entry.getFileName().toString();
        if (SKIP_DIRS.contains(name)) {
            return true;
        }
        if (name.toLowerCase().endsWith(".iml")) {
            return true;
        }
        return false;
    }

    // [AI-MARK]
    private String maskText(String text, String defaultLabel) {
        if (text == null || text.isEmpty()) return text;

        List<String> githubUrls = new ArrayList<>();
        Matcher gm = GITHUB_URL_PATTERN.matcher(text);
        StringBuffer sb = new StringBuffer();
        while (gm.find()) {
            githubUrls.add(gm.group());
            gm.appendReplacement(sb, Matcher.quoteReplacement("@@GITHUB_URL_" + (githubUrls.size() - 1) + "@@"));
        }
        gm.appendTail(sb);
        text = sb.toString();

        // [AI-MARK] Сначала пути, email, IP — потом точные совпадения из testdata.properties
        text = applyRegex(text, LOCAL_PATH_PATTERN);
        text = applyRegex(text, EMAIL_PATTERN);
        text = applyIpRegex(text);

        for (String match : exactMatches) {
            if (text.contains(match)) {
                text = text.replace(match, getMask(match));
            }
        }

        for (int i = 0; i < githubUrls.size(); i++) {
            text = text.replace("@@GITHUB_URL_" + i + "@@", githubUrls.get(i));
        }

        return text;
    }

    // [AI-MARK]
    private String applyIpRegex(String text) {
        String[] lines = text.split("\n", -1);
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            String lower = line.toLowerCase();
            if (lower.contains("version") || lower.contains("artifact")) {
                result.append(line);
            } else {
                result.append(applyRegex(line, IP_PATTERN));
            }
            if (i < lines.length - 1) {
                result.append("\n");
            }
        }
        return result.toString();
    }

    private String applyRegex(String text, Pattern pattern) {
        Matcher matcher = pattern.matcher(text);
        StringBuilder sb = new StringBuilder();
        while (matcher.find()) {
            matcher.appendReplacement(sb, Matcher.quoteReplacement(getMask(matcher.group())));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    // [AI-MARK]
    private String getMask(String original) {
        for (Map.Entry<String, String> entry : mapping.entrySet()) {
            if (entry.getValue().equals(original)) {
                return entry.getKey();
            }
        }
        String mask = "[[MASK_" + counter + "]]";
        mapping.put(mask, original);
        counter++;
        return mask;
    }

    private String getFileExtension(String fileName) {
        int dotIndex = fileName.lastIndexOf('.');
        if (dotIndex > 0 && dotIndex < fileName.length() - 1) {
            return fileName.substring(dotIndex);
        }
        return "";
    }
}