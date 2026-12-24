package vn.smartlocker.config;

import java.util.Objects;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** One-time invitations and OTP hashes must survive a cold start and concurrent replicas. */
@Component
public class ShortLivedStore {
    private final ObjectMapper json;
    private final JdbcTemplate db;

    public ShortLivedStore(ObjectMapper json, JdbcTemplate db) {
        this.json = json;
        this.db = db;
    }

    public <T> Items<T> items(String namespace, Class<T> type) { return new Items<>(namespace, type); }

    public final class Items<T> {
        private final String namespace;
        private final Class<T> type;

        private Items(String namespace, Class<T> type) {
            this.namespace = namespace;
            this.type = type;
        }

        private String encode(T value) {
            try { return json.writeValueAsString(value); }
            catch (JsonProcessingException ex) { throw new IllegalStateException(ex); }
        }

        public void purge() {
            db.update("DELETE FROM dbo.ephemeral WHERE expires <= now()");
        }

        public void put(Object id, T value) {
            db.update("""
                    INSERT INTO dbo.ephemeral(namespace,item_key,payload,expires)
                    VALUES (?,?,?,now()+interval '180 seconds')
                    ON CONFLICT(namespace,item_key) DO UPDATE SET payload=excluded.payload,expires=excluded.expires
                    """, namespace, id.toString(), encode(value));
        }

        public long size() {
            return db.queryForObject("SELECT count(*) FROM dbo.ephemeral WHERE namespace=? AND expires>now()",Long.class,namespace);
        }

        private T read(Object id, boolean consume) {
            String condition = " FROM dbo.ephemeral WHERE namespace=? AND item_key=? AND expires>now()";
            String sql = consume ? "DELETE" + condition + " RETURNING payload" : "SELECT payload" + condition;
            var values = db.queryForList(sql, String.class, namespace, id.toString());
            if (values.isEmpty()) return null;
            try { return json.readValue(values.get(0), type); }
            catch (JsonProcessingException ex) { throw new IllegalStateException(ex); }
        }

        public boolean containsKey(Object id) { return get(id) != null; }
        public T get(Object id) { return read(id, false); }
        public T remove(Object id) { return read(id, true); }
        public boolean remove(Object id, T expected) {
            return db.update("""
                    DELETE FROM dbo.ephemeral WHERE namespace=? AND item_key=? AND payload=? AND expires>now()
                    """, namespace, id.toString(), encode(Objects.requireNonNull(expected))) == 1;
        }
    }
}
