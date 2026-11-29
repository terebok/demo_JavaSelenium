package com.saucedemo.tests;

import com.saucedemo.pages.LoginPage;
import com.saucedemo.utils.DriverFactory;
// Добавлено: импорт класса Allure для прикрепления файлов
import io.qameta.allure.Allure;
// Добавлено: импорт OutputType для получения скриншота в виде байтов
import org.openqa.selenium.OutputType;
// Добавлено: импорт интерфейса TakesScreenshot для создания скриншотов
import org.openqa.selenium.TakesScreenshot;
import org.openqa.selenium.WebDriver;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;

// Добавлено: импорт ByteArrayInputStream для передачи скриншота в Allure
import java.io.ByteArrayInputStream;
// Добавлено: импорты для чтения testdata.properties
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

// Добавлено: базовый класс для всех тестов — общая инициализация драйвера, загрузка testdata.properties и скриншоты в Allure
public class BaseTest {

    // Добавлено: защищенные поля, доступные наследникам
    protected WebDriver driver;
    protected LoginPage loginPage;
    // Добавлено: свойства из testdata.properties
    protected Properties props;

    // Добавлено: метод инициализации перед каждым тестом
    @BeforeMethod
    public void setUp() {
        // Добавлено: загрузка данных теста из testdata.properties
        props = new Properties();
        try (InputStream input = new FileInputStream("src/test/resources/testdata.properties")) {
            props.load(input);
        } catch (IOException e) {
            e.printStackTrace();
        }
        driver = DriverFactory.createDriver();
        loginPage = new LoginPage(driver);
    }

    // Добавлено: метод завершения после каждого теста — скриншот делается даже при падении теста
    @AfterMethod(alwaysRun = true)
    public void tearDown() {
        // Добавлено: блок try-catch для безопасного создания скриншота
        try {
            // Добавлено: проверка, поддерживает ли драйвер создание скриншотов
            if (driver instanceof TakesScreenshot) {
                // Добавлено: получение скриншота в виде массива байт
                byte[] screenshot = ((TakesScreenshot) driver).getScreenshotAs(OutputType.BYTES);
                // Добавлено: прикрепление скриншота к отчету Allure с именем "Скриншот"
                Allure.addAttachment("Скриншот", "image/png", new ByteArrayInputStream(screenshot), ".png");
            }
        } catch (Exception e) {
            // Добавлено: вывод ошибки в консоль, если скриншот не удался
            e.printStackTrace();
        }
        // Добавлено: закрытие драйвера
        DriverFactory.quitDriver(driver);
    }
}
