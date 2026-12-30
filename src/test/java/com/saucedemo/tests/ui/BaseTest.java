package com.saucedemo.tests.ui;

import com.saucedemo.pages.LoginPage;
import com.saucedemo.utils.DriverFactory;
import io.qameta.allure.Allure;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.TakesScreenshot;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;

import java.io.ByteArrayInputStream;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

public class BaseTest {

    protected WebDriver driver;
    protected LoginPage loginPage;
    protected Properties props;

    @BeforeMethod
    public void setUp() {
        props = new Properties();
        try (InputStream input = new FileInputStream("src/test/resources/testdata.properties")) {
            props.load(input);
        } catch (IOException e) {
            // Без файла конфигурации тест не имеет смысла: падаем сразу, а не на NPE в getProperty
            throw new RuntimeException("Не удалось загрузить src/test/resources/testdata.properties", e);
        }
        driver = DriverFactory.createDriver();
        loginPage = new LoginPage(driver);
    }

    /**
     * Делает скриншот текущего состояния браузера и прикрепляет его к Allure-отчёту
     * под указанным именем.
     */
    protected void attachScreenshot(String stepName) {
        try {
            if (driver instanceof TakesScreenshot) {
                byte[] screenshot = ((TakesScreenshot) driver).getScreenshotAs(OutputType.BYTES);
                Allure.addAttachment(stepName, "image/png", new ByteArrayInputStream(screenshot), ".png");
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    /**
     * Подсвечивает элемент с помощью JavaScript, делает скриншот и снимает подсветку.
     * Используется, чтобы в отчёте Allure было видно, с каким элементом
     * выполняется действие на текущем шаге.
     *
     * @param locator  локатор элемента, который нужно подсветить
     * @param stepName имя вложения в отчёте
     */
    protected void attachScreenshotWithHighlight(By locator, String stepName) {
        WebElement element = null;
        try {
            element = driver.findElement(locator);
            // Рисуем вокруг элемента яркую рамку и слегка затемняем фон
            ((JavascriptExecutor) driver).executeScript(
                    "arguments[0].style.outline='3px solid red';"
                            + "arguments[0].style.outlineOffset='2px';"
                            + "arguments[0].style.backgroundColor='rgba(255,255,0,0.3)';",
                    element
            );
            // Небольшая пауза, чтобы браузер успел отрисовать подсветку
            Thread.sleep(150);
            attachScreenshot(stepName);
        } catch (Exception e) {
            e.printStackTrace();
            // Если подсветить не удалось — всё равно прикрепляем скриншот
            attachScreenshot(stepName);
        } finally {
            // Снимаем подсветку, чтобы не мешала следующим шагам
            if (element != null) {
                try {
                    ((JavascriptExecutor) driver).executeScript(
                            "arguments[0].style.outline='';"
                                    + "arguments[0].style.outlineOffset='';"
                                    + "arguments[0].style.backgroundColor='';",
                            element
                    );
                } catch (Exception ignored) {}
            }
        }
    }

    @AfterMethod(alwaysRun = true)
    public void tearDown() {
        // Финальный скриншот — состояние браузера после завершения теста,
        // в том числе при падении (alwaysRun=true).
        attachScreenshot("Скриншот после теста");
        DriverFactory.quitDriver(driver);
    }
}