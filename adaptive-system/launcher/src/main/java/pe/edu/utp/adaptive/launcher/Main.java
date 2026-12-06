package pe.edu.utp.adaptive.launcher;

import pe.edu.utp.adaptive.core.AdaptiveEngine;
import pe.edu.utp.adaptive.core.Outcome;
import pe.edu.utp.adaptive.persistence.Database;
import pe.edu.utp.adaptive.persistence.JdbcProcessingRecordDao;
import pe.edu.utp.adaptive.persistence.ProcessingRecord;
import pe.edu.utp.adaptive.persistence.ProcessingRecordDao;

public class Main {

    public static void main(String[] args) {
        AdaptiveEngine engine = new AdaptiveEngine();
        ProcessingRecordDao dao = new JdbcProcessingRecordDao(new Database());

        String normal = "El sistema adaptativo procesa documentos.\nCada línea está sana y legible.";
        String danado = "línea\u0000 rota\nlínea \u0001 dañada\nuna línea buena";

        run(engine, dao, "Escenario 1: documento normal", normal, false);
        run(engine, dao, "Escenario 2: documento con errores de formato", danado, false);
        run(engine, dao, "Escenario 3: modo precisión (plugin Scala)", normal, true);

        System.out.println("\n=== Registros guardados en la base de datos ===");
        dao.findAll().forEach(r -> System.out.printf("  #%d plugin=%s | %s | %d ms%n",
                r.id(), r.strategyId(), r.reason(), r.elapsedMillis()));
    }

    private static void run(AdaptiveEngine engine, ProcessingRecordDao dao,
            String title, String document, boolean precision) {
        Outcome o = engine.process(document, precision);
        dao.create(new ProcessingRecord(null, o.decision().strategyId(), o.decision().reason(),
                o.context().sizeBytes(), o.context().errorRate(),
                o.context().precisionMode(), o.result().elapsedMillis()));

        System.out.println("\n" + title);
        System.out.printf("  Medido   : tamaño=%d bytes, error=%.1f %%, precisión=%b%n",
                o.context().sizeBytes(), o.context().errorRate() * 100, o.context().precisionMode());
        System.out.println("  Decisión : " + o.decision().strategyId() + " (" + o.decision().reason() + ")");
        System.out.println("  Resultado: " + o.result().value());
    }
}