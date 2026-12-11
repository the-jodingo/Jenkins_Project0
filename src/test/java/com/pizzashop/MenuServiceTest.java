package com.pizzashop;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class MenuServiceTest {

    private final MenuService service = new MenuService();

    @Test
    void menuHasThreePizzas() {
        assertEquals(3, service.getMenu().size());
    }

    @Test
    void everyPriceIsPositive() {
        assertTrue(service.getMenu().stream().allMatch(p -> p.price().signum() > 0));
    }

    @Test
    void namesAreUnique() {
        List<String> names = service.getMenu().stream().map(Pizza::name).collect(Collectors.toList());
        assertEquals(names.size(), names.stream().distinct().count());
    }

    @Test
    void findsPizzaByNameIgnoringCase() {
        assertEquals(new BigDecimal("16.99"), service.findByName("pepperoni classic").orElseThrow().price());
        assertTrue(service.findByName("Pineapple Surprise").isEmpty());
    }

    @Test
    void rejectsInvalidPizza() {
        assertThrows(IllegalArgumentException.class, () -> new Pizza("", "x", BigDecimal.ONE, ""));
        assertThrows(IllegalArgumentException.class, () -> new Pizza("Free", "x", BigDecimal.ZERO, ""));
    }
}
