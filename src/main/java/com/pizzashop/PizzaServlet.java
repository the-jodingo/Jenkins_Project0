package com.pizzashop;

import java.io.IOException;
import java.io.PrintWriter;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

/** Serves the pizza menu as JSON at /api/pizzas. */
@WebServlet("/api/pizzas")
public class PizzaServlet extends HttpServlet {

    private static final long serialVersionUID = 1L;

    private final transient MenuService menuService;

    public PizzaServlet() {
        this(new MenuService());
    }

    PizzaServlet(MenuService menuService) {
        this.menuService = menuService;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        JsonArray items = new JsonArray();
        for (Pizza pizza : menuService.getMenu()) {
            JsonObject item = new JsonObject();
            item.addProperty("name", pizza.name());
            item.addProperty("description", pizza.description());
            item.addProperty("price", pizza.price());
            item.addProperty("emoji", pizza.emoji());
            items.add(item);
        }

        JsonObject body = new JsonObject();
        body.add("menu", items);
        body.addProperty("shopName", MenuService.SHOP_NAME);
        body.addProperty("deliveryTime", MenuService.DELIVERY_TIME);

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        PrintWriter out = response.getWriter();
        out.print(body);
        out.flush();
    }
}
