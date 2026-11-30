# SauceDemo Autotests

Проект автоматизации тестирования сайта SauceDemo, включающий UI- и API-тесты, а также встроенный веб-интерфейс для управления тестами, работы с логами, Git, Docker и генерацией дампов проекта.

## Стек
Java 21, Maven, Selenium WebDriver 4.30.0, TestNG 7.10.2, Page Object Model, Allure 2.29.1, Rest Assured 5.5.0. Сборка — Maven Surefire 3.2.5 с TestNG-сюитой testng.xml и aspectjweaver-agent для Allure.

## Реализованные авто-тесты
API
* API-тест API-001: Проверка доступности главной страницы SauceDemo через HTTP GET. Проверка кода ответа 200 и наличия текста Swag Labs. Разметка: @Epic, @Feature, @Story.
UI
* UI-тест TC-AUTH-001: Успешная авторизация пользователя standard_user. Проверка перехода на inventory.html, заголовка Products и отображения списка товаров. К тесту прилагается скриншот в отчете Allure (создается в @AfterMethod, в том числе при падении теста). Тест размечен аннотациями Allure: @Epic, @Feature, @Story, @Description.


## Веб-интерфейс (WebUi)
Проект имеет встроенный веб-сервер (порт 8080), который автоматически определяет среду запуска (Local или Docker) и выводит это в заголовке страницы. Доступные функции:
* Запуск выбранных тестов (LoginTest, ApiTest) с отображением лога в реальном времени.
* Кнопка "Копировать лог": перед копированием в буфер обмена выполняется обезличивание лога в целях безопасности (скрываются локальные пути, логины, пароли, IP и email).
* Кнопка "Очистить лог": сбрасывает текущий лог.
* Кнопка "->Git" (доступна только в Local): проверяет статус Git, формирует коммит-сообщение со списком измененных файлов и выполняет git add, commit, push.
* Кнопка "->Docker" (доступна только в Local): при необходимости запускает Docker Desktop, собирает Docker-образ и открывает окно cmd с командой для ручного запуска контейнера.
* Кнопка "->Dump" (доступна только в Local): запускает утилиту ProjectDumper.java и генерирует обезличенный дамп проекта в папку dump (project_dump.txt и project_dump_keys.txt).
* Просмотр отчета Allure: ссылка на сгенерированный отчет (активна после завершения прогона).

## Режимы работы браузера (headless)
* Local: тестирование проходит явно — браузер Chrome запускается с видимым окном, можно наблюдать выполнение тестов в реальном времени.
* Docker: браузер не запускается в видимом режиме — Chrome работает headless (без интерфейса), что обязательно для работы в контейнере без дисплея.

## Утилиты для работы с дампами проекта
* src/main/java/com/saucedemo/utils/ProjectDumper.java: генерирует обезличенный дамп проекта и сохраняет его в dump/project_dump.txt вместе со словарем оригинальных значений dump/project_dump_keys.txt. Выполняет обезличивание, заменяя критичные данные (пути, логины, пароли, URL, IP, email) на уникальные метки.
* dump/ProjectRestorer.java: Java-версия восстановления проекта. Читает dump/project_dump.txt и dump/project_dump_keys.txt и восстанавливает файлы проекта с обратной заменой меток на оригинальные данные.
* dump/restore_project.py и restore_project.py (корень): Python-версии восстановления проекта из дампа.

## Запуск локально
Для запуска тестов из консоли:
mvn clean test
mvn allure:report

## run_webui.bat
Для быстрого запуска веб-интерфейса на Windows предусмотрен скрипт run_webui.bat. Он работает по следующей схеме:
* Копирует себя во временную папку и запускается оттуда (защита от закрытия окна при перезаписи файлов).
* Если pom.xml отсутствует, восстанавливает проект из дампа: проверяет наличие dump/project_dump.txt и dump/project_dump_keys.txt и запускает java dump/ProjectRestorer.java.
* Переходит в директорию проекта и запускает java WebUi.java.

Запуск также можно выполнить вручную:
java WebUi.java

## Запуск в Docker
docker build -t saucedemo-autotests .
docker run --rm -p 8080:8080 saucedemo-autotests

Образ содержит JDK 21, Maven, Google Chrome и ChromeDriver. Headless-режим браузера включается переменной окружения HEADLESS=true (задана в Dockerfile), Selenium Manager работает в офлайн-режиме (SE_OFFLINE=true). Зависимости Maven и Allure предзагружаются на этапе сборки образа.

## CI/CD
Настроен GitHub Actions (.github/workflows/daily_run.yml).
Запуск происходит ежедневно в 06:00 МСК, а также доступен ручной запуск (workflow_dispatch).
Отчет публикуется на GitHub Pages: https://terebok.github.io/demo_JavaSelenium/
Уведомление о результате приходит в виде GitHub Issue с назначением исполнителя.
