package com.pizzashop;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/** Holds the menu. Kept separate from the servlet so it can be unit-tested. */
public class MenuService {

    public static final String SHOP_NAME = "Pizza Shop";
    public static final String DELIVERY_TIME = "30-45 mins";

    private final List<Pizza> menu = List.of(
            new Pizza("Cheese Margherita",
                    "Classic Italian cheese pizza with fresh mozzarella and San Marzano tomatoes",
                    new BigDecimal("12.99"), "🧀"),
            new Pizza("Pepperoni Classic",
                    "Savory pepperoni pizza with extra cheese and crispy crust",
                    new BigDecimal("16.99"), "🌶️"),
            new Pizza("Veggie Delight",
                    "Fresh vegetables, bell peppers, olives, and mozzarella",
                    new BigDecimal("14.50"), "🥦"));

    public List<Pizza> getMenu() {
        return menu;
    }

    public Optional<Pizza> findByName(String name) {
        return menu.stream().filter(p -> p.name().equalsIgnoreCase(name)).findFirst();
    }
}
