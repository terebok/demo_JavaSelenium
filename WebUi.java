import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpExchange;
import java.net.InetSocketAddress;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.net.URLDecoder;
import java.nio.file.Files;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Встроенный веб-сервер для управления запуском автотестов,
 * просмотра логов, обезличивания данных, работы с Git, Docker и генерации дампов.
 *
 * Дополнительно предоставляет:
 *   GET /swagger      — HTML-страницу Swagger UI (swagger-ui-dist с CDN).
 *   GET /swagger.yaml — спецификацию OpenAPI из файла openapi.yaml в корне проекта.
 */
public class WebUi {

    // Флаг, показывающий, выполняется ли в данный момент какой-либо процесс.
    private static volatile boolean running = false;
    // Буфер для накопления текста логов, которые будут отображаться в браузере.
    private static final StringBuilder logBuffer = new StringBuilder();
    // Глобальная переменная для хранения абсолютного пути к корню проекта.
    private static String projectRootPath = "";

    public static void main(String[] args) throws Exception {
        // Определяем и сохраняем корневой путь проекта при старте приложения.
        projectRootPath = new File(".").getCanonicalPath();

        // Создаем HTTP-сервер на порту 8080.
        HttpServer server = HttpServer.create(new InetSocketAddress(8080), 0);

        // Регистрируем обработчики для различных эндпоинтов (URL-путей).
        server.createContext("/", WebUi::handleIndex); // Главная страница
        server.createContext("/run", WebUi::handleRun); // Запуск тестов
        server.createContext("/status", WebUi::handleStatus); // Текущий статус выполнения
        server.createContext("/logs", WebUi::handleLogs); // Получение сырого лога
        server.createContext("/logs-obfuscated", WebUi::handleLogsObfuscated); // Получение обезличенного лога
        server.createContext("/clear", WebUi::handleClear); // Очистка лога
        server.createContext("/git-push", WebUi::handleGit); // Выполнение Git-операций
        server.createContext("/docker-build", WebUi::handleDockerBuild); // Сборка и запуск Docker
        server.createContext("/dump", WebUi::handleDump); // Генерация дампа проекта
        server.createContext("/allure", WebUi::handleAllure); // Раздача файлов отчета Allure
        // Swagger: HTML-страница Swagger UI и спецификация OpenAPI (openapi.yaml в корне)
        server.createContext("/swagger", WebUi::handleSwagger);
        server.createContext("/swagger.yaml", WebUi::handleSwaggerYaml);

        // Запускаем сервер.
        server.start();
        System.out.println("WebUI: http://localhost:8080");
        // Блокируем основной поток, чтобы сервер работал бесконечно.
        Thread.currentThread().join();
    }

    /**
     * Проверяет, запущено ли приложение внутри Docker-контейнера.
     * @return true, если приложение в Docker, иначе false.
     */
    private static boolean isRunningInDocker() {
        if (new File("/.dockerenv").exists()) return true;
        if ("true".equalsIgnoreCase(System.getenv("DOCKER_CONTAINER"))) return true;
        try {
            File cgroup = new File("/proc/self/cgroup");
            if (cgroup.exists()) {
                String content = new String(Files.readAllBytes(cgroup.toPath()), StandardCharsets.UTF_8);
                if (content.contains("docker") || content.contains("kubepods")) return true;
            }
        } catch (Exception ignored) {}
        return false;
    }

    /**
     * Обезличивает текст лога, заменяя чувствительные данные на метки.
     *
     * Важно:
     *   - локальные пути, IP-адреса и email заменяются по шаблонам;
     *   - ссылки на GitHub не трогаются;
     *   - никакой привязки к номерам масок дампера ([[MASK_N]]) нет.
     *
     * [AI-MARK] Изменение внесено ассистентом по запросу пользователя:
     * удалены замены [[MASK_3]], [[MASK_4]], [[MASK_5]] на [[MASK]];
     * GitHub-ссылки не обезличиваются.
     * Ответственность за изменение: ассистент.
     */
    private static String obfuscateLog(String text) {
        if (text == null || text.isEmpty()) return text;

        // Заменяем корневой путь проекта на метку [[PROJECT_ROOT]]
        if (!projectRootPath.isEmpty()) {
            text = text.replace(projectRootPath, "[[PROJECT_ROOT]]");
            text = text.replace(projectRootPath.replace("\\", "/"), "[[PROJECT_ROOT]]");
            text = text.replace(projectRootPath.replace("/", "\\"), "[[PROJECT_ROOT]]");
        }

        // Локальные пути вида C:\... -> [[LOCAL_PATH]]
        text = Pattern.compile("[A-Za-z]:\\\\[^:*?\"<>|\\r\\n]+")
                .matcher(text)
                .replaceAll(Matcher.quoteReplacement("[[LOCAL_PATH]]"));

        // IPv4-адреса -> [[IP]]
        text = Pattern.compile("\\b\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}\\b")
                .matcher(text)
                .replaceAll(Matcher.quoteReplacement("[[IP]]"));

        // Email -> [[EMAIL]]
        text = Pattern.compile("[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}")
                .matcher(text)
                .replaceAll(Matcher.quoteReplacement("[[EMAIL]]"));

        return text;
    }

    /**
     * Обработчик главной страницы. Генерирует HTML и JavaScript интерфейс.
     */
    private static void handleIndex(HttpExchange ex) throws IOException {
        boolean inDocker = isRunningInDocker();
        String envStatus = inDocker ? " (Docker)" : " (Local)";

        // Кнопки Git, Docker и Dump добавляются в HTML только если запущено локально.
        String gitButtonHtml = !inDocker ? "<button type='button' id='gitBtn' disabled>->Git</button>" : "";
        String dockerButtonHtml = !inDocker ? "<button type='button' id='dockerBtn' disabled>->Docker</button>" : "";
        String dumpButtonHtml = !inDocker ? "<button type='button' id='dumpBtn' disabled>->Dump</button>" : "";

        String html = "<!DOCTYPE html><html><head><meta charset='UTF-8'><title>SauceDemo Tests" + envStatus + "</title>"
                + "<style>pre{background:#f4f4f4;padding:10px;height:400px;overflow:auto;}</style></head><body>"
                + "<h1>SauceDemo автотесты" + envStatus + "</h1>"
                // Ссылка на Swagger UI — интерактивная документация эндпоинтов WebUi
                + "<p><a href='/swagger' target='_blank' style='font-size:16px;'>Swagger UI (документация WebUI API)</a></p>"
                + "<div>"
                + "<label><input type='checkbox' name='t' value='LoginTest#testSuccessfulLogin'> LoginTest.testSuccessfulLogin</label><br>"
                + "<label><input type='checkbox' name='t' value='ApiTest#testMainPageAvailability'> ApiTest.testMainPageAvailability</label>"
                + "</div>"
                + "<div style='margin-top: 10px; display: flex; gap: 10px; align-items: center;'>"
                + "<button type='button' id='runBtn' disabled>Запустить выбранное</button>"
                + "<button type='button' id='clearBtn' disabled>Очистить лог</button>"
                + "<button type='button' id='copyBtn' disabled>Копировать лог</button>"
                + gitButtonHtml
                + dockerButtonHtml
                + dumpButtonHtml
                + "</div>"
                + "<p id='s'>Статус: ожидание</p>"
                + "<div id='reportLink' style='display:none; margin-top: 10px;'><a id='allureLink' href='/allure' target='_blank' style='font-size: 18px; font-weight: bold; pointer-events: none; opacity: 0.5;'>Открыть отчет Allure</a></div>"
                + "<pre id='log'></pre>"
                + "<script>"
                + "var isRunning = false;"
                + "var btn=document.getElementById('runBtn');"
                + "var copyBtn=document.getElementById('copyBtn');"
                + "var clearBtn=document.getElementById('clearBtn');"
                + "var gitBtn=document.getElementById('gitBtn');"
                + "var dockerBtn=document.getElementById('dockerBtn');"
                + "var dumpBtn=document.getElementById('dumpBtn');"
                + "var rLink=document.getElementById('reportLink');"
                + "document.querySelectorAll('input[name=t]').forEach(function(cb){cb.addEventListener('change',function(){var checked=document.querySelectorAll('input[name=t]:checked').length;btn.disabled=isRunning||(checked===0);});});"
                + "btn.onclick=function(){"
                + "var v=[...document.querySelectorAll('input[name=t]:checked')].map(x=>x.value);"
                + "if(!v.length){alert('Выберите хотя бы один тест');return;}"
                + "fetch('/run',{method:'POST',headers:{'Content-Type':'application/x-www-form-urlencoded'},body:'tests='+encodeURIComponent(v.join(','))});};"
                + "copyBtn.onclick=function(){"
                + "fetch('/logs-obfuscated').then(r=>r.text()).then(text => {"
                + "navigator.clipboard.writeText(text).then(function(){"
                + "var originalText = copyBtn.innerText;"
                + "copyBtn.innerText = 'Скопировано!';"
                + "setTimeout(function(){ copyBtn.innerText = originalText; }, 2000);"
                + "});"
                + "});};"
                + "clearBtn.onclick=function(){"
                + "fetch('/clear', {method: 'POST'}).then(function() {"
                + "document.getElementById('log').innerText = '';"
                + "});};"
                + "if(gitBtn){gitBtn.onclick=function(){fetch('/git-push', {method: 'POST'});};}"
                + "if(dockerBtn){dockerBtn.onclick=function(){fetch('/docker-build', {method: 'POST'});};}"
                + "if(dumpBtn){dumpBtn.onclick=function(){fetch('/dump', {method: 'POST'});};}"
                + "setInterval(function(){"
                + "fetch('/status').then(r=>r.text()).then(t=>{"
                + "document.getElementById('s').innerText='Статус: '+t;"
                + "isRunning = (t==='выполняется');"
                + "var checked = document.querySelectorAll('input[name=t]:checked').length;"
                + "btn.disabled = isRunning || (checked === 0);"
                + "if(t==='ожидание'){rLink.style.display='block';}else{rLink.style.display='none';}"
                + "});"
                + "fetch('/logs').then(r=>r.text()).then(t=>{"
                + "var l=document.getElementById('log');l.innerText=t;l.scrollTop=l.scrollHeight;"
                + "var hasLog = t.trim().length > 0;"
                + "clearBtn.disabled = isRunning || !hasLog;"
                + "copyBtn.disabled = isRunning || !hasLog;"
                + "if(gitBtn){gitBtn.disabled = isRunning;}"
                + "if(dockerBtn){dockerBtn.disabled = isRunning;}"
                + "if(dumpBtn){dumpBtn.disabled = isRunning;}"
                + "var allureLink = document.getElementById('allureLink');"
                + "if(!hasLog){allureLink.style.pointerEvents='none';allureLink.style.opacity='0.5';}else{allureLink.style.pointerEvents='auto';allureLink.style.opacity='1';}"
                + "});"
                + "},2000);"
                + "</script>"
                + "</body></html>";
        send(ex, 200, html);
    }

    /**
     * Обработчик запуска тестов.
     */
    private static void handleRun(HttpExchange ex) throws IOException {
        if (running) { send(ex, 200, "уже выполняется"); return; }

        String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        String tests = "";
        for (String pair : body.split("&")) {
            String[] kv = pair.split("=", 2);
            if (kv.length == 2 && kv[0].equals("tests")) {
                tests = URLDecoder.decode(kv[1], StandardCharsets.UTF_8);
            }
        }

        final String testParam = tests;

        // Валидация параметра тестов: разрешены только имена классов/методов TestNG
        // (буквы, цифры, точка, запятая, подчеркивание, #, * и пробел), чтобы исключить подмену аргументов mvn
        if (!testParam.matches("[A-Za-z0-9_,.*#\\s]*")) {
            send(ex, 400, "Недопустимый параметр тестов");
            return;
        }

        running = true;

        synchronized (logBuffer) {
            logBuffer.setLength(0);
        }

        new Thread(() -> {
            try {
                boolean isWindows = System.getProperty("os.name").toLowerCase().contains("win");

                ProcessBuilder testPb;
                if (testParam.isEmpty()) {
                    testPb = isWindows
                            ? new ProcessBuilder("cmd", "/c", "mvn", "clean", "test")
                            : new ProcessBuilder("mvn", "clean", "test");
                } else {
                    testPb = isWindows
                            ? new ProcessBuilder("cmd", "/c", "mvn", "clean", "test", "-Dtest=" + testParam)
                            : new ProcessBuilder("mvn", "clean", "test", "-Dtest=" + testParam);
                }
                testPb.directory(new File("."));
                testPb.redirectErrorStream(true);
                Process p = testPb.start();

                try (BufferedReader reader = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        synchronized (logBuffer) {
                            logBuffer.append(line).append("\n");
                        }
                        System.out.println(line);
                    }
                }
                p.waitFor();

                ProcessBuilder reportPb = isWindows
                        ? new ProcessBuilder("cmd", "/c", "mvn", "allure:report")
                        : new ProcessBuilder("mvn", "allure:report");
                reportPb.directory(new File("."));
                reportPb.redirectErrorStream(true);
                Process rp = reportPb.start();

                try (BufferedReader reader = new BufferedReader(new InputStreamReader(rp.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        synchronized (logBuffer) {
                            logBuffer.append(line).append("\n");
                        }
                        System.out.println(line);
                    }
                }
                rp.waitFor();

            } catch (Exception e) {
                e.printStackTrace();
            } finally {
                running = false;
            }
        }).start();
        send(ex, 200, "запущено");
    }

    /**
     * Обработчик Git-операций.
     */
    private static void handleGit(HttpExchange ex) throws IOException {
        if (running) { send(ex, 200, "уже выполняется"); return; }
        running = true;
        synchronized (logBuffer) {
            logBuffer.setLength(0);
        }

        new Thread(() -> {
            try {
                boolean isWindows = System.getProperty("os.name").toLowerCase().contains("win");

                ProcessBuilder pbStatus = isWindows
                        ? new ProcessBuilder("cmd", "/c", "git", "status", "--porcelain")
                        : new ProcessBuilder("git", "status", "--porcelain");
                pbStatus.directory(new File("."));
                pbStatus.redirectErrorStream(true);
                Process pStatus = pbStatus.start();

                StringBuilder statusOut = new StringBuilder();
                try (BufferedReader r = new BufferedReader(new InputStreamReader(pStatus.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = r.readLine()) != null) {
                        statusOut.append(line).append("\n");
                    }
                }
                pStatus.waitFor();

                String statusText = statusOut.toString().trim();
                if (statusText.isEmpty()) {
                    synchronized (logBuffer) {
                        logBuffer.append("Нет изменений для коммита.\n");
                    }
                    return;
                }

                StringBuilder commitMsg = new StringBuilder("Auto-commit:");
                String[] lines = statusText.split("\n");
                for (String line : lines) {
                    if (line.length() > 3) {
                        String statusCode = line.substring(0, 2).trim();
                        String fileName = line.substring(3).trim();
                        String action = "изменен";
                        if (statusCode.equals("??") || statusCode.equals("A")) action = "добавлен";
                        else if (statusCode.equals("D")) action = "удален";
                        commitMsg.append("\n- ").append(action).append(": ").append(fileName);
                    }
                }

                synchronized (logBuffer) {
                    logBuffer.append("Найдены изменения:\n").append(statusText).append("\n");
                }

                runGitCommand(isWindows, "add", ".");
                runGitCommand(isWindows, "commit", "-m", commitMsg.toString());
                runGitCommand(isWindows, "push");

                synchronized (logBuffer) {
                    logBuffer.append("Git операции успешно завершены.\n");
                }

            } catch (Exception e) {
                synchronized (logBuffer) {
                    logBuffer.append("Ошибка Git: ").append(e.getMessage()).append("\n");
                }
                e.printStackTrace();
            } finally {
                running = false;
            }
        }).start();
        send(ex, 200, "запущено");
    }

    /**
     * Обработчик генерации дампа проекта с помощью ProjectDumper.java.
     */
    private static void handleDump(HttpExchange ex) throws IOException {
        if (running) { send(ex, 200, "уже выполняется"); return; }
        running = true;
        synchronized (logBuffer) {
            logBuffer.setLength(0);
        }

        new Thread(() -> {
            try {
                boolean isWindows = System.getProperty("os.name").toLowerCase().contains("win");

                // Запускаем Java-файл ProjectDumper напрямую (поддерживается в Java 11+)
                ProcessBuilder dumpPb = isWindows
                        ? new ProcessBuilder("cmd", "/c", "java", "-Dfile.encoding=UTF-8", "-Dsun.stdout.encoding=UTF-8", "-Dstdout.encoding=UTF-8", "src/main/java/com/saucedemo/utils/ProjectDumper.java")
                        : new ProcessBuilder("java", "-Dfile.encoding=UTF-8", "-Dsun.stdout.encoding=UTF-8", "-Dstdout.encoding=UTF-8", "src/main/java/com/saucedemo/utils/ProjectDumper.java");

                dumpPb.directory(new File("."));
                dumpPb.redirectErrorStream(true);
                Process p = dumpPb.start();

                // Читаем вывод процесса построчно и добавляем в буфер лога.
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        synchronized (logBuffer) {
                            logBuffer.append(line).append("\n");
                        }
                        System.out.println(line);
                    }
                }
                p.waitFor();

                synchronized (logBuffer) {
                    logBuffer.append("Генерация дампа завершена.\n");
                }

            } catch (Exception e) {
                synchronized (logBuffer) {
                    logBuffer.append("Ошибка при генерации дампа: ").append(e.getMessage()).append("\n");
                }
                e.printStackTrace();
            } finally {
                running = false;
            }
        }).start();
        send(ex, 200, "запущено");
    }

    /**
     * Обработчик сборки и запуска Docker-контейнера.
     */
    private static void handleDockerBuild(HttpExchange ex) throws IOException {
        if (running) { send(ex, 200, "уже выполняется"); return; }
        running = true;
        synchronized (logBuffer) {
            logBuffer.setLength(0);
        }

        new Thread(() -> {
            try {
                boolean isWindows = System.getProperty("os.name").toLowerCase().contains("win");
                if (!isWindows) {
                    synchronized (logBuffer) {
                        logBuffer.append("Автоматическая сборка и запуск через интерфейс реализованы только для Windows.\n");
                    }
                    return;
                }
                // 1. Проверка и запуск Docker Desktop
                synchronized (logBuffer) {
                    logBuffer.append("Проверка запущен ли Docker...\n");
                }
                if (!isDockerRunning(isWindows)) {
                    synchronized (logBuffer) {
                        logBuffer.append("Docker не запущен. Попытка запустить Docker Desktop...\n");
                    }


                    String programFiles = System.getenv("ProgramFiles");
                    if (programFiles == null) {
                        programFiles = "C:\\Program Files";
                    }
                    String dockerDesktop = programFiles + "\\Docker\\Docker\\Docker Desktop.exe";

                    if (!new File(dockerDesktop).isFile()) {
                        synchronized (logBuffer) {
                            logBuffer.append("Docker Desktop.exe не найден. Запустите Docker вручную.\n");
                        }
                        return;
                    }
                    ProcessBuilder pbStart = new ProcessBuilder("cmd", "/c", "start", "\"\"", dockerDesktop);
                    pbStart.start();



                    synchronized (logBuffer) {
                        logBuffer.append("Ожидание запуска Docker (до 60 секунд)...\n");
                    }
                    int waitCount = 0;
                    while (!isDockerRunning(isWindows) && waitCount < 30) {
                        Thread.sleep(2000);
                        waitCount++;
                    }
                }

                if (!isDockerRunning(isWindows)) {
                    synchronized (logBuffer) {
                        logBuffer.append("Ошибка: Docker так и не запустился.\n");
                    }
                    return;
                }
                synchronized (logBuffer) {
                    logBuffer.append("Docker запущен. Сборка образа...\n");
                }

                // 2. Сборка образа
                ProcessBuilder buildPb = new ProcessBuilder("cmd", "/c", "docker", "build", "-t", "saucedemo-autotests", ".");
                buildPb.directory(new File("."));
                buildPb.redirectErrorStream(true);
                Process p = buildPb.start();
                try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = r.readLine()) != null) {
                        synchronized (logBuffer) {
                            logBuffer.append(line).append("\n");
                        }
                    }
                }
                p.waitFor();
                synchronized (logBuffer) {
                    logBuffer.append("Сборка завершена.\n");
                }

                // 3. Открытие cmd с прописанной командой (без автоматического запуска)
                synchronized (logBuffer) {
                    logBuffer.append("Открытие окна cmd с командой запуска контейнера...\n");
                }
                ProcessBuilder runPb = new ProcessBuilder("cmd", "/c", "start", "cmd.exe", "/k", "echo docker run --rm -p 8080:8080 saucedemo-autotests");
                runPb.start();

                synchronized (logBuffer) {
                    logBuffer.append("Готово. Команда запуска выведена в открывшемся окне.\n");
                }

            } catch (Exception e) {
                synchronized (logBuffer) {
                    logBuffer.append("Ошибка Docker: ").append(e.getMessage()).append("\n");
                }
                e.printStackTrace();
            } finally {
                running = false;
            }
        }).start();
        send(ex, 200, "запущено");
    }

    /**
     * Вспомогательный метод для проверки, запущен ли Docker.
     */
    private static boolean isDockerRunning(boolean isWindows) {
        try {
            ProcessBuilder pb = isWindows ? new ProcessBuilder("cmd", "/c", "docker", "info") : new ProcessBuilder("docker", "info");
            pb.redirectErrorStream(true);
            Process p = pb.start();
            p.waitFor();
            return p.exitValue() == 0;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Вспомогательный метод для запуска команды Git.
     */
    private static void runGitCommand(boolean isWindows, String... args) throws Exception {
        String[] cmd = new String[args.length + (isWindows ? 3 : 1)];
        if (isWindows) {
            cmd[0] = "cmd"; cmd[1] = "/c"; cmd[2] = "git";
            System.arraycopy(args, 0, cmd, 3, args.length);
        } else {
            cmd[0] = "git";
            System.arraycopy(args, 0, cmd, 1, args.length);
        }

        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.directory(new File("."));
        pb.redirectErrorStream(true);
        Process p = pb.start();

        synchronized (logBuffer) {
            logBuffer.append("> git ").append(String.join(" ", args)).append("\n");
        }

        try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) {
                synchronized (logBuffer) {
                    logBuffer.append(line).append("\n");
                }
            }
        }
        p.waitFor();
    }

    /**
     * Отдает текущий статус.
     */
    private static void handleStatus(HttpExchange ex) throws IOException {
        send(ex, 200, running ? "выполняется" : "ожидание");
    }

    /**
     * Отдает сырой лог.
     */
    private static void handleLogs(HttpExchange ex) throws IOException {
        String currentLogs;
        synchronized (logBuffer) {
            currentLogs = logBuffer.toString();
        }
        send(ex, 200, currentLogs);
    }

    /**
     * Отдает обезличенный лог.
     */
    private static void handleLogsObfuscated(HttpExchange ex) throws IOException {
        String currentLogs;
        synchronized (logBuffer) {
            currentLogs = logBuffer.toString();
        }
        String obfuscated = obfuscateLog(currentLogs);
        send(ex, 200, obfuscated);
    }

    /**
     * Очищает буфер логов.
     */
    private static void handleClear(HttpExchange ex) throws IOException {
        synchronized (logBuffer) {
            logBuffer.setLength(0);
        }
        send(ex, 200, "очищено");
    }

    /**
     * Раздает статические файлы отчета Allure.
     */
    private static void handleAllure(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();

        // Если запрашивают корень отчета, подставляем index.html
        String rel = path.substring("/allure".length());
        if (rel.startsWith("/")) rel = rel.substring(1);
        if (rel.isEmpty() || rel.endsWith("/")) {
            rel += "index.html";
        }

        File baseDir = new File("target/site/allure-maven-plugin").getCanonicalFile();
        File file = new File(baseDir, rel);

        // Защита от path traversal: файл должен находиться внутри каталога отчета
        if (!file.getCanonicalPath().startsWith(baseDir.getCanonicalPath() + File.separator)
                || !file.exists() || file.isDirectory()) {
            send(ex, 404, "Not found");
            return;
        }

        // Исправлено: определяем MIME-тип по имени реального файла, а не по исходному URL
        String fileName = file.getName();
        String mime = "text/plain";
        if (fileName.endsWith(".html")) mime = "text/html";
        else if (fileName.endsWith(".js")) mime = "application/javascript";
        else if (fileName.endsWith(".css")) mime = "text/css";
        else if (fileName.endsWith(".png")) mime = "image/png";
        else if (fileName.endsWith(".svg")) mime = "image/svg+xml";
        else if (fileName.endsWith(".woff2")) mime = "font/woff2";
        else if (fileName.endsWith(".woff")) mime = "font/woff";
        else if (fileName.endsWith(".ttf")) mime = "font/ttf";
        else if (fileName.endsWith(".json")) mime = "application/json";

        byte[] bytes = Files.readAllBytes(file.toPath());
        ex.getResponseHeaders().add("Content-Type", mime);
        ex.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = ex.getResponseBody()) { os.write(bytes); }
    }

    /**
     * Обработчик Swagger UI: отдаёт HTML-страницу, которая загружает swagger-ui-dist
     * с CDN (unpkg.com) и открывает спецификацию /swagger.yaml.
     * Для отображения требуется доступ в интернет.
     */
    private static void handleSwagger(HttpExchange ex) throws IOException {
        String html = "<!DOCTYPE html>"
                + "<html><head><meta charset='UTF-8'>"
                + "<title>SauceDemo WebUI — Swagger UI</title>"
                + "<link rel='stylesheet' href='https://unpkg.com/swagger-ui-dist@5/swagger-ui.css'>"
                + "</head><body>"
                + "<div id='swagger-ui'></div>"
                + "<script src='https://unpkg.com/swagger-ui-dist@5/swagger-ui-bundle.js'></script>"
                + "<script>"
                + "window.onload = function () {"
                + "  SwaggerUIBundle({"
                + "    url: '/swagger.yaml',"
                + "    dom_id: '#swagger-ui',"
                + "    deepLinking: true,"
                + "    defaultModelsExpandDepth: -1"
                + "  });"
                + "};"
                + "</script>"
                + "</body></html>";
        send(ex, 200, html);
    }

    /**
     * Обработчик спецификации OpenAPI: отдаёт содержимое файла openapi.yaml
     * из корня проекта с Content-Type application/yaml.
     * Content-Type выставляется напрямую (без send()), чтобы не получить дубль.
     */
    private static void handleSwaggerYaml(HttpExchange ex) throws IOException {
        File specFile = new File("openapi.yaml");
        if (!specFile.isFile()) {
            send(ex, 404, "openapi.yaml not found");
            return;
        }
        byte[] bytes = Files.readAllBytes(specFile.toPath());
        ex.getResponseHeaders().add("Content-Type", "application/yaml; charset=UTF-8");
        ex.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = ex.getResponseBody()) { os.write(bytes); }
    }

    /**
     * Вспомогательный метод для отправки HTTP-ответа.
     */
    private static void send(HttpExchange ex, int code, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().add("Content-Type", "text/html; charset=UTF-8");
        ex.sendResponseHeaders(code, bytes.length);
        try (OutputStream os = ex.getResponseBody()) { os.write(bytes); }
    }
}