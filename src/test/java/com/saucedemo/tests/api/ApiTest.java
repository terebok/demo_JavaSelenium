package com.saucedemo.tests.api;

import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import io.restassured.RestAssured;
import io.restassured.response.Response;
import org.testng.Assert;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

import static io.restassured.RestAssured.given;

@Epic("SauceDemo")
@Feature("API")
public class ApiTest {

    private Properties props;

    @BeforeClass
    public void loadProps() {
        props = new Properties();
        try (InputStream input = new FileInputStream("src/test/resources/testdata.properties")) {
            props.load(input);
        } catch (IOException e) {
            // Без файла конфигурации тест не имеет смысла: падаем сразу, а не на NPE в getProperty
            throw new RuntimeException("Не удалось загрузить src/test/resources/testdata.properties", e);
        }
    }


    @Test(description = "Проверка доступности главной страницы SauceDemo через HTTP GET")
    @Story("API-001")
    public void testMainPageAvailability() {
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