
package dao;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class DatabaseConnection {

    private static final String DEFAULT_USER = "seahorse_app";

    // Q&A 10 - Read runtime connection settings and let DriverManager open the
    // Oracle JDBC connection. The DAO that requests the connection closes it.
    public static Connection getConnection() throws SQLException {

        String url = System.getenv("DB_URL");
        String user = System.getenv("DB_USER");
        String password = System.getenv("DB_PASSWORD");

        if (url == null || url.isBlank()) {
            url = "jdbc:oracle:thin:@//localhost:1521/FREEPDB1";
        }

        if (user == null || user.isBlank()) {
            user = DEFAULT_USER;
        }

        if (password == null || password.isBlank()) {
            throw new SQLException("DB_PASSWORD is not set.");
        }

        return DriverManager.getConnection(url, user, password);
    }
}
