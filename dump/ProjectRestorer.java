import java.io.BufferedReader;
import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 100% аналог restore_project.py на Java.
 * Восстанавливает проект из обезличенного дампа, используя словарь меток.
 */
public class ProjectRestorer {

    private static final Path DUMP_DIR = Paths.get("dump").toAbsolutePath().normalize();
    private static final Path TARGET_DIR = Paths.get(".").toAbsolutePath().normalize();

    private static final Path DUMP_FILE = DUMP_DIR.resolve("project_dump.txt");
    private static final Path KEYS_FILE = DUMP_DIR.resolve("project_dump_keys.txt");

    private static final String FILE_HEADER = "### ФАЙЛ:";
    private static final String CONTENT_HEADER = "## СОДЕРЖИМОЕ ФАЙЛОВ";

    static class ParsedFile {
        String pathStr;
        String marker;
        String content;

        public ParsedFile(String pathStr, String marker, String content) {
            this.pathStr = pathStr;
            this.marker = marker;
            this.content = content;
        }
    }

    public static void main(String[] args) {
        try {
            if (!Files.isRegularFile(DUMP_FILE)) {
                System.err.println("Дамп не найден: " + DUMP_FILE);
                System.exit(1);
            }

            Map<String, String> mapping = loadMapping(KEYS_FILE);
            String text = Files.readString(DUMP_FILE, StandardCharsets.UTF_8);

            List<ParsedFile> files = parseDump(text);

            Files.createDirectories(TARGET_DIR);

            int created = 0;
            int skipped = 0;
            int errors = 0;

            for (ParsedFile file : files) {
                if (file.marker != null && !file.marker.isEmpty()) {
                    System.out.println("[SKIP] " + file.pathStr + "  (" + file.marker + ")");
                    skipped++;
                    continue;
                }

                String realRelPath = replaceMasks(file.pathStr, mapping);
                String realContent = replaceMasks(file.content, mapping);

                try {
                    Path dst = safeTarget(TARGET_DIR, realRelPath);
                    if (dst.getParent() != null) {
                        Files.createDirectories(dst.getParent());
                    }
                    Files.writeString(dst, realContent, StandardCharsets.UTF_8);
                    System.out.println("[OK  ] " + realRelPath);
                    created++;
                } catch (Exception e) {
                    System.out.println("[ERR ] " + e.getMessage());
                    errors++;
                }
            }

            System.out.println("============================================================");
            System.out.println("Создано файлов: " + created);
            System.out.println("Пропущено:      " + skipped);
            System.out.println("Ошибок:         " + errors);

        } catch (Exception e) {
            System.err.println("Критическая ошибка: " + e.getMessage());
            System.exit(1);
        }
    }

    private static Map<String, String> loadMapping(Path keysFile) throws IOException {
        Map<String, String> mapping = new HashMap<>();
        if (!Files.isRegularFile(keysFile)) {
            System.out.println("Внимание: Файл ключей " + keysFile + " не найден. Метки не будут заменены.");
            return mapping;
        }

        List<String> lines = Files.readAllLines(keysFile, StandardCharsets.UTF_8);
        for (String line : lines) {
            line = line.trim();
            if (line.isEmpty() || line.startsWith("#") || line.startsWith("=")) {
                continue;
            }
            int eqIdx = line.indexOf('=');
            if (eqIdx != -1) {
                String mask = line.substring(0, eqIdx).trim();
                String original = line.substring(eqIdx + 1).trim();
                mapping.put(mask, original);
            }
        }
        return mapping;
    }

    private static String replaceMasks(String text, Map<String, String> mapping) {
        if (text == null || text.isEmpty() || mapping.isEmpty()) {
            return text;
        }
        for (Map.Entry<String, String> entry : mapping.entrySet()) {
            text = text.replace(entry.getKey(), entry.getValue());
        }
        return text;
    }

    private static List<ParsedFile> parseDump(String text) throws IOException {
        BufferedReader reader = new BufferedReader(new StringReader(text));
        List<String> lines = new ArrayList<>();
        String line;
        while ((line = reader.readLine()) != null) {
            lines.add(line);
        }

        int start = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).trim().equals(CONTENT_HEADER)) {
                start = i;
                break;
            }
        }
        if (start == -1) {
            throw new RuntimeException("В дампе не найден раздел '## СОДЕРЖИМОЕ ФАЙЛОВ'");
        }

        List<ParsedFile> files = new ArrayList<>();
        int i = start + 1;

        while (i < lines.size()) {
            String curLine = lines.get(i);
            if (!curLine.startsWith(FILE_HEADER)) {
                i++;
                continue;
            }

            String rawTitle = curLine.substring(FILE_HEADER.length()).trim();
            String pathStr = rawTitle;
            String marker = null;

            Matcher m = Pattern.compile("^(.*?)\\s*\\[(.*?)\\]\\s*$").matcher(rawTitle);
            if (m.find()) {
                pathStr = m.group(1).trim();
                marker = m.group(2).trim();
            }

            i++;
            if (i < lines.size() && lines.get(i).trim().startsWith("```")) {
                i++;
            }

            StringBuilder contentSb = new StringBuilder();
            boolean firstLine = true;

            while (i < lines.size()) {
                String cur = lines.get(i);
                if (cur.trim().equals("```")) {
                    int k = i + 1;
                    while (k < lines.size() && lines.get(k).trim().isEmpty()) {
                        k++;
                    }
                    if (k >= lines.size() || lines.get(k).startsWith(FILE_HEADER) || lines.get(k).startsWith("=")) {
                        i++;
                        while (i < lines.size() && lines.get(i).trim().isEmpty()) {
                            i++;
                        }
                        break;
                    }
                }
                if (!firstLine) {
                    contentSb.append("\n");
                }
                contentSb.append(cur);
                firstLine = false;
                i++;
            }

            files.add(new ParsedFile(pathStr, marker, contentSb.toString()));
        }

        return files;
    }

    private static Path safeTarget(Path targetDir, String relPath) {
        String normPath = relPath.replace("\\", "/").replaceFirst("^/+", "");

        if (normPath.matches("^[A-Za-z]:.*")) {
            throw new IllegalArgumentException("Абсолютный путь запрещён: " + relPath);
        }

        Path rel = Paths.get(normPath);
        for (Path part : rel) {
            if (part.toString().equals("..")) {
                throw new IllegalArgumentException("Выход за пределы каталога запрещён: " + relPath);
            }
        }

        Path dst = targetDir.resolve(rel).normalize().toAbsolutePath();
        Path absTarget = targetDir.normalize().toAbsolutePath();

        if (!dst.startsWith(absTarget)) {
            throw new IllegalArgumentException("Путь вне целевого каталога: " + relPath);
        }

        return dst;
    }
}