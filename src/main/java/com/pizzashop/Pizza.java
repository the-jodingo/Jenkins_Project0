package com.pizzashop;

import java.math.BigDecimal;

/** One item on the menu. */
public record Pizza(String name, String description, BigDecimal price, String emoji) {

    public Pizza {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("name is required");
        }
        if (price == null || price.signum() <= 0) {
            throw new IllegalArgumentException("price must be positive");
        }
    }
}
