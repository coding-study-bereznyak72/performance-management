# Управление производительностью приложений — Итоговое задание

## Структура проекта

- `src/main/java` — основной код приложения
- `docker/` — docker-compose для Prometheus, Grafana, Jaeger
- `docs/` — отчёт и презентация (создайте сами на основе шаблона ниже)
- `jmh/` — бенчмарки (класс уже в src)

## Требования

- Java 17+
- Maven 3.8+
- Docker + Docker Compose
- (опционально) VisualVM, Apache JMeter

## Шаг 1. Сборка и запуск приложения

```bash
cd performance-project
mvn clean package -DskipTests
java -jar target/performance-management-1.0.0.jar
```

Приложение поднимется на http://localhost:8080

### Проверка работоспособности

```bash
# Health
curl http://localhost:8080/actuator/health

# Метрики
curl http://localhost:8080/actuator/metrics
curl http://localhost:8080/actuator/prometheus

# Thread dump
curl http://localhost:8080/actuator/threaddump

# Запуск парсинга (параллельный)
curl -X POST "http://localhost:8080/api/parse/batch?count=5000&parallel=true"

# Статистика
curl http://localhost:8080/api/parse/stats
```

