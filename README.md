# SauceDemo Autotests

Проект автоматизации тестирования сайта SauceDemo, включающий UI- и API-тесты, а также встроенный веб-интерфейс для управления тестами, работы с логами, Git, Docker и генерацией дампов проекта.

## Стек
Java 21, Maven, Selenium WebDriver 4.30.0, TestNG 7.10.2, Page Object Model, Allure 2.29.1, Rest Assured 5.5.0. Сборка — Maven Surefire 3.2.5 с TestNG-сюитой testng.xml и aspectjweaver-agent для Allure.

## Реализованные авто-тесты

API
* API-тест API-001: Проверка доступности главной страницы SauceDemo через HTTP GET с использованием библиотеки Rest Assured. Проверка кода ответа 200 и наличия текста Swag Labs. Разметка: @Epic, @Feature, @Story.

UI
* UI-тест TC-AUTH-001: Успешная авторизация пользователя [[MASK_4]]. Проверка перехода на inventory.html, заголовка Products и отображения списка товаров. Разметка: @Epic, @Feature, @Story, @Description.

## Скриншоты шагов в отчёте Allure
В UI-тестах после каждого значимого действия в отчёт Allure прикрепляется скриншот экрана.

Реализация в BaseTest:
* attachScreenshot(String stepName) — скриншот текущего состояния браузера под указанным именем.
* attachScreenshotWithHighlight(By locator, String stepName) — подсвечивает элемент через JavaScript (рамка и фон), делает скриншот, затем снимает подсветку. При ошибке подсветки скриншот всё равно прикрепляется.
* @AfterMethod (alwaysRun=true) прикрепляет финальный скриншот «Скриншот после теста» — в том числе при падении.

Шаги LoginTest.testSuccessfulLogin:
* 01 — Открыта страница логина
* 02 — Введён логин (подсвечено поле user-name)
* 03 — Введён пароль (подсвечено поле password)
* 04 — Кнопка Login подсвечена
* 04a — Открыта страница инвентаря
* 05 — Проверен URL inventory
* 06 — Проверен заголовок Products (подсвечен .title)
* 07 — Список товаров отображён (подсвечен .inventory_list)

Локаторы для подсветки вынесены в публичные константы Page Object:
* LoginPage: USERNAME_FIELD, PASSWORD_FIELD, LOGIN_BUTTON, ERROR_MESSAGE
* InventoryPage: PAGE_TITLE, INVENTORY_LIST

## Веб-интерфейс (WebUi)
Встроенный веб-сервер (порт 8080), автоматически определяет среду запуска (Local или Docker) и выводит это в заголовке страницы. Функции:
* Запуск выбранных тестов (LoginTest, ApiTest) с логом в реальном времени.
* Кнопка "Копировать лог": перед копированием выполняется обезличивание лога (скрываются локальные пути, логины, пароли, IP и email).
* Кнопка "Очистить лог": сбрасывает текущий лог.
* Кнопка "->Git" (только Local): проверяет статус Git, формирует коммит-сообщение со списком изменённых файлов, выполняет git add, commit, push.
* Кнопка "->Docker" (только Local): при необходимости запускает Docker Desktop, собирает образ и открывает окно cmd с командой ручного запуска контейнера.
* Кнопка "->Dump" (только Local): запускает ProjectDumper.java и генерирует обезличенный дамп проекта в папку dump (project_dump.txt и project_dump_keys.txt).
* Ссылка на отчёт Allure (активна после завершения прогона).
* Ссылка «Swagger UI (документация WebUI API)» на главной странице.

## Swagger / OpenAPI
Спецификация OpenAPI 3.0 в файле `openapi.yaml` в корне проекта описывает все эндпоинты веб-сервера WebUi.

URL:
* http://localhost:8080/swagger — Swagger UI (HTML-страница).
* http://localhost:8080/swagger.yaml — спецификация OpenAPI (YAML, Content-Type application/yaml; charset=UTF-8).

Swagger UI загружает swagger-ui-dist с CDN (unpkg.com), поэтому для отображения нужен доступ в интернет. Сама спецификация `/swagger.yaml` отдаётся локально и доступна без интернета. При отсутствии `openapi.yaml` возвращается 404.

Описанные эндпоинты: `/`, `/run`, `/status`, `/logs`, `/logs-obfuscated`, `/clear`, `/git-push`, `/docker-build`, `/dump`, `/allure`, `/swagger`, `/swagger.yaml` — методы, параметры и примеры ответов.

Файл `openapi.yaml` включается в Docker-образ (см. `dockerfile`), поэтому Swagger доступен и в контейнере.

## Режимы работы браузера (headless)
* Local: браузер Chrome запускается с видимым окном.
* Docker: Chrome работает headless (переменная HEADLESS=true), Selenium Manager в офлайн-режиме (SE_OFFLINE=true). Зависимости Maven и Allure предзагружаются на этапе сборки образа.

## Утилиты для работы с дампами проекта
* src/main/java/com/saucedemo/utils/ProjectDumper.java: генерирует обезличенный дамп в dump/project_dump.txt и словарь оригиналов в dump/project_dump_keys.txt. Заменяет критичные данные (пути, логины, пароли, URL, IP, email) на метки.
* dump/ProjectRestorer.java: Java-версия восстановления проекта из дампа с обратной заменой меток.
* dump/restore_project.py и restore_project.py (корень): Python-версии восстановления из дампа.

## Запуск локально
Для запуска тестов из консоли:
mvn clean test
mvn allure:report

## run_webui.bat
Для быстрого запуска веб-интерфейса на Windows предусмотрен скрипт run_webui.bat:
* Копирует себя во временную папку и запускается оттуда (защита от закрытия окна при перезаписи файлов).
* Если pom.xml отсутствует, восстанавливает проект из дампа: проверяет наличие dump/project_dump.txt и dump/project_dump_keys.txt и запускает java dump/ProjectRestorer.java.
* Переходит в директорию проекта и запускает java WebUi.java.

Запуск также можно выполнить вручную:
java WebUi.java

## Запуск в Docker
docker build -t saucedemo-autotests .
docker run --rm -p 8080:8080 saucedemo-autotests

Образ содержит JDK 21, Maven, Google Chrome и ChromeDriver.

## CI/CD
Настроен GitHub Actions (.github/workflows/daily_run.yml).
Запуск ежедневно в 06:00 МСК и вручную (workflow_dispatch).
Отчет публикуется на GitHub Pages: https://github.com/[[MASK_3]]/[[MASK_4]]
Уведомление о результате приходит в виде GitHub Issue с назначением исполнителя.