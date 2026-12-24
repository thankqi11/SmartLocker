package vn.smartlocker.config;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import javax.sql.DataSource;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ScriptUtils;

@Configuration(proxyBeanMethods = false)
public class CloudDatabase {
    // DATABASE_URL is created by Neon. Do not use the SQL Server URL of the local application.
    @Bean(destroyMethod = "close")
    public HikariDataSource dataSource() throws Exception {
        String value = System.getenv("DATABASE_URL");
        if (value == null || value.isBlank()) throw new IllegalStateException("Configure DATABASE_URL via Neon");
        URI uri = URI.create(value);
        if (!"postgres".equals(uri.getScheme()) && !"postgresql".equals(uri.getScheme()))
            throw new IllegalStateException("Expected a PostgreSQL connection");
        String[] credentials = uri.getRawUserInfo().split(":", 2);
        String tls = "pg-test".equals(uri.getHost()) && System.getenv("VERCEL") == null ? "disable" : "verify-full";
        var config = new HikariConfig();
        config.setDriverClassName("org.postgresql.Driver");
        config.setJdbcUrl("jdbc:postgresql://" + uri.getHost() + ":" + (uri.getPort() == -1 ? 5432 : uri.getPort())
                + uri.getRawPath() + "?sslmode=" + tls + "&sslfactory=org.postgresql.ssl.DefaultJavaSSLFactory"
                + "&prepareThreshold=0&connectTimeout=10&socketTimeout=25");
        config.setUsername(decode(credentials[0]));
        config.setPassword(decode(credentials[1]));
        config.setMaximumPoolSize(5);
        config.setMinimumIdle(0);
        config.setIdleTimeout(60000);
        var pool = new HikariDataSource(config);
        try (Connection c = pool.getConnection()) {
            c.setAutoCommit(false);
            try (var lock = c.createStatement()) {
                lock.execute("SELECT pg_advisory_xact_lock(760101)");
                ScriptUtils.executeSqlScript(c, new ClassPathResource("schema-postgres.sql"));
                c.commit();
            } catch (Exception ex) {
                c.rollback();
                throw ex;
            }
        } catch (Exception ex) {
            pool.close();
            throw ex;
        }
        return pool;
    }

    private static String decode(String text) {
        return URLDecoder.decode(text.replace("+", "%2B"), StandardCharsets.UTF_8);
    }
}
