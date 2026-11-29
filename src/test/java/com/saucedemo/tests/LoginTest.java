package com.saucedemo.tests;

import com.saucedemo.pages.InventoryPage;
import com.saucedemo.pages.LoginPage;
// Добавлено: наследование BaseTest — общая инициализация драйвера, props и скриншоты переехали туда
import io.qameta.allure.Description;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.testng.Assert;
import org.testng.annotations.Test;

@Epic("SauceDemo")
@Feature("Авторизация")
public class LoginTest extends BaseTest {

    @Test(description = "TC-AUTH-001: Успешная авторизация пользователя standard_user")
    @Story("TC-AUTH-001")
    @Description("Открыть сайт, ввести стандартного пользователя, нажать Login, проверить переход на inventory.html и заголовок Products")
    public void testSuccessfulLogin() {
        InventoryPage inventoryPage = loginPage
                .open(props.getProperty("base.url"))
                .enterUsername(props.getProperty("standard.username"))
                .enterPassword(props.getProperty("standard.password"))
                .clickLogin();

        Assert.assertEquals(inventoryPage.getCurrentUrl(), props.getProperty("inventory.url"));
        Assert.assertEquals(inventoryPage.getPageTitle(), "Products");
        Assert.assertTrue(inventoryPage.isInventoryListDisplayed());
    }
}