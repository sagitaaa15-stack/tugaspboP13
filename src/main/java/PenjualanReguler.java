import java.sql.*;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

public class PenjualanReguler implements Transaksi {
    private static final String ID_AQUA = "BRG001";
    private static final String ID_ROTI = "BRG002";
    private static final double HARGA_PAKET = 8000;

    protected final Scanner input;

    public PenjualanReguler(Scanner input) {
        this.input = input;
    }

    @Override
    public void prosesTransaksi() {
        System.out.println("=== PENJUALAN REGULER ===");
        jual();
    }

    // Pembeli reguler tidak mendapat diskon
    protected double hitungDiskon(double total) {
        return 0;
    }

    protected String statusMember() {
        return "Reguler";
    }

    protected void jual() {
        try (Connection conn = KoneksiDB.getConnection()) {
            if (conn == null) return;

            List<Barang> items = new ArrayList<>();
            List<Integer> jumlah = new ArrayList<>();
            List<Double> harga = new ArrayList<>(); // harga satuan saat dijual
            double total = 0;

            System.out.print("Pilih Paket Bundling? (Y/T): ");
            if (input.nextLine().trim().equalsIgnoreCase("Y")) {
                System.out.print("Pilih Paket: 1. Hemat Sehat (Aqua + Roti) - " + rupiah(HARGA_PAKET) + "  [1]: ");
                if (!input.nextLine().trim().equals("1")) {
                    System.out.println("Paket tidak tersedia!");
                    return;
                }
                Barang aqua = cariBarang(conn, ID_AQUA);
                Barang roti = cariBarang(conn, ID_ROTI);
                if (aqua == null || roti == null) {
                    System.out.println("Barang paket (BRG001 dan BRG002) belum ada di database!");
                    return;
                }
                items.add(aqua);
                items.add(roti);
                jumlah.add(1);
                jumlah.add(1);
                // Harga paket dibagi sesuai porsi harga normal
                double hargaAqua = Math.round(HARGA_PAKET * aqua.getHarga()
                        / (aqua.getHarga() + roti.getHarga()));
                harga.add(hargaAqua);
                harga.add(HARGA_PAKET - hargaAqua);
                total = HARGA_PAKET;
            } else {
                System.out.print("ID Barang       : ");
                Barang barang = cariBarang(conn, input.nextLine().trim());
                if (barang == null) {
                    System.out.println("Barang tidak ditemukan!");
                    return;
                }
                System.out.print("Jumlah          : ");
                int qty = Integer.parseInt(input.nextLine().trim());
                if (qty <= 0) {
                    System.out.println("Jumlah harus lebih dari 0!");
                    return;
                }
                items.add(barang);
                jumlah.add(qty);
                harga.add(barang.getHarga());
                total = barang.getHarga() * qty;
            }

            // Cek stok sebelum pembayaran
            for (int i = 0; i < items.size(); i++) {
                items.get(i).kurangiStok(jumlah.get(i));
            }

            double diskon = hitungDiskon(total);
            double bayar = total - diskon;
            System.out.println("Total Belanja   : " + rupiah(total));
            if (diskon > 0) System.out.println("Diskon Member   : " + rupiah(diskon));
            System.out.println("Total Bayar     : " + rupiah(bayar));
            System.out.print("Metode Bayar    : ");
            String metode = input.nextLine().trim();
            if (metode.isEmpty()) metode = "Tunai";
            if (metode.length() > 20) metode = metode.substring(0, 20);

            simpan(conn, items, jumlah, harga, total, diskon, bayar, metode);
        } catch (NumberFormatException e) {
            System.out.println("Input angka tidak valid!");
        } catch (IllegalArgumentException e) {
            System.out.println(e.getMessage());
        } catch (SQLException e) {
            System.out.println("Transaksi gagal: " + e.getMessage());
        }
    }

    private Barang cariBarang(Connection conn, String id) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM barang WHERE id_barang = ?")) {
            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                return new Barang(rs.getString("id_barang"), rs.getString("nama_barang"),
                        rs.getDouble("harga"), rs.getInt("stok"));
            }
        }
    }

    // Semua perubahan disimpan sekaligus; jika ada yang gagal, dibatalkan
    private void simpan(Connection conn, List<Barang> items, List<Integer> jumlah, List<Double> harga,
                        double total, double diskon, double bayar, String metode) throws SQLException {
        conn.setAutoCommit(false);
        try {
            int idTransaksi;
            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO transaksi (total, diskon, total_bayar, metode_pembayaran, status_member) VALUES (?,?,?,?,?)",
                    Statement.RETURN_GENERATED_KEYS)) {
                ps.setDouble(1, total);
                ps.setDouble(2, diskon);
                ps.setDouble(3, bayar);
                ps.setString(4, metode);
                ps.setString(5, statusMember());
                ps.executeUpdate();
                try (ResultSet rs = ps.getGeneratedKeys()) {
                    rs.next();
                    idTransaksi = rs.getInt(1);
                }
            }

            String kode = String.format("TRS%03d", idTransaksi);
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE transaksi SET kode_transaksi = ? WHERE id_transaksi = ?")) {
                ps.setString(1, kode);
                ps.setInt(2, idTransaksi);
                ps.executeUpdate();
            }

            for (int i = 0; i < items.size(); i++) {
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO detail_transaksi (id_transaksi, id_barang, jumlah, harga, subtotal) VALUES (?,?,?,?,?)")) {
                    ps.setInt(1, idTransaksi);
                    ps.setString(2, items.get(i).getIdBarang());
                    ps.setInt(3, jumlah.get(i));
                    ps.setDouble(4, harga.get(i));
                    ps.setDouble(5, harga.get(i) * jumlah.get(i));
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE barang SET stok = stok - ? WHERE id_barang = ? AND stok >= ?")) {
                    ps.setInt(1, jumlah.get(i));
                    ps.setString(2, items.get(i).getIdBarang());
                    ps.setInt(3, jumlah.get(i));
                    if (ps.executeUpdate() == 0) throw new SQLException("Stok tidak mencukupi!");
                }
            }
            conn.commit();
            cetakStruk(kode, items, jumlah, total, diskon, bayar);
        } catch (SQLException e) {
            conn.rollback();
            throw e;
        }
    }

    private void cetakStruk(String kode, List<Barang> items, List<Integer> jumlah,
                            double total, double diskon, double bayar) {
        System.out.println("\n=== STRUK TRANSAKSI ===");
        System.out.println("No. Transaksi   : " + kode);
        System.out.println("Tanggal         : " + new SimpleDateFormat("dd-MM-yyyy HH:mm:ss").format(new java.util.Date()));
        for (int i = 0; i < items.size(); i++) {
            System.out.println("Item            : " + items.get(i).getNamaBarang() + " x " + jumlah.get(i));
        }
        System.out.println("Total           : " + rupiah(total));
        System.out.println("Diskon          : " + rupiah(diskon));
        System.out.println("Bayar           : " + rupiah(bayar));
        System.out.println("Terima Kasih...!");
    }

    protected static String rupiah(double nilai) {
        DecimalFormatSymbols s = new DecimalFormatSymbols();
        s.setGroupingSeparator('.');
        s.setDecimalSeparator(',');
        return "Rp " + new DecimalFormat("#,##0", s).format(nilai);
    }
}
