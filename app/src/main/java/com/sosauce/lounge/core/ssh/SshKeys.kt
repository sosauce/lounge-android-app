package com.sosauce.lounge.core.ssh

import net.schmizz.sshj.common.Buffer
import net.schmizz.sshj.common.KeyType
import net.schmizz.sshj.common.SecurityUtils
import java.security.KeyPair
import java.security.MessageDigest
import java.security.PublicKey
import java.security.Security
import java.security.spec.PKCS8EncodedKeySpec
import java.util.Base64

private const val KEY_ALGORITHM = "Ed25519"
private const val FULL_BOUNCY_CASTLE = "org.bouncycastle.jce.provider.BouncyCastleProvider"

object SshKeys {
    init {
        Security.removeProvider(SecurityUtils.BOUNCY_CASTLE)
        SecurityUtils.registerSecurityProvider(FULL_BOUNCY_CASTLE)
    }

    fun generate(): KeyPair = SecurityUtils.getKeyPairGenerator(KEY_ALGORITHM).generateKeyPair()

    fun restore(encodedPrivateKey: ByteArray, publicKey: String): KeyPair {
        val wireFormat = Base64.getDecoder().decode(publicKey.split(' ')[1])
        return KeyPair(
            Buffer.PlainBuffer(wireFormat).readPublicKey(),
            SecurityUtils.getKeyFactory(KEY_ALGORITHM).generatePrivate(PKCS8EncodedKeySpec(encodedPrivateKey))
        )
    }
}

class HostKey(key: PublicKey) {
    private val type = KeyType.fromKey(key)
    val text = key.toOpenSsh()
    val fingerprint = "SHA256:" + Base64.getEncoder().withoutPadding()
        .encodeToString(MessageDigest.getInstance("SHA-256").digest(key.wireFormat()))
    val macFile = when (type) {
        KeyType.ED25519 -> "/etc/ssh/ssh_host_ed25519_key.pub"
        KeyType.RSA -> "/etc/ssh/ssh_host_rsa_key.pub"
        else -> "/etc/ssh/ssh_host_ecdsa_key.pub"
    }
}

fun PublicKey.toOpenSsh(): String =
    "${KeyType.fromKey(this)} ${Base64.getEncoder().encodeToString(wireFormat())}"

private fun PublicKey.wireFormat(): ByteArray = Buffer.PlainBuffer().putPublicKey(this).compactData
