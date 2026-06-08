import java.sql.Connection;

public class TestDB {

    public static void main(String[] args) {

        Connection conn = DBConnection.connect();

        if (conn != null) {
            System.out.println("CONNECTED SUCCESSFULLY");
        } else {
            System.out.println("CONNECTION FAILED");
        }
    }
}