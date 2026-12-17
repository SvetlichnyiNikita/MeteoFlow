package com.example.meteo;

import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class TemperatureTest {
    private final Main application = new Main();
    @Test
    void usesOnlyFirstRequestedDayAverages() {
        JSONObject data = new JSONObject("""
                {"fact":{"temp":99},"forecasts":[
                  {"parts":{"day":{"temp_avg":2,"temp_min":-50,"temp_max":50},"day_short":{"temp":80}},
                   "hours":[{"temp":90}]},
                  {"parts":{"day":{"temp_avg":3}}},
                  {"parts":{"day":{"temp_avg":5}}},
                  {"parts":{"day":{"temp_avg":100}}}
                ]}
                """);
        assertEquals(99, application.readTemperature(data));
        assertEquals(10.0 / 3, application.calculateAverage(data, 3), 0.000001);
        assertEquals(2.5, application.calculateAverage(data, 2));
    }

    @Test
    void acceptsNegativeAndZeroTemperatures() {
        JSONObject data = new JSONObject("""
                {"fact":{"temp":0},"forecasts":[
                  {"parts":{"day":{"temp_avg":-6}}},
                  {"parts":{"day":{"temp_avg":0}}},
                  {"parts":{"day":{"temp_avg":-3}}}
                ]}
                """);
        assertEquals(0, application.readTemperature(data));
        assertEquals(-3, application.calculateAverage(data, 3));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "[]", "[{}]", "[null]", "[{\"parts\":null}]",
            "[{\"parts\":{\"day\":{}}}]",
            "[{\"parts\":{\"day_short\":{\"temp\":10}}}]",
            "[{\"parts\":{\"day\":{\"temp_avg\":null}}}]",
            "[{\"parts\":{\"day\":{\"temp_avg\":\"5\"}}}]",
            "[{\"parts\":{\"day\":{\"temp_avg\":false}}}]",
            "[{\"parts\":{\"day\":{\"temp_avg\":1e999}}}]"
    })
    void incompleteForecastKeepsCurrentTemperature(String forecasts) {
        JSONObject data = new JSONObject("{\"fact\":{\"temp\":-2},\"forecasts\":" + forecasts + "}");
        assertEquals(-2, application.readTemperature(data));
        assertThrows(IllegalArgumentException.class, () -> application.calculateAverage(data, 1));
    }

    @Test
    void doesNotAverageFewerDaysOrSkipIncompleteDays() {
        JSONObject data = new JSONObject("""
                {"forecasts":[{"parts":{"day":{"temp_avg":2}}},
                  {},{"parts":{"day":{"temp_avg":8}}}]}
                """);
        assertThrows(IllegalArgumentException.class, () -> application.calculateAverage(data, 4));
        assertThrows(IllegalArgumentException.class, () -> application.calculateAverage(data, 2));
        assertEquals(2, application.calculateAverage(data, 1));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"temp\":null}", "{\"temp\":\"0\"}", "{\"temp\":true}", "null", "[]"})
    void missingCurrentTemperatureDoesNotPreventAverage(String fact) {
        JSONObject data = new JSONObject("{\"fact\":" + fact
                + ",\"forecasts\":[{\"parts\":{\"day\":{\"temp_avg\":0}}}]}");
        assertThrows(IllegalArgumentException.class, () -> application.readTemperature(data));
        assertEquals(0, application.calculateAverage(data, 1));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"fact\":{}}", "{\"forecasts\":null}", "{\"forecasts\":{}}"})
    void handlesMissingFields(String json) {
        JSONObject data = new JSONObject(json);
        assertThrows(IllegalArgumentException.class, () -> application.readTemperature(data));
        assertThrows(IllegalArgumentException.class, () -> application.calculateAverage(data, 3));
    }

}
