@echo off
:: Если скрипт запущен без параметров, копируем его во временную папку и запускаем оттуда.
:: Это защищает от внезапного закрытия окна, так как ProjectRestorer может перезаписать текущий bat-файл.
if "%~1"=="" (
    copy "%~f0" "%TEMP%\run_webui_tmp.bat" >nul
    call "%TEMP%\run_webui_tmp.bat" "%~dp0"
    del "%TEMP%\run_webui_tmp.bat"
    exit /b
)

:: Переходим в каталог проекта, переданный первым аргументом.
cd /d "%~1"

:: Если pom.xml существует, значит проект уже развернут, переходим к запуску.
if exist "pom.xml" goto start_app

:: Проверяем наличие файла дампа проекта.
if not exist "dump\project_dump.txt" goto no_dump

:: Проверяем наличие файла ключей для расшифровки дампа.
if not exist "dump\project_dump_keys.txt" goto no_keys

:: Выводим сообщение о начале процесса восстановления.
echo Restoring project from dump...
:: Запуск Python-скрипта (закомментирован, так как используется Java-аналог).
:: python dump\restore_project.py

:: Запуск Java-аналога для восстановления проекта из папки dump.
java -Dfile.encoding=UTF-8 -Dsun.stdout.encoding=UTF-8 -Dstdout.encoding=UTF-8 dump\ProjectRestorer.java

:: Если при выполнении Java-кода произошла ошибка, переходим на метку ошибки.
if errorlevel 1 goto restore_error

:: Небольшая пауза для синхронизации файловой системы после записи файлов.
timeout /t 1 >nul
:: Переходим к запуску приложения.
goto start_app

:: Метка: обработка ситуации, когда не найден файл дампа.
:no_dump
echo Dump files not found in dump folder!
pause
exit /b

:: Метка: обработка ситуации, когда не найден файл ключей.
:no_keys
echo Keys file not found in dump folder!
pause
exit /b

:: Метка: обработка ошибки при восстановлении проекта.
:restore_error
echo Restore failed!
pause
exit /b

:: Метка: запуск веб-интерфейса.
:start_app
chcp 65001 >nul
echo Starting WebUI...
java -Dfile.encoding=UTF-8 -Dsun.stdout.encoding=UTF-8 -Dstdout.encoding=UTF-8 WebUi.java
pause
