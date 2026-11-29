package cl.trazaport;

import java.util.TimeZone;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class TrazaPortApplication {

    public static void main(String[] args) {
        // Todo se guarda y transporta en UTC; la interfaz muestra America/Santiago.
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        SpringApplication.run(TrazaPortApplication.class, args);
    }
}
