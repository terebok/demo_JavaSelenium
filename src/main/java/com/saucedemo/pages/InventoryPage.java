package com.saucedemo.pages;

import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

import java.time.Duration;

public class InventoryPage {

    // Публичные локаторы элементов страницы.
    // Используются тестами для подсветки элементов на скриншотах шагов.
    public static final By PAGE_TITLE = By.className("title");
    public static final By INVENTORY_LIST = By.className("inventory_list");

    private final WebDriver driver;
    private final WebDriverWait wait;

    public InventoryPage(WebDriver driver) {
        this.driver = driver;
        this.wait = new WebDriverWait(driver, Duration.ofSeconds(10));
    }

    public String getPageTitle() {
        return wait.until(ExpectedConditions.visibilityOfElementLocated(PAGE_TITLE)).getText();
    }

    public boolean isInventoryListDisplayed() {
        return wait.until(ExpectedConditions.visibilityOfElementLocated(INVENTORY_LIST)).isDisplayed();
    }

    public String getCurrentUrl() {
        return driver.getCurrentUrl();
    }
}