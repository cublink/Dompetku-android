package com.cublink.dompetku.data.model

enum class AssetType(val label: String) {
    CASH("Cash"),
    SAVINGS("Tabungan"),
    INVESTMENT("Investasi"),
    OTHER("Lainnya"),
    /** Saldo minus = sisa hutang. Transfer ke aset ini = bayar hutang (bukan pengeluaran). */
    DEBT("Hutang")
}

enum class TransactionType(val label: String) {
    INCOME("Pemasukan"),
    EXPENSE("Pengeluaran"),
    TRANSFER("Transfer"),
    /** Koreksi saldo; amount boleh minus. Tidak dihitung sebagai pemasukan/pengeluaran. */
    ADJUSTMENT("Penyesuaian")
}

enum class TransactionSource(val label: String) {
    MANUAL("Manual"),
    AI_RECEIPT("Scan Struk AI"),
    AI_VOICE("Suara AI"),
    AI_TEXT("Teks AI"),
    TELEGRAM("Bot Telegram")
}
