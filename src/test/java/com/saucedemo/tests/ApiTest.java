package com.saucedemo.tests;

import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import io.restassured.RestAssured;
import io.restassured.response.Response;
import org.testng.Assert;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

// Добавлено: импорты для чтения testdata.properties
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

import static io.restassured.RestAssured.given;

@Epic("SauceDemo")
@Feature("API")
public class ApiTest {

    // Добавлено: свойства из testdata.properties
    private Properties props;

    @BeforeClass
    public void loadProps() {
        // Добавлено: загрузка данных теста из testdata.properties
        props = new Properties();
        try (InputStream input = new FileInputStream("src/test/resources/testdata.properties")) {
            props.load(input);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    @Test(description = "Проверка доступности главной страницы SauceDemo через HTTP GET")
    @Story("API-001")
    public void testMainPageAvailability() {
        // Изменено: базовый URI берется из testdata.properties
        RestAssured.baseURI = props.getProperty("base.url");

        Response response = given()
                .when()
                .get("/")
                .then()
                .extract()
                .response();

        Assert.assertEquals(response.getStatusCode(), 200);
        Assert.assertTrue(response.getBody().asString().contains("Swag Labs"));
    }
}