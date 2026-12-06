# Arquitectura

## Visión general

Aplicación Java que procesa documentos de texto y elige automáticamente la implementación
que conviene (Java o Scala) según lo que mide del documento. Todo corre en una sola JVM.

```mermaid
flowchart LR
  D[Documento] --> M[Monitor]
  M --> S[StrategySelector y reglas]
  S --> R[PluginRegistry con Reflection]
  R --> P[Plugin: fast, safe o precise]
  P --> O[Outcome]
  O --> DB[(H2 por JDBC)]
```

## Módulos y dependencias

```mermaid
flowchart BT
  api[plugin-api]
  java[plugins-java] --> api
  scala[plugins-scala] --> api
  core[adaptive-core] --> api
  persistence[persistence]
  launcher[launcher] --> core
  launcher --> persistence
  launcher -.runtime.-> java
  launcher -.runtime.-> scala
```

| Módulo | Responsabilidad |
|---|---|
| `plugin-api` | Contrato Java: `Strategy`, `Context`, `Result` |
| `plugins-java` | `FastStrategy`, `SafeStrategy` (heredan de `TimedTextStrategy`) |
| `plugins-scala` | `PreciseStrategy`, implementa el mismo contrato Java |
| `adaptive-core` | `Monitor`, `Rule`, `StrategySelector`, `PluginRegistry`, `AdaptiveEngine` |
| `persistence` | `Database`, `ProcessingRecordDao` y su implementación JDBC |
| `launcher` | `Main`: ejecuta tres escenarios y guarda cada resultado |

El núcleo (`adaptive-core`) depende solo de `plugin-api`. Los plugins se necesitan únicamente
en tiempo de ejecución, porque se cargan por Reflection.

## Flujo de una ejecución

1. `Monitor` mide el documento: tamaño en bytes y tasa de líneas dañadas.
2. `StrategySelector` evalúa las reglas en orden y devuelve una `Decision` (plugin y motivo).
3. `PluginRegistry` busca la clase en `plugins.properties`, verifica que implemente `Strategy`
   y crea la instancia con Reflection.
4. El plugin ejecuta y devuelve un `Result` con el valor, el plugin usado y el tiempo.
5. `AdaptiveEngine` guarda el motivo en su historial, y el launcher persiste el registro.

## Reglas de adaptación

| Prioridad | Condición | Plugin |
|---|---|---|
| 1 | Tasa de error > 5 % | `safe` (Java) |
| 2 | Modo precisión y tamaño ≤ 5 MB | `precise` (Scala) |
| Por defecto | Ninguna aplica | `fast` (Java) |

## Decisiones de diseño

- **Patrón Strategy:** los plugins son intercambiables porque cumplen el mismo contrato.
- **Template Method:** `TimedTextStrategy.execute()` es final y mide el tiempo; cada subclase
  implementa solo `process()`.
- **Reflection y `plugins.properties`:** agregar un plugin no obliga a modificar el núcleo.
- **Java y Scala:** ambos compilan a bytecode para la JVM, por eso Scala implementa una
  interfaz Java sin adaptadores.
- **`record` para datos** (`Context`, `Result`, `Decision`, `Outcome`, `ProcessingRecord`): son
  inmutables y no necesitan código repetitivo.
- **Patrón DAO:** `ProcessingRecordDao` separa el acceso a datos de la lógica; cambiar de H2 a
  otro motor solo afecta a la implementación y a la URL.
- **H2:** base embebida, sin instalación, para que cualquiera ejecute el proyecto.
- **Credenciales:** salen de las variables `DB_URL`, `DB_USER` y `DB_PASSWORD`, nunca del código.
- **Versiones fijas:** Java 21, Scala 3.3.6, JUnit 5.10.2 y Maven Wrapper 3.9.9.

## Cómo agregar un plugin nuevo

1. Crea una clase que implemente `Strategy` (o que extienda `TimedTextStrategy`).
2. Regístrala en `adaptive-core/src/main/resources/plugins.properties`.
3. Agrega una regla en `StrategySelector.withDefaultRules()` que la elija.

## Pruebas

13 pruebas con JUnit 5: 3 de los plugins Java, 6 del núcleo (incluido el plugin Scala por
Reflection) y 4 del CRUD JDBC. Se ejecutan con `mvnw clean verify`.

## Limitaciones conocidas

- Doxygen no interpreta bien los `record` ni el código Scala, por eso no aparecen en su salida.
- La base H2 es un archivo local en `data/`, excluido del repositorio.
