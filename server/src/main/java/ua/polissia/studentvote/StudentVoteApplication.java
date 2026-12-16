package ua.polissia.studentvote;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

import java.util.TimeZone;

@SpringBootApplication
@ConfigurationPropertiesScan
public class StudentVoteApplication {
    public static void main(String[] args) {
        // Сервер працює в UTC: це уникає розбіжностей поясів між JVM і PostgreSQL
        // (наприклад, застаріла назва «Europe/Kiev», яку не приймають нові версії PostgreSQL).
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        SpringApplication.run(StudentVoteApplication.class, args);
    }
}
