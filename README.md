# MeteoFlow

Для запуска нужны Java 17+, Maven 3.8+ и переменная окружения `YANDEX_WEATHER_API_KEY`
с ключом API Яндекс Погоды, которому доступен REST v2.

Соберите проект через Maven и запустите `com.example.meteo.Main` в IDE.

Введите в консоли широту, долготу и количество суток. Можно использовать точку или
запятую. Enter оставляет значения по умолчанию: Белгород, Россия (`50.5956`, `36.5873`),
прогноз на 3 суток.

После результата введите `д`, чтобы запросить погоду ещё раз, или `н`, чтобы выйти.

## Сборка

Команда `mvn -B verify` запускает тесты и собирает `target/meteoflow.jar`.
В GitHub готовый JAR можно скачать во вкладке **Actions**. Откройте успешный запуск,
выберите артефакт **meteoflow** и распакуйте архив. Запуск из папки с JAR:

```sh
java -jar meteoflow.jar
```

## Docker

Для запуска образа достаточно Docker. Образ публикуется в GitHub Container Registry
после успешной сборки в ветке `main`.

Скачать образ и проверить работу на демонстрационных данных без API-ключа:

```sh
docker pull ghcr.io/svetlichnyinikita/meteoflow:main
docker run --rm ghcr.io/svetlichnyinikita/meteoflow:main --demo
```

Для прогноза по реальным данным задайте переменную окружения
`YANDEX_WEATHER_API_KEY` на своём компьютере и запустите:

```sh
docker run --rm -it -e YANDEX_WEATHER_API_KEY ghcr.io/svetlichnyinikita/meteoflow:main
```

Тег `sha-<хеш>` соответствует конкретному коммиту, а `main` указывает на последний
опубликованный образ основной ветки. Все версии находятся в [Packages](https://github.com/users/SvetlichnyiNikita/packages/container/package/meteoflow).

Локальная сборка и проверка:

```sh
docker build -t meteoflow:local .
docker run --rm meteoflow:local --demo
```
