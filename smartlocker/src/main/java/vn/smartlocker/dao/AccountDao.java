package vn.smartlocker.dao;

import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.smartlocker.model.Models.Account;

@Repository
public class AccountDao {
    private final JdbcTemplate db;

    public AccountDao(JdbcTemplate db) { this.db = db; }

    public Optional<Account> find(String email) {
        List<Account> rows = db.query("""
                SELECT user_id, email, full_name, user_role, password_hash FROM dbo.Users WHERE email = ?
                """, (rs, row) -> new Account(rs.getInt("user_id"), rs.getString("email"),
                rs.getString("full_name"), rs.getString("user_role"), rs.getString("password_hash")), email);
        return rows.stream().findFirst();
    }

    public Optional<Account> guest(String hash) {
        return db.query("SELECT email FROM dbo.Users WHERE user_role='CUSTOMER' AND password_hash=?",
                (rs, row) -> rs.getString(1), "!guest:" + hash).stream().findFirst().flatMap(this::find);
    }

    public void insert(String email, String name, String phone, String hash, String role) {
        db.update("""
                INSERT dbo.Users (email, full_name, phone, password_hash, user_role)
                VALUES (?, ?, ?, ?, ?)
                """, email, name, phone, hash, role);
    }
}
