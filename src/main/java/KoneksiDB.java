import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class KoneksiDB {
    public static Connection getConnection() {
        try {
            return DriverManager.getConnection(
                    "jdbc:mysql://localhost:3306/db_minimarket", "root", "");
        } catch (SQLException e) {
            System.out.println("Koneksi DB gagal: " + e.getMessage());
            return null;
        }
    }
}
