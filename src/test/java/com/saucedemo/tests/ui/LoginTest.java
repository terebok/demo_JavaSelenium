package com.saucedemo.tests.ui;

import com.saucedemo.pages.InventoryPage;
import io.qameta.allure.Description;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.openqa.selenium.By;
import org.testng.Assert;
import org.testng.annotations.Test;

@Epic("SauceDemo")
@Feature("Авторизация")
public class LoginTest extends BaseTest {

    // Локаторы элементов, которые нужно подсвечивать на скриншотах шагов.
    // Дублируют локаторы из Page Object — это осознанно: отчёт строится по шагам теста.
    private static final By USERNAME_FIELD = By.id("user-name");
    private static final By PASSWORD_FIELD = By.id("password");
    private static final By LOGIN_BUTTON = By.id("login-button");
    private static final By PAGE_TITLE = By.className("title");
    private static final By INVENTORY_LIST = By.className("inventory_list");

    @Test(description = "TC-AUTH-001: Успешная авторизация пользователя standard_user")
    @Story("TC-AUTH-001")
    @Description("Открыть сайт, ввести стандартного пользователя, нажать Login, проверить переход на inventory.html и заголовок Products")
    public void testSuccessfulLogin() {
        // Шаг 1: открыть страницу логина
        loginPage.open(props.getProperty("base.url"));
        attachScreenshot("01 — Открыта страница логина");

        // Шаг 2: ввести логин — подсвечиваем поле
        loginPage.enterUsername(props.getProperty("standard.username"));
        attachScreenshotWithHighlight(USERNAME_FIELD, "02 — Введён логин");

        // Шаг 3: ввести пароль — подсвечиваем поле
        loginPage.enterPassword(props.getProperty("standard.password"));
        attachScreenshotWithHighlight(PASSWORD_FIELD, "03 — Введён пароль");

        // Шаг 4: подсветить кнопку Login до клика (после клика страница сменится),
        // затем нажать и снять скриншот уже открытой страницы инвентаря
        attachScreenshotWithHighlight(LOGIN_BUTTON, "04 — Кнопка Login подсвечена");
        InventoryPage inventoryPage = loginPage.clickLogin();
        attachScreenshot("04a — Открыта страница инвентаря");

        // Шаг 5: проверить URL (отдельного элемента нет — обычный скриншот)
        Assert.assertEquals(inventoryPage.getCurrentUrl(), props.getProperty("inventory.url"));
        attachScreenshot("05 — Проверен URL inventory");

        // Шаг 6: проверить заголовок — подсвечиваем
        Assert.assertEquals(inventoryPage.getPageTitle(), props.getProperty("products.title"));
        attachScreenshotWithHighlight(PAGE_TITLE, "06 — Проверен заголовок Products");

        // Шаг 7: проверить отображение списка товаров — подсвечиваем
        Assert.assertTrue(inventoryPage.isInventoryListDisplayed());
        attachScreenshotWithHighlight(INVENTORY_LIST, "07 — Список товаров отображён");
    }
}