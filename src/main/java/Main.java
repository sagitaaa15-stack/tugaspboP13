import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Scanner;

public class Main {
    private static final Scanner input = new Scanner(System.in);

    public static void main(String[] args) {
        inputBarang();

        System.out.println("\n=== TRANSAKSI PENJUALAN ===");
        System.out.print("Kode Member (kosong jika non-member): ");
        String kodeMember = input.nextLine().trim();

        Transaksi transaksi = kodeMember.isEmpty()
                ? new PenjualanReguler(input)
                : new PenjualanMember(input);
        transaksi.prosesTransaksi();
    }

    private static void inputBarang() {
        System.out.println("=== INPUT DATA BARANG ===");
        System.out.print("ID Barang   : ");
        String id = input.nextLine().trim();
        System.out.print("Nama Barang : ");
        String nama = input.nextLine().trim();
        double harga = bacaAngka("Harga       : ");
        int stok = (int) bacaAngka("Stok        : ");
        Barang barang = new Barang(id, nama, harga, stok);

        // Jika ID sudah ada, data barang diperbarui
        String sql = "INSERT INTO barang (id_barang, nama_barang, harga, stok) VALUES (?,?,?,?) "
                + "ON DUPLICATE KEY UPDATE nama_barang = VALUES(nama_barang), "
                + "harga = VALUES(harga), stok = VALUES(stok)";
        try (Connection conn = KoneksiDB.getConnection()) {
            if (conn == null) System.exit(1);
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, barang.getIdBarang());
                ps.setString(2, barang.getNamaBarang());
                ps.setDouble(3, barang.getHarga());
                ps.setInt(4, barang.getStok());
                ps.executeUpdate();
                System.out.println("Data barang berhasil disimpan!");
            }
        } catch (SQLException e) {
            System.out.println("Gagal menyimpan barang: " + e.getMessage());
            System.exit(1);
        }
    }

    private static double bacaAngka(String label) {
        while (true) {
            System.out.print(label);
            try {
                double nilai = Double.parseDouble(input.nextLine().trim());
                if (nilai >= 0) return nilai;
            } catch (NumberFormatException e) {
                // ulangi input
            }
            System.out.println("Masukkan angka yang valid (tanpa titik ribuan)!");
        }
    }
}
