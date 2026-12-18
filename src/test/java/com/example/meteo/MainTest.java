package com.example.meteo;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.net.http.HttpRequest;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Scanner;

import static org.junit.jupiter.api.Assertions.*;

class MainTest {
    private final Main application = new Main();
    private final ByteArrayOutputStream output = new ByteArrayOutputStream();
    private final ByteArrayOutputStream errors = new ByteArrayOutputStream();
    private final PrintStream originalOutput = System.out;
    private final PrintStream originalErrors = System.err;

    @BeforeEach
    void captureConsole() {
        System.setOut(new PrintStream(output, true, StandardCharsets.UTF_8));
        System.setErr(new PrintStream(errors, true, StandardCharsets.UTF_8));
        application.readInput(new Scanner("\n\n\n"));
        output.reset();
    }

    @AfterEach
    void restoreConsole() {
        System.setOut(originalOutput);
        System.setErr(originalErrors);
    }

    @Test
    void readsConsoleInputAndDefaults() {
        assertEquals("lat=50.5956&lon=36.5873&limit=3", application.createRequest("test-key").uri().getQuery());
        application.readInput(new Scanner("50,5956\n36,5873\n2\n"));
        assertEquals("lat=50.5956&lon=36.5873&limit=2", application.createRequest("test-key").uri().getQuery());
        application.readInput(new Scanner("-90\n180\n1\n"));
        assertEquals("lat=-90.0&lon=180.0&limit=1", application.createRequest("test-key").uri().getQuery());
        application.readInput(new Scanner("\n\n\n"));
        assertEquals("lat=50.5956&lon=36.5873&limit=3", application.createRequest("test-key").uri().getQuery());
    }

    @Test
    void repeatsInputAfterInvalidNumbers() {
        application.readInput(new Scanner("abc\nNaN\n91\n50.5956\n"
                + "Infinity\n-181\n36.5873\n0\n-1\n1.5\n2147483648\n2\n"));
        assertEquals("lat=50.5956&lon=36.5873&limit=2", application.createRequest("test-key").uri().getQuery());
        String printed = output.toString(StandardCharsets.UTF_8);
        assertTrue(printed.contains("Это не число"));
        assertTrue(printed.contains("Допустимый диапазон"));
        assertTrue(printed.contains("Количество суток должно быть больше нуля"));
        assertTrue(printed.contains("Нужно целое положительное число"));
    }

    @Test
    void endOfInputCancelsRequest() {
        assertEquals(1, application.run(new Scanner("50.5956\n"), "test-key"));
        assertTrue(errors.toString(StandardCharsets.UTF_8).contains("Запрос погоды отменён"));
    }

    @Test
    void requestsWeatherAgainWithNewCoordinates() {
        int[] requests = {0};
        String[] queries = new String[2];
        Main repeatedApplication = new Main() {
            @Override
            int requestWeather(String apiKey) {
                queries[requests[0]] = createRequest(apiKey).uri().getQuery();
                requests[0]++;
                return printResponse(200, """
                        {"fact":{"temp":4},"forecasts":[
                          {"parts":{"day":{"temp_avg":2}}},
                          {"parts":{"day":{"temp_avg":3}}},
                          {"parts":{"day":{"temp_avg":5}}}
                        ]}
                        """);
            }
        };

        Scanner input = new Scanner("\n\n\nда\n50.6\n36.6\n1\nнет\n");
        assertEquals(0, repeatedApplication.run(input, "test-key"));
        assertEquals(2, requests[0]);
        assertEquals("lat=50.5956&lon=36.5873&limit=3", queries[0]);
        assertEquals("lat=50.6&lon=36.6&limit=1", queries[1]);
        String printed = output.toString(StandardCharsets.UTF_8);
        assertTrue(printed.contains("за 3 суток: 3.33 °C"));
        assertTrue(printed.contains("за 1 суток: 2.00 °C"));
        assertTrue(printed.contains("Выход."));
    }

    @Test
    void allowsRetryAfterRequestErrorAndExitsAtEndOfInput() {
        int[] requests = {0};
        Main repeatedApplication = new Main() {
            @Override
            int requestWeather(String apiKey) {
                requests[0]++;
                return requests[0] == 1 ? 1 : 0;
            }
        };
        assertEquals(0, repeatedApplication.run(new Scanner("\n\n\nд\n\n\n\n"), "test-key"));
        assertEquals(2, requests[0]);
        assertEquals("", errors.toString(StandardCharsets.UTF_8));
    }

    @Test
    void validatesAnswerAboutContinuing() {
        assertTrue(application.askContinue(new Scanner("что\nД\n")));
        assertTrue(application.askContinue(new Scanner("YES\n")));
        assertFalse(application.askContinue(new Scanner("Нет\n")));
        assertFalse(application.askContinue(new Scanner("n\n")));
        assertFalse(application.askContinue(new Scanner("")));
        assertTrue(output.toString(StandardCharsets.UTF_8).contains("Введите д (да) или н (нет)."));
    }

    @Test
    void createsRestRequestWithKeyAndTimeout() {
        HttpRequest request = application.createRequest("test-key");
        assertEquals("GET", request.method());
        assertEquals("https://api.weather.yandex.ru/v2/forecast?lat=50.5956&lon=36.5873&limit=3",
                request.uri().toString());
        assertEquals("test-key", request.headers().firstValue("X-Yandex-Weather-Key").orElseThrow());
        assertEquals(Duration.ofSeconds(20), request.timeout().orElseThrow());
    }

    @Test
    void missingKeyStopsBeforeNetworkRequest() {
        for (String key : new String[]{null, "", "   "}) {
            assertEquals(1, application.run(new Scanner(""), key));
        }
        assertTrue(errors.toString(StandardCharsets.UTF_8).contains("YANDEX_WEATHER_API_KEY"));
        assertEquals("", output.toString(StandardCharsets.UTF_8));
    }

    @Test
    void demoPrintsWeatherWithoutApiKey() {
        assertEquals(0, application.runDemo());
        String printed = output.toString(StandardCharsets.UTF_8);
        assertTrue(printed.contains("Демонстрационный режим"));
        assertTrue(printed.contains("Текущая температура: 4.00 °C"));
        assertTrue(printed.contains("за 3 суток: 3.33 °C"));
        assertEquals("", errors.toString(StandardCharsets.UTF_8));
    }

    @Test
    void preservesEntireBodyAndPrintsFractionalAverageSeparately() {
        String body = """
                { "extra": "сохранить", "fact": {"temp":0}, "forecasts":[
                  {"parts":{"day":{"temp_avg":2}}},
                  {"parts":{"day":{"temp_avg":3}}},
                  {"parts":{"day":{"temp_avg":5}}} ] }
                """;
        assertEquals(0, application.printResponse(200, body));
        String printed = output.toString(StandardCharsets.UTF_8);
        assertTrue(printed.startsWith(body + System.lineSeparator() + System.lineSeparator()));
        assertTrue(printed.contains("Текущая температура: 0.00 °C"));
        assertTrue(printed.contains("за 3 суток: 3.33 °C"));
        assertEquals("", errors.toString(StandardCharsets.UTF_8));
    }

    @Test
    void reportsIncompletePeriodAndStillPrintsCurrentTemperature() {
        assertEquals(1, application.printResponse(200, "{\"fact\":{\"temp\":-2},\"forecasts\":[]}"));
        String printed = output.toString(StandardCharsets.UTF_8);
        assertTrue(printed.contains("Текущая температура: -2.00 °C"));
        assertTrue(printed.contains("Недостаточно данных для среднего за 3 суток"));
        assertFalse(printed.contains("Средняя дневная температура"));
    }

    @Test
    void reportsHttpErrorWithoutParsingItAsForecast() {
        String body = "{\"fact\":{\"temp\":15}}";
        assertEquals(1, application.printResponse(403, body));
        assertTrue(output.toString(StandardCharsets.UTF_8).startsWith(body));
        assertFalse(output.toString(StandardCharsets.UTF_8).contains("Текущая температура"));
        assertTrue(errors.toString(StandardCharsets.UTF_8).contains("HTTP 403"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "{", "null", "[]", "{fact:1}", "{} {}", "{\"fact\":NaN}", "broken json"})
    void reportsMalformedJsonAfterPrintingOriginalBody(String body) {
        assertEquals(1, application.printResponse(200, body));
        assertTrue(output.toString(StandardCharsets.UTF_8).startsWith(body));
        assertTrue(errors.toString(StandardCharsets.UTF_8).contains("некорректный JSON"));
    }

    @Test
    void missingCurrentTemperatureDoesNotHideAvailableAverage() {
        application.readInput(new Scanner("50.5956\n36.5873\n1\n"));
        assertEquals(1, application.printResponse(200,
                "{\"forecasts\":[{\"parts\":{\"day\":{\"temp_avg\":0}}}]}"));
        String printed = output.toString(StandardCharsets.UTF_8);
        assertTrue(printed.contains("Текущая температура недоступна"));
        assertTrue(printed.contains("за 1 суток: 0.00 °C"));
    }
}
