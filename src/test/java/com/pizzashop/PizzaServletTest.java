package com.pizzashop;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.PrintWriter;
import java.io.StringWriter;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;

class PizzaServletTest {

    @Test
    void returnsTheMenuAsJson() throws Exception {
        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpServletResponse response = mock(HttpServletResponse.class);
        StringWriter body = new StringWriter();
        when(response.getWriter()).thenReturn(new PrintWriter(body));

        new PizzaServlet().doGet(request, response);

        verify(response).setContentType("application/json");
        JsonObject json = JsonParser.parseString(body.toString()).getAsJsonObject();
        assertEquals("Pizza Shop", json.get("shopName").getAsString());
        assertEquals(3, json.getAsJsonArray("menu").size());
        assertEquals("Cheese Margherita",
                json.getAsJsonArray("menu").get(0).getAsJsonObject().get("name").getAsString());
    }

    @Test
    void healthCheckReturnsOk() throws Exception {
        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpServletResponse response = mock(HttpServletResponse.class);
        StringWriter body = new StringWriter();
        when(response.getWriter()).thenReturn(new PrintWriter(body));

        new HealthServlet().doGet(request, response);

        verify(response).setStatus(HttpServletResponse.SC_OK);
        assertEquals("{\"status\":\"ok\"}", body.toString());
    }
}
