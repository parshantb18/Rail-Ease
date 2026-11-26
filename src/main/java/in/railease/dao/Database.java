package in.railease.dao;

import java.sql.*;
import java.util.*;

public final class Database {
    private Database() {}

    public static Connection open() throws SQLException {
        String url = System.getenv().getOrDefault("RAILEASE_DB_URL",
                "jdbc:mysql://127.0.0.1:3306/railease_app?sslMode=REQUIRED");
        String user = System.getenv("RAILEASE_DB_USER");
        String password = System.getenv("RAILEASE_DB_PASSWORD");
        if (user == null || password == null) throw new SQLException("Database credentials are missing");
        try { Class.forName("com.mysql.cj.jdbc.Driver"); }
        catch (ClassNotFoundException e) { throw new SQLException(e); }
        Connection connection = DriverManager.getConnection(url, user, password);
        try (var statement = connection.createStatement()) {
            statement.execute("SET time_zone = '+05:30'");
            return connection;
        } catch (SQLException e) {
            connection.close();
            throw e;
        }
    }

    public static PreparedStatement prepare(Connection c, String sql, Object... args) throws SQLException {
        PreparedStatement p = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
        try {
            for (int i = 0; i < args.length; i++) p.setObject(i + 1, args[i]);
            return p;
        } catch (SQLException e) {
            p.close();
            throw e;
        }
    }

    public static int execute(Connection c, String sql, Object... args) throws SQLException {
        try (var p = prepare(c, sql, args)) { return p.executeUpdate(); }
    }

    public static int insert(Connection c, String sql, Object... args) throws SQLException {
        try (var p = prepare(c, sql, args)) {
            p.executeUpdate();
            try (var keys = p.getGeneratedKeys()) {
                if (!keys.next()) throw new SQLException("Missing generated primary key");
                return keys.getInt(1);
            }
        }
    }

    public static List<Map<String,Object>> query(Connection c, String sql, Object... args) throws SQLException {
        try (var p = prepare(c, sql, args); var rs = p.executeQuery()) {
            var rows = new ArrayList<Map<String,Object>>();
            var fields = rs.getMetaData();
            while (rs.next()) {
                var row = new LinkedHashMap<String,Object>();
                for (int i = 1; i <= fields.getColumnCount(); i++) row.put(fields.getColumnLabel(i), rs.getObject(i));
                rows.add(row);
            }
            return rows;
        }
    }

    public static List<Map<String,Object>> list(String sql, Object... args) throws SQLException {
        try (var c = open()) { return query(c, sql, args); }
    }

    @FunctionalInterface public interface Work<T> { T run(Connection c) throws SQLException; }

    public static <T> T transaction(Work<T> work) throws SQLException {
        try (var c = open()) {
            c.setAutoCommit(false);
            try {
                T result = work.run(c);
                c.commit();
                return result;
            } catch (SQLException | RuntimeException e) {
                try { c.rollback(); } catch (SQLException rollback) { e.addSuppressed(rollback); }
                throw e;
            }
        }
    }
}
