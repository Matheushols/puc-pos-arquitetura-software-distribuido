package br.pucminas.balcao.descontos.elegibilidade

import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import java.security.GeneralSecurityException
import java.security.MessageDigest
import java.util.Base64
import java.util.HexFormat
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

class ReferenciaInvalida : RuntimeException("Referência do cliente inválida.")

/**
 * The reference in the customer's token is the CPF encrypted for this service (AES-256-GCM). The others carry it
 * around without being able to read it, which keeps the CPF out of their databases, events and logs (section 20).
 */
@Component
class ProtecaoDoCpf(
    @Value("\${balcao.cpf-hash-segredo}") segredoDoHash: String,
    @Value("\${balcao.cpf-cifra-segredo}") segredoDaCifra: String,
) {
    private val chaveDoHash = SecretKeySpec(segredoDoHash.toByteArray(), "HmacSHA256")
    private val chaveDaCifra =
        SecretKeySpec(MessageDigest.getInstance("SHA-256").digest(segredoDaCifra.toByteArray()), "AES")

    fun abrir(referencia: String): String = try {
        val bytes = Base64.getUrlDecoder().decode(referencia)
        val cifra = Cipher.getInstance("AES/GCM/NoPadding")
        cifra.init(Cipher.DECRYPT_MODE, chaveDaCifra, GCMParameterSpec(128, bytes, 0, TAMANHO_IV))
        String(cifra.doFinal(bytes, TAMANHO_IV, bytes.size - TAMANHO_IV))
    } catch (erro: GeneralSecurityException) {
        throw ReferenciaInvalida()
    } catch (erro: IllegalArgumentException) {
        throw ReferenciaInvalida()
    }

    fun hash(cpf: String): String {
        val mac = Mac.getInstance("HmacSHA256").apply { init(chaveDoHash) }
        return HexFormat.of().formatHex(mac.doFinal(cpf.toByteArray()))
    }

    private companion object {
        const val TAMANHO_IV = 12
    }
}
