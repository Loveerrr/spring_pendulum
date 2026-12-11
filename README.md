# Пружинный маятник (курсовая работа по Java)

Цифровая модель колебаний груза на пружине в вертикальной плоскости (полярные координаты, метод Рунге – Кутты 4-го порядка) с многооконным интерфейсом на Java Swing, сбором трендов и автоматизированным тестированием в реальном времени.

## Требования

- **JDK 17** или выше
- **Apache Maven 3.8+**

## Сборка и запуск

```bash
mvn clean package
java -jar target/spring_pendulum-1.0-SNAPSHOT.jar
```

Или запуск напрямую через Maven:

```bash
mvn compile exec:java -Dexec.mainClass="org.example.Main"
```

## Реализованные компоненты

1. **Элемент GUI с динамическим поведением** — `PendulumViewPanel` (траектория на плоскости, масштабирование, сдвиг) и `RollingChartPanel` (прокручиваемый график с пороговой линией и обратным вызовом).
2. **Модель физического объекта** — `SpringPendulumController` (фоновый поток, RK4, шаблон «Наблюдатель», события `ModelEvent`).
3. **Тестирование модели** — `ModelTestSuite` (4 теста в реальном времени с графиками и отчётом).
4. **Многооконный GUI** — `MainFrame` и 5 типов дочерних окон (`ControlWindow`, `DynamicDashboardWindow`, `TrendsWindow`, `AnimationWindow`, `ChartsWindow`) без ограничения числа экземпляров.
5. **GUI с динамической разметкой** — `DynamicDashboardWindow` (добавление/удаление датчиков и автоперестройка столбцов).
6. **Сбор и визуализация трендов** — `TrendRecorder` и `TrendsWindow`.
7. **Сохранение трендов в двоичном файле** — `BinaryTrendStorage` (`.bin`).
8. **Сохранение трендов в БД SQLite** — `SqliteTrendStorage` (`trends.db` через JDBC).
