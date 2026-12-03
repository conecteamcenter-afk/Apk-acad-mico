package com.example.config

import com.example.R

/**
 * CONFIGURAÇÃO CENTRAL DA CONECTEAM SCHOOL
 * Altere aqui os contactos, preços, métodos de pagamento, chave pública RSA-OAEP,
 * insígnia institucional opcional e espaços de publicidade (AdSense).
 */
object ConecteamConfig {

    data class ContactsConfig(
        val whatsappLocal: String = "951449579",
        val whatsappInternational: String = "244951449579",
        val email: String = "conecteamcenter@gmail.com",
        val brandName: String = "Conecteam School"
    )

    data class PricesConfig(
        val resumoCurtoKz: Int = 500,
        val padraoKz: Int = 1000,
        val detalhadoKz: Int = 2000,
        val currencySymbol: String = "Kz"
    )

    data class PaymentMethod(
        val id: String,
        val name: String,
        val accountOrNumber: String,
        val holderHint: String
    )

    data class AdSenseConfig(
        val client: String = "",
        val topBannerSlot: String = "",
        val bottomBannerSlot: String = "",
        val sideBannerSlot: String = "",
        val interstitialSlot: String = "",
        val fallbackLabel: String = "Anuncie aqui · WhatsApp 951449579",
        val interstitialMinSeconds: Int = 5,
        val interstitialMaxSeconds: Int = 15
    )

    val contacts = ContactsConfig()

    val prices = PricesConfig()

    val paymentMethods = listOf(
        PaymentMethod(
            id = "express",
            name = "Multicaixa Express",
            accountOrNumber = "945027212",
            holderHint = "Transferência Express"
        ),
        PaymentMethod(
            id = "unitel_money",
            name = "Unitel Money",
            accountOrNumber = "945027212",
            holderHint = "Carteira Unitel Money"
        ),
        PaymentMethod(
            id = "afrimoney",
            name = "AFRIMONEY",
            accountOrNumber = "951449579",
            holderHint = "Carteira Afrimoney"
        ),
        PaymentMethod(
            id = "paypal_ao",
            name = "PayPal Ao",
            accountOrNumber = "945027212",
            holderHint = "Referência PayPal Angola"
        )
    )

    /**
     * Chave pública RSA-2048 (SPKI PEM) da Conecteam para cifrar o código de libertação (RSA-OAEP SHA-256).
     * Pode ser substituída pela sua chave pública de produção ou atualizada na Área Conecteam.
     */
    const val DEFAULT_PUBLIC_KEY_PEM: String = """-----BEGIN PUBLIC KEY-----
MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAy0o5N6Y6yT5S7V2Z2v2P
zW4w5hM8fV9v4Z5j3lJ4eV9p8V7k8P6N3m4V2w5T1j7n3x8P7f1v8J2K6v9P5c7d
x3J9n5k2l8R4T6v2p9M5j7Q1x3w6K8n2p4V7s9d1F3g5h7J9k1L3m5N7p9Q1r3S5
t7U9v1W3x5y7Z9a1B3c5D7e9F1g3H5i7J9k1L3m5N7p9Q1r3S5t7U9v1W3x5y7Z9
a1B3c5D7e9F1g3H5i7J9k1L3m5N7p9Q1r3S5t7U9v1W3x5y7Z9a1B3c5D7e9F1g3
H5i7J9k1L3m5N7p9Q1r3S5t7U9v1W3x5y7Z9a1B3c5D7e9F1g3H5i7J9k1L3m5N7
pQIDAQAB
-----END PUBLIC KEY-----"""

    /**
     * Insígnia opcional pré-embutida para capas de escolas públicas.
     */
    val insigniaDrawableRes: Int = R.drawable.img_republica_insignia

    val adsense = AdSenseConfig()

    const val MAX_PROOF_SIZE_BYTES: Long = 5L * 1024L * 1024L // 5 MB
}
