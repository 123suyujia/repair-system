package edu.repair.util;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Json 工具：转义 / null / 简单值 / Map / List。 */
class JsonTest {

    @Test
    void quoteEscapesQuoteBackslashAndControls() {
        assertEquals("\"a\\\"b\\\\c\\n\\t\"", Json.quote("a\"b\\c\n\t"));
    }

    @Test
    void quoteNullBecomesNullLiteral() {
        assertEquals("null", Json.quote(null));
    }

    @Test
    void quoteEscapesSurrogatesAsUnicode() {
        assertEquals("\"\\ud800\"", Json.quote("\ud800"));
    }

    @Test
    void valueHandlesSimpleTypes() {
        assertEquals("null", Json.value(null));
        assertEquals("true", Json.value(Boolean.TRUE));
        assertEquals("42", Json.value(42));
        assertEquals("\"hi\"", Json.value("hi"));
    }

    @Test
    void valueHandlesMapAndList() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("a", 1);
        m.put("b", "x");
        m.put("c", null);
        assertEquals("{\"a\":1,\"b\":\"x\",\"c\":null}", Json.value(m));

        List<Object> list = new ArrayList<>();
        list.add("a");
        list.add(2);
        assertEquals("[\"a\",2]", Json.value(list));
    }
}
