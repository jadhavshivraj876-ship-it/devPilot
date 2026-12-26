package devPilot.backend.config;

import java.util.TimeZone;

import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.ConfigurableEnvironment;

/**
 * The PostgreSQL JDBC driver sends the JVM's default timezone ID as a
 * connection startup parameter. Newer Postgres images no longer ship legacy
 * aliases such as "Asia/Calcutta", which makes every connection fail. This
 * post-processor runs before the datasource is created and normalizes the
 * backend JVM to UTC.
 */
public class TimeZoneEnvironmentPostProcessor implements EnvironmentPostProcessor {

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
    }
}
