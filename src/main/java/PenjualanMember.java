import java.util.Scanner;

public class PenjualanMember extends PenjualanReguler implements Transaksi {
    public PenjualanMember(Scanner input) {
        super(input);
    }

    @Override
    public void prosesTransaksi() {
        System.out.println("=== PENJUALAN MEMBER ===");
        jual();
    }

    // Diskon member 10%
    @Override
    protected double hitungDiskon(double total) {
        return total * 0.10;
    }

    @Override
    protected String statusMember() {
        return "Member";
    }
}
