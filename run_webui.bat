@echo off
:: Если скрипт запущен без параметров, копируем его во временную папку и запускаем оттуда.
:: Это защищает от внезапного закрытия окна, так как ProjectRestorer может перезаписать текущий bat-файл.
if "%~1"=="" (
    copy "%~f0" "%TEMP%\run_webui_tmp.bat" >nul
    call "%TEMP%\run_webui_tmp.bat" "%~dp0"
    del "%TEMP%\run_webui_tmp.bat"
    exit /b
)

:: Переходим в каталог проекта
cd /d "%~1"

:: Если pom.xml существует, значит проект уже развернут, переходим к запуску
if exist "pom.xml" goto start_app

:: Проверяем наличие файлов дампа
if not exist "dump\project_dump.txt" goto no_dump
if not exist "dump\project_dump_keys.txt" goto no_keys

echo Восстановление проекта из дампа...
:: Запуск Python-скрипта (закомментирован)
:: python dump\restore_project.py

:: Запуск Java-аналога из папки dump
java dump\ProjectRestorer.java
if errorlevel 1 goto restore_error

:: Небольшая пауза для синхронизации файловой системы
timeout /t 1 >nul
goto start_app

:no_dump
echo Файлы дампа не найдены в папке dump!
pause
exit /b

:no_keys
echo Файл ключей не найден в папке dump!
pause
exit /b

:restore_error
echo Ошибка при восстановлении проекта!
pause
exit /b

:start_app
echo Запуск WebUI...
java WebUi.java
pause