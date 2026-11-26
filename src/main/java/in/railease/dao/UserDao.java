package in.railease.dao;

import in.railease.model.User;
import in.railease.security.Passwords;
import java.sql.SQLException;

public final class UserDao {
    private static final String DUMMY_HASH = Passwords.hash("Unknown account timing placeholder");

    public User login(String email, String password, String role) throws SQLException {
        var rows = Database.list("SELECT user_id,name,password,role,active FROM users WHERE email=?", email);
        var row = rows.isEmpty() ? null : rows.get(0);
        boolean valid = Passwords.matches(password, row == null ? DUMMY_HASH : (String) row.get("password"));
        if (!valid || row == null || !role.equals(row.get("role")) || !Boolean.TRUE.equals(row.get("active"))) return null;
        return new User((int) row.get("user_id"), (String) row.get("name"), role);
    }

    public User current(int id) throws SQLException {
        var rows = Database.list("SELECT user_id,name,role FROM users WHERE user_id=? AND active=TRUE", id);
        if (rows.isEmpty()) return null;
        var row = rows.get(0);
        return new User(id, (String) row.get("name"), (String) row.get("role"));
    }

    public void create(String name, String email, String password, String role) throws SQLException {
        insert(name, email, Passwords.hash(password), role);
    }

    public void createVerifiedPassenger(String name, String email, String passwordHash) throws SQLException {
        insert(name, email, passwordHash, "PASSENGER");
    }

    private void insert(String name, String email, String passwordHash, String role) throws SQLException {
        try (var c = Database.open()) {
            Database.execute(c, "INSERT INTO users(name,email,password,role) VALUES(?,?,?,?)",
                    name, email, passwordHash, role);
        }
    }
}
