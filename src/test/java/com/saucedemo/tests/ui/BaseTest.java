package com.saucedemo.tests.ui;

import com.saucedemo.pages.LoginPage;
import com.saucedemo.utils.DriverFactory;
import io.qameta.allure.Allure;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.TakesScreenshot;
import org.openqa.selenium.WebDriver;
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

    @AfterMethod(alwaysRun = true)
    public void tearDown() {
        try {
            if (driver instanceof TakesScreenshot) {
                byte[] screenshot = ((TakesScreenshot) driver).getScreenshotAs(OutputType.BYTES);
                Allure.addAttachment("Скриншот", "image/png", new ByteArrayInputStream(screenshot), ".png");
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        DriverFactory.quitDriver(driver);
    }
}